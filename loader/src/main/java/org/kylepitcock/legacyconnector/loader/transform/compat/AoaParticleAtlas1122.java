package org.kylepitcock.legacyconnector.loader.transform.compat;

import org.kylepitcock.legacyconnector.loader.LegacyVersion;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

/** The client particle setup reads atlas coordinates before the modern atlas is stitched. */
public final class AoaParticleAtlas1122 {
    private static final String REGISTER = "net/tslat/aoa3/common/registration/ParticleRegister";
    private AoaParticleAtlas1122() {}

    public static void apply(ClassNode node, LegacyVersion version) {
        if (version != LegacyVersion.V1_12_2 || !node.name.equals("net/tslat/aoa3/common/ClientProxy")) return;
        for (var method : node.methods) {
            if (!method.name.equals("postInit") || !method.desc.equals("()V")) continue;
            for (var insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode call) || call.getOpcode() != Opcodes.INVOKESTATIC
                        || !call.owner.equals(REGISTER) || !call.name.equals("doInitTasks") || !call.desc.equals("()V")) continue;
                method.instructions.insertBefore(call, new LdcInsnNode(Type.getObjectType(REGISTER)));
                method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "org/kylepitcock/legacyconnector/compat/mods/aoa3/ParticleAtlasSetup", "defer", "(Ljava/lang/Class;)V", false));
                method.maxStack = Math.max(method.maxStack, 1);
            }
        }
    }
}
