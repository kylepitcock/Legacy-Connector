package org.kylepitcock.legacyconnector.loader.transform.compat;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import org.kylepitcock.legacyconnector.loader.LegacyJar;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

/** DJ2 Addons uses a mixin on FML Loader.loadMods() to make the mod jars visible, register its second
 * config and invoke its original onLoadCore callback. NeoForge supplies the game modules and registers
 * both translated configs itself. Let the early mixin deliver the callback at the mod's constructor. */
public final class LateMixinBootstrap1122 {
    private static final String MOD = "org/btpos/dj2addons/DJ2Addons";
    private static final String BOOTSTRAP = "org/btpos/dj2addons/mixin/init/bootstrapper/MLoader";
    // This handler reflects into private LaunchWrapper/Mixin internals. Only replace the audited implementation.
    private static final String AUDITED = "53afe7deb717210ec988e86177d0f163e5503aadfe06c66411fb1e77321e9b5b";

    private LateMixinBootstrap1122() {}

    public static boolean adapt(LegacyJar jar, Map<String, byte[]> classes, Map<String, byte[]> resources) {
        byte[] original = classes.get(BOOTSTRAP);
        if (original == null || !classes.containsKey(MOD) || !resources.containsKey("mixins.dj2addons.json")
                || jar.mods.stream().noneMatch(mod -> "dj2addons".equals(mod.legacyId))) return false;
        try {
            if (!AUDITED.equals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(original)))) return false;
        } catch (NoSuchAlgorithmException ex) {
            throw new AssertionError(ex);
        }

        ClassWriter out = new ClassWriter(0);
        out.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT | Opcodes.ACC_SUPER,
                BOOTSTRAP, null, "java/lang/Object", null);
        AnnotationVisitor targets = out.visitAnnotation("Lorg/spongepowered/asm/mixin/Mixin;", false).visitArray("value");
        targets.visit(null, Type.getObjectType(MOD));
        targets.visitEnd();

        MethodVisitor hook = out.visitMethod(Opcodes.ACC_PRIVATE, "afterModConstruction",
                "(Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfo;)V", null, null);
        AnnotationVisitor inject = hook.visitAnnotation("Lorg/spongepowered/asm/mixin/injection/Inject;", true);
        AnnotationVisitor methods = inject.visitArray("method");
        methods.visit(null, "<init>()V");
        methods.visitEnd();
        AnnotationVisitor points = inject.visitArray("at");
        AnnotationVisitor at = points.visitAnnotation(null, "Lorg/spongepowered/asm/mixin/injection/At;");
        at.visit("value", "RETURN");
        at.visitEnd();
        points.visitEnd();
        inject.visit("remap", false);
        inject.visitEnd();
        hook.visitCode();
        hook.visitMethodInsn(Opcodes.INVOKESTATIC, "org/btpos/dj2addons/core/DJ2AddonsCore", "onLoadCore", "()V", false);
        hook.visitInsn(Opcodes.RETURN);
        hook.visitMaxs(0, 2);
        hook.visitEnd();
        out.visitEnd();
        classes.put(BOOTSTRAP, out.toByteArray());
        return true;
    }
}
