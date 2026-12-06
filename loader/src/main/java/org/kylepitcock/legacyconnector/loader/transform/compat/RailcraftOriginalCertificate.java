package org.kylepitcock.legacyconnector.loader.transform.compat;

import org.kylepitcock.legacyconnector.loader.LegacyVersion;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

/** Limit the original-distribution certificate view to Railcraft's own emblem check. */
public final class RailcraftOriginalCertificate {
    private RailcraftOriginalCertificate() {}

    public static void apply(ClassNode node, LegacyVersion version) {
        if (version != LegacyVersion.V1_12_2 || !node.name.equals("mods/railcraft/common/modules/ModuleEmblem$1")) return;
        for (var method : node.methods) {
            if (!method.name.equals("preInit") || !method.desc.equals("()V")) continue;
            for (var insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode domain) || domain.getOpcode() != Opcodes.INVOKEVIRTUAL
                        || !domain.owner.equals("java/lang/Class") || !domain.name.equals("getProtectionDomain")
                        || !domain.desc.equals("()Ljava/security/ProtectionDomain;")) continue;
                if (!(domain.getNext() instanceof MethodInsnNode source) || source.getOpcode() != Opcodes.INVOKEVIRTUAL
                        || !source.owner.equals("java/security/ProtectionDomain") || !source.name.equals("getCodeSource")
                        || !source.desc.equals("()Ljava/security/CodeSource;")) continue;
                if (!(source.getNext() instanceof MethodInsnNode certs) || certs.getOpcode() != Opcodes.INVOKEVIRTUAL
                        || !certs.owner.equals("java/security/CodeSource") || !certs.name.equals("getCertificates")
                        || !certs.desc.equals("()[Ljava/security/cert/Certificate;")) continue;
                method.instructions.set(domain, new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "org/kylepitcock/legacyconnector/compat/mods/railcraft/OriginalCertificate",
                        "certificates", "(Ljava/lang/Class;)[Ljava/security/cert/Certificate;", false));
                method.instructions.remove(source);
                method.instructions.remove(certs);
            }
        }
    }
}
