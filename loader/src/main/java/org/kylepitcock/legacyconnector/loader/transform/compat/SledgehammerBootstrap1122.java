package org.kylepitcock.legacyconnector.loader.transform.compat;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

/** Restore the original mixin plugin's initialization before the platform constructor checks it. */
public final class SledgehammerBootstrap1122 {
    private static final String AUDITED_SHA256 = "2b6e65e8822b728c37b12123b46955455cf6817c8357ff6b5e0b0b5c37ed1a83";
    private SledgehammerBootstrap1122() {}

    /** Only the inspected distribution is known to have this exact bootstrap contract. */
    public static boolean eligible(org.kylepitcock.legacyconnector.loader.LegacyJar jar) {
        if (jar.version != org.kylepitcock.legacyconnector.loader.LegacyVersion.V1_12_2
                || jar.mods.stream().noneMatch(mod -> "sledgehammer".equals(mod.legacyId)
                        && "1.12.2-2.0.26".equals(mod.version))) return false;
        try (var in = java.nio.file.Files.newInputStream(jar.existing())) {
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) != -1;) digest.update(buffer, 0, n);
            return AUDITED_SHA256.equals(java.util.HexFormat.of().formatHex(digest.digest()));
        } catch (java.io.IOException | java.security.NoSuchAlgorithmException e) {
            return false;
        }
    }

    public static void apply(ClassNode node) {
        if (!"io/github/lxgaming/sledgehammer/SledgehammerPlatform".equals(node.name)) return;
        for (var method : node.methods) {
            if (!"<init>".equals(method.name) || !"()V".equals(method.desc)) continue;
            for (var insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode call) || call.getOpcode() != Opcodes.INVOKESTATIC
                        || !"io/github/lxgaming/sledgehammer/Sledgehammer".equals(call.owner)
                        || !"getInstance".equals(call.name)
                        || !"()Lio/github/lxgaming/sledgehammer/Sledgehammer;".equals(call.desc)) continue;
                method.instructions.insertBefore(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "legacyconnector/v1_12_2/net/minecraft/launchwrapper/Launch", "ensureInitialized", "()V", false));
                method.instructions.insertBefore(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "io/github/lxgaming/sledgehammer/Sledgehammer", "init", "()Z", false));
                method.instructions.insertBefore(call, new InsnNode(Opcodes.POP));
                return;
            }
        }
    }
}
