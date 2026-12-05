package org.kylepitcock.legacyconnector.loader.transform;

import org.kylepitcock.legacyconnector.loader.LegacyVersion;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Bounds the simple, otherwise unbounded air search of a legacy feature generator. */
public final class WorldGenHeightScan1122 {
    private WorldGenHeightScan1122() {}

    public static int apply(ClassNode node, Hierarchy hierarchy, LegacyVersion version) {
        if (version != LegacyVersion.V1_12_2) return 0;
        String p = version.linkPrefix();
        String world = p + "net/minecraft/world/World";
        String pos = p + "net/minecraft/util/math/BlockPos";
        String block = p + "net/minecraft/block/Block";
        if (!hierarchy.isSubclassOf(node.name, p + "net/minecraft/world/gen/feature/WorldGenerator")) return 0;
        int count = 0;
        for (MethodNode m : node.methods) {
            if ((m.access & Opcodes.ACC_STATIC) != 0 || !m.name.equals("generate") ||
                    !m.desc.equals("(L" + world + ";Ljava/util/Random;L" + pos + ";)Z")) continue;
            for (AbstractInsnNode n : m.instructions.toArray()) {
                if (!(n instanceof MethodInsnNode air) || !air.owner.equals(block) || !air.name.equals("isAir") ||
                        !air.desc.equals("(L" + p + "net/minecraft/block/state/IBlockState;L" + p + "net/minecraft/world/IBlockAccess;L" + pos + ";)Z")) continue;
                AbstractInsnNode posArg = previous(air), worldArg = previous(posArg);
                if (!(posArg instanceof VarInsnNode pv) || pv.getOpcode() != Opcodes.ALOAD ||
                        !(worldArg instanceof VarInsnNode wv) || wv.getOpcode() != Opcodes.ALOAD || wv.var != 1) continue;
                AbstractInsnNode a = next(air);
                if (!(a instanceof JumpInsnNode exit) || a.getOpcode() != Opcodes.IFEQ) continue;
                AbstractInsnNode b = next(a), c = next(b), d = next(c), e = next(d);
                if (!(b instanceof VarInsnNode load) || load.getOpcode() != Opcodes.ALOAD || load.var != pv.var ||
                        !(c instanceof MethodInsnNode move) || move.getOpcode() != Opcodes.INVOKEVIRTUAL || !move.owner.equals(pos) ||
                        !(move.name.equals("up") || move.name.equals("down")) || !move.desc.equals("()L" + pos + ";") ||
                        !(d instanceof VarInsnNode store) || store.getOpcode() != Opcodes.ASTORE || store.var != pv.var ||
                        !(e instanceof JumpInsnNode back) || back.getOpcode() != Opcodes.GOTO) continue;
                int start = m.instructions.indexOf(back.label), condition = m.instructions.indexOf(air);
                if (start < 0 || start >= condition || m.instructions.indexOf(exit.label) <= m.instructions.indexOf(back)) continue;
                InsnList guard = new InsnList();
                guard.add(new VarInsnNode(Opcodes.ALOAD, 1));
                guard.add(new VarInsnNode(Opcodes.ALOAD, pv.var));
                guard.add(new InsnNode(move.name.equals("down") ? Opcodes.ICONST_M1 : Opcodes.ICONST_1));
                guard.add(new MethodInsnNode(Opcodes.INVOKESTATIC, world, "mcc$boundedAirScan", "(ZL" + world + ";L" + pos + ";I)Z", false));
                m.instructions.insert(air, guard);
                m.maxStack += 3;
                count++;
            }
        }
        return count;
    }

    private static AbstractInsnNode next(AbstractInsnNode n) {
        if (n == null) return null;
        do { n = n.getNext(); } while (n != null && n.getOpcode() < 0);
        return n;
    }
    private static AbstractInsnNode previous(AbstractInsnNode n) {
        if (n == null) return null;
        do { n = n.getPrevious(); } while (n != null && n.getOpcode() < 0);
        return n;
    }
}
