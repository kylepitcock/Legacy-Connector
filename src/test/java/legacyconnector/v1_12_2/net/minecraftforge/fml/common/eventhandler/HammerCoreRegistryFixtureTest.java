package legacyconnector.v1_12_2.net.minecraftforge.fml.common.eventhandler;

import static org.junit.jupiter.api.Assertions.*;
import java.lang.reflect.Proxy;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import legacyconnector.v1_12_2.net.minecraft.item.Item;
import legacyconnector.v1_12_2.net.minecraftforge.common.MinecraftForge;
import legacyconnector.v1_12_2.net.minecraftforge.event.RegistryEvent;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.ModContainer;
import legacyconnector.v1_12_2.net.minecraftforge.registries.IForgeRegistry;
import org.kylepitcock.legacyconnector.v1_12_2.LegacyModContainer1122;

/** Optional actual-mod regression: supply a locally translated HammerLib jar, never bundled with tests. */
class HammerCoreRegistryFixtureTest implements Opcodes {
    private static final String PARENT="com/zeitheron/hammercore/internal/SimpleRegisterKernel";
    private static final String GROUP="com/zeitheron/hammercore/internal/SimpleRegisterKernelForMod";
    private static final String EVENT="legacyconnector/v1_12_2/net/minecraftforge/event/RegistryEvent$Register";
    private static final class Loader extends URLClassLoader {
        Loader(Path jar) throws Exception { super(new java.net.URL[]{jar.toUri().toURL()}, HammerCoreRegistryFixtureTest.class.getClassLoader()); }
        Class<?> define(byte[] code) { return defineClass(null,code,0,code.length); }
    }
    private static byte[] callbackClass() {
        var c=new ClassWriter(ClassWriter.COMPUTE_MAXS);
        c.visit(V21,ACC_PUBLIC,"fixture/HammerRegistrationProbe",null,PARENT,null);
        c.visitField(ACC_PUBLIC|ACC_STATIC,"calls","I",null,null).visitEnd();
        MethodVisitor m=c.visitMethod(ACC_PUBLIC,"<init>","(Ljava/lang/String;L"+GROUP+";)V",null,null);
        m.visitCode();m.visitVarInsn(ALOAD,0);m.visitVarInsn(ALOAD,1);m.visitVarInsn(ALOAD,2);
        m.visitMethodInsn(INVOKESPECIAL,PARENT,"<init>","(Ljava/lang/String;L"+GROUP+";)V",false);m.visitInsn(RETURN);m.visitMaxs(0,0);m.visitEnd();
        m=c.visitMethod(ACC_PROTECTED,"register","(L"+EVENT+";)V",null,null);
        m.visitCode();m.visitFieldInsn(GETSTATIC,"fixture/HammerRegistrationProbe","calls","I");m.visitInsn(ICONST_1);m.visitInsn(IADD);
        m.visitFieldInsn(PUTSTATIC,"fixture/HammerRegistrationProbe","calls","I");m.visitInsn(RETURN);m.visitMaxs(0,0);m.visitEnd();
        c.visitEnd();return c.toByteArray();
    }
    @SuppressWarnings({"unchecked","rawtypes"})
    @Test void actualTranslatedHammerHandlerInvokesKernelAndRestoresOwner() throws Exception {
        String value=System.getenv("HAMMER_TRANSLATED_JAR");
        Assumptions.assumeTrue(value!=null && Files.isRegularFile(Path.of(value)),"set HAMMER_TRANSLATED_JAR to a local translated HammerLib jar");
        var owner=(ModContainer) Proxy.newProxyInstance(ModContainer.class.getClassLoader(),new Class<?>[]{ModContainer.class},
                (p,m,a)->m.getName().equals("getModId")?"fixture":null);
        var registry=(IForgeRegistry<Item>) Proxy.newProxyInstance(IForgeRegistry.class.getClassLoader(),new Class<?>[]{IForgeRegistry.class},
                (p,m,a)->m.getName().equals("getRegistrySuperType")?Item.class:null);
        try (var loader=new Loader(Path.of(value))) {
            var groupClass=loader.loadClass(GROUP.replace('/','.'));
            var group=groupClass.getConstructor(ModContainer.class).newInstance(owner);
            try {
                var callback=loader.define(callbackClass());
                var instance=callback.getConstructor(String.class,groupClass).newInstance("unused",group);
                ((List)group).add(instance);
                var method=groupClass.getDeclaredMethod("register",RegistryEvent.Register.class);method.setAccessible(true);
                var before=LegacyModContainer1122.active();
                method.invoke(group,new RegistryEvent.Register<>(registry));
                assertEquals(1,callback.getField("calls").getInt(null));
                assertSame(before,LegacyModContainer1122.active());
                MinecraftForge.EVENT_BUS.post(new RegistryEvent.Register<>(registry));
                assertEquals(2,callback.getField("calls").getInt(null), "the actual annotated handler must dispatch through the event bus");
                assertSame(before,LegacyModContainer1122.active());
            } finally { MinecraftForge.EVENT_BUS.unregister(group); }
        }
    }
}
