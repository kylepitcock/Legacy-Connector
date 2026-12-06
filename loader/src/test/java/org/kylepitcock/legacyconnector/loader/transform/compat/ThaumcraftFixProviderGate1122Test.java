package org.kylepitcock.legacyconnector.loader.transform.compat;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

class ThaumcraftFixProviderGate1122Test {
    private static final String OWNER = "thecodex6824/thaumcraftfix/ThaumcraftFix";
    private static final String EVENT = "legacyconnector/v1_12_2/net/minecraftforge/fml/common/event/FMLPreInitializationEvent";
    private static final String GATE = "org/kylepitcock/legacyconnector/compat/thaumcraft/ThaumcraftFixDependencyGate";
    static byte[] simple(String name) {
        var w = new ClassWriter(0); w.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, name, null, "java/lang/Object", null);
        var m = w.visitMethod(Opcodes.ACC_PUBLIC,"<init>","()V",null,null);
        m.visitCode(); m.visitVarInsn(Opcodes.ALOAD,0); m.visitMethodInsn(Opcodes.INVOKESPECIAL,"java/lang/Object","<init>","()V",false);
        m.visitInsn(Opcodes.RETURN); m.visitMaxs(1,1); m.visitEnd(); w.visitEnd(); return w.toByteArray();
    }
    static byte[] gate() {
        var w = new ClassWriter(0); w.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, GATE, null, "java/lang/Object", null);
        w.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC,"pass","Z",null,null).visitEnd();
        var m = w.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC,"ready","(Ljava/lang/Object;)Z",null,null);
        m.visitCode();m.visitFieldInsn(Opcodes.GETSTATIC,GATE,"pass","Z");m.visitInsn(Opcodes.IRETURN);m.visitMaxs(1,1);m.visitEnd();w.visitEnd();return w.toByteArray();
    }
    static ClassNode original() {
        var w = new ClassWriter(0);w.visit(Opcodes.V17,Opcodes.ACC_PUBLIC,OWNER,null,"java/lang/Object",null);
        w.visitField(Opcodes.ACC_PUBLIC,"checked","I",null,null).visitEnd();
        var init=w.visitMethod(Opcodes.ACC_PUBLIC,"<init>","()V",null,null);init.visitCode();init.visitVarInsn(Opcodes.ALOAD,0);
        init.visitMethodInsn(Opcodes.INVOKESPECIAL,"java/lang/Object","<init>","()V",false);init.visitInsn(Opcodes.RETURN);init.visitMaxs(1,1);init.visitEnd();
        var check=w.visitMethod(Opcodes.ACC_PRIVATE,"checkMixinDepdendency","()V",null,null);check.visitCode();check.visitVarInsn(Opcodes.ALOAD,0);
        check.visitInsn(Opcodes.DUP);check.visitFieldInsn(Opcodes.GETFIELD,OWNER,"checked","I");check.visitInsn(Opcodes.ICONST_1);
        check.visitInsn(Opcodes.IADD);check.visitFieldInsn(Opcodes.PUTFIELD,OWNER,"checked","I");check.visitInsn(Opcodes.RETURN);check.visitMaxs(3,1);check.visitEnd();
        var pre=w.visitMethod(Opcodes.ACC_PUBLIC,"preInit","(L"+EVENT+";)V",null,null);pre.visitCode();pre.visitVarInsn(Opcodes.ALOAD,0);
        pre.visitMethodInsn(Opcodes.INVOKESPECIAL,OWNER,"checkMixinDepdendency","()V",false);pre.visitInsn(Opcodes.RETURN);pre.visitMaxs(1,2);pre.visitEnd();w.visitEnd();
        var n=new ClassNode();new ClassReader(w.toByteArray()).accept(n,0);return n;
    }
    @Test void originalCheckRunsUnlessScopedEvidencePasses() throws Exception {
        var node=original();assertTrue(ThaumcraftFixProviderGate1122.apply(node));assertFalse(ThaumcraftFixProviderGate1122.apply(node));
        var w=new ClassWriter(0);node.accept(w);
        var definitions=Map.of(OWNER.replace('/','.'),w.toByteArray(),EVENT.replace('/','.'),simple(EVENT),GATE.replace('/','.'),gate());
        ClassLoader isolated=new ClassLoader(getClass().getClassLoader()) {
            protected Class<?> findClass(String name) throws ClassNotFoundException {
                byte[] bytes=definitions.get(name);if(bytes==null)throw new ClassNotFoundException(name);return defineClass(name,bytes,0,bytes.length);
            }
        };
        Class<?> target=isolated.loadClass(OWNER.replace('/','.')), event=isolated.loadClass(EVENT.replace('/','.')), gate=isolated.loadClass(GATE.replace('/','.'));
        Object object=target.getConstructor().newInstance();var pre=target.getMethod("preInit",event);pre.invoke(object,new Object[]{null});
        assertEquals(1,target.getField("checked").getInt(object));gate.getField("pass").setBoolean(null,true);pre.invoke(object,new Object[]{null});
        assertEquals(1,target.getField("checked").getInt(object));
    }
    @Test void refusesUnexpectedShapes() {
        var unrelated=original();unrelated.name="other/Mod";assertFalse(ThaumcraftFixProviderGate1122.apply(unrelated));
        var missing=original();missing.methods.removeIf(m->m.name.equals("checkMixinDepdendency"));assertFalse(ThaumcraftFixProviderGate1122.apply(missing));
    }
}
