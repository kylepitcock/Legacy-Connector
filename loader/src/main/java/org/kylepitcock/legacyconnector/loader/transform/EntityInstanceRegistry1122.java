package org.kylepitcock.legacyconnector.loader.transform;

import org.kylepitcock.legacyconnector.loader.LegacyVersion;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

/** Preserve the actual entity in the common getEntry(entity.getClass()) registry idiom. */
final class EntityInstanceRegistry1122 {
    private EntityInstanceRegistry1122() {}

    static int apply(ClassNode node, LegacyVersion version) {
        if (version != LegacyVersion.V1_12_2) return 0;
        String prefix = version.linkPrefix();
        String registry = prefix + "net/minecraftforge/fml/common/registry/EntityRegistry";
        String entry = "L" + prefix + "net/minecraftforge/fml/common/registry/EntityEntry;";
        int changed = 0;
        for (var method : node.methods) {
            for (AbstractInsnNode n : method.instructions.toArray()) {
                if (!(n instanceof MethodInsnNode call) || call.getOpcode() != Opcodes.INVOKEVIRTUAL
                        || !call.owner.equals("java/lang/Object") || !call.name.equals("getClass")
                        || !call.desc.equals("()Ljava/lang/Class;")) continue;
                // Require adjacent instructions: a branch or frame boundary between them could use the Class value.
                if (!(n.getNext() instanceof MethodInsnNode lookup) || lookup.getOpcode() != Opcodes.INVOKESTATIC
                        || !lookup.owner.equals(registry) || !lookup.name.equals("getEntry")
                        || !lookup.desc.equals("(Ljava/lang/Class;)" + entry)) continue;
                method.instructions.remove(call);
                lookup.name = "mcc$getEntryForInstance";
                lookup.desc = "(Ljava/lang/Object;)" + entry;
                changed++;
            }
        }
        return changed;
    }
}
