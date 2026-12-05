package org.kylepitcock.legacyconnector.loader.transform.compat;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Let an old integration use the producer's own rename handler for absent block names. */
public final class MagicBeesRailcraftRemaps1122 {
    private MagicBeesRailcraftRemaps1122() {}

    public static boolean apply(ClassNode node) {
        if (!"magicbees/util/Utils".equals(node.name)) return false;
        for (var method : node.methods) {
            if (!"getBlock".equals(method.name) || !method.desc.equals("(Ljava/lang/String;Ljava/lang/String;)Llegacyconnector/v1_12_2/net/minecraft/block/Block;")) continue;
            for (var insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode call) || call.getOpcode() != Opcodes.INVOKESTATIC
                        || !call.owner.equals("com/google/common/base/Preconditions") || !call.name.equals("checkNotNull")
                        || !call.desc.equals("(Ljava/lang/Object;)Ljava/lang/Object;")) continue;
                var previous = call.getPrevious();
                while (previous != null && previous.getOpcode() < 0) previous = previous.getPrevious();
                if (!(previous instanceof MethodInsnNode lookup) || !lookup.name.equals("getValue")
                        || !lookup.owner.equals("legacyconnector/v1_12_2/net/minecraftforge/registries/IForgeRegistry")) continue;
                InsnList fallback = new InsnList();
                fallback.add(new VarInsnNode(Opcodes.ALOAD, 0));
                fallback.add(new VarInsnNode(Opcodes.ALOAD, 1));
                fallback.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "org/kylepitcock/legacyconnector/compat/mods/magicbees/RailcraftRenames", "resolve",
                        "(Ljava/lang/Object;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/Object;", false));
                method.instructions.insertBefore(call, fallback);
                method.maxStack = Math.max(method.maxStack, 3);
                return true;
            }
        }
        return false;
    }
}
