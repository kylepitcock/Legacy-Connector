package org.kylepitcock.legacyconnector.loader.transform.compat;

import org.kylepitcock.legacyconnector.loader.LegacyJar;
import org.kylepitcock.legacyconnector.loader.LegacyVersion;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Restore the original late-mixin loader's configuration callback before NAE2 builds definitions. */
public final class Nae2Bootstrap1122 {
    private static final String OWNER = "co/neeve/nae2/NAE2";
    private static final String REGISTRATION = "co/neeve/nae2/common/registration/Registration";
    private static final String SHA256 = "966a050348b4be8ad458541ad549c2bf38cadddcf065d1bb4c7a28ec82a3b229";
    private Nae2Bootstrap1122() {}

    public static boolean eligible(LegacyJar jar) {
        if (jar.version != LegacyVersion.V1_12_2 || jar.mods.stream().noneMatch(m -> "nae2".equals(m.legacyId)
                && "1.6.4".equals(m.version))) return false;
        try (var in = java.nio.file.Files.newInputStream(jar.existing())) {
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) != -1;) digest.update(buf, 0, n);
            return SHA256.equals(java.util.HexFormat.of().formatHex(digest.digest()));
        } catch (java.io.IOException | java.security.NoSuchAlgorithmException e) {
            return false;
        }
    }

    public static boolean apply(ClassNode node) {
        if (!OWNER.equals(node.name)) return false;
        MethodNode setup = null, preInit = null;
        for (MethodNode m : node.methods) {
            if ("setupConfig".equals(m.name) && "()V".equals(m.desc) && (m.access & Opcodes.ACC_STATIC) != 0) setup = m;
            if ("preInit".equals(m.name) && "(Llegacyconnector/v1_12_2/net/minecraftforge/fml/common/event/FMLPreInitializationEvent;)V".equals(m.desc)) preInit = m;
        }
        if (setup == null || preInit == null) return false;
        // The extra call is safe only while the original method's idempotence guard remains present.
        AbstractInsnNode s = next(setup.instructions.getFirst());
        if (!(s instanceof FieldInsnNode f) || f.getOpcode() != Opcodes.GETSTATIC || !OWNER.equals(f.owner)
                || !"configManager".equals(f.name) || !(next(s.getNext()) instanceof JumpInsnNode jump)
                || jump.getOpcode() != Opcodes.IFNONNULL) return false;
        AbstractInsnNode a = next(preInit.instructions.getFirst());
        AbstractInsnNode b = next(a == null ? null : a.getNext());
        AbstractInsnNode c = next(b == null ? null : b.getNext());
        AbstractInsnNode d = next(c == null ? null : c.getNext());
        AbstractInsnNode e = next(d == null ? null : d.getNext());
        AbstractInsnNode g = next(e == null ? null : e.getNext());
        if (!(a instanceof VarInsnNode load) || load.getOpcode() != Opcodes.ALOAD || load.var != 0
                || !(b instanceof TypeInsnNode create) || create.getOpcode() != Opcodes.NEW || !REGISTRATION.equals(create.desc)
                || c == null || c.getOpcode() != Opcodes.DUP
                || !(d instanceof MethodInsnNode ctor) || ctor.getOpcode() != Opcodes.INVOKESPECIAL
                || !REGISTRATION.equals(ctor.owner) || !"<init>".equals(ctor.name) || !"()V".equals(ctor.desc)
                || !(e instanceof FieldInsnNode field) || field.getOpcode() != Opcodes.PUTFIELD || !OWNER.equals(field.owner)
                || !"registration".equals(field.name) || !(g instanceof MethodInsnNode call)
                || call.getOpcode() != Opcodes.INVOKESTATIC || !OWNER.equals(call.owner)
                || !"setupConfig".equals(call.name) || !"()V".equals(call.desc)) return false;
        preInit.instructions.insertBefore(a, new MethodInsnNode(Opcodes.INVOKESTATIC, OWNER, "setupConfig", "()V", false));
        return true;
    }

    private static AbstractInsnNode next(AbstractInsnNode n) {
        while (n != null && n.getOpcode() < 0) n = n.getNext();
        return n;
    }
}
