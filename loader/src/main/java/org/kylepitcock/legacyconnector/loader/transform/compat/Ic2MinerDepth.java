package org.kylepitcock.legacyconnector.loader.transform.compat;

import org.kylepitcock.legacyconnector.loader.LegacyVersion;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * MOD-SPECIFIC FIX (IndustrialCraft 2 of 1.4.7 to 1.6.4: {@code ic2.core.block.machine.tileentity.TileEntityMiner}), kept isolated so it
 * is easy to remove: the miner keeps its target's height in a field, {@code -1} meaning "no target", and {@code mine()} looks for a new
 * target while {@code targetY < 0}. In a world that goes below y=0 it stopped there. A field with a negative sentinel cannot be recognised
 * generically (see {@code BuildHeightRewriter}, which handles y parameters and locals). The sentinel becomes {@link #NONE} (it must fit the
 * short the miner saves it as) and the test asks the world for its lowest y.
 */
public final class Ic2MinerDepth {
    static final String OWNER = "ic2/core/block/machine/tileentity/TileEntityMiner";
    static final int NONE = Short.MIN_VALUE;
    private static final String HOOKS = "org/kylepitcock/legacyconnector/compat/mods/ic2/MinerDepthHooks";
    private static final String BUILD_HEIGHT = "org/kylepitcock/legacyconnector/v1_7_10/bridge/BuildHeight";

    private Ic2MinerDepth() {}

    public static int apply(ClassNode node, LegacyVersion version) {
        if (version.family() != LegacyVersion.V1_7_10 || !node.name.equals(OWNER)) return 0;
        if (node.fields.stream().noneMatch(f -> f.name.equals("targetY") && f.desc.equals("I"))) return 0;
        // only the shape described above: mine() starts with "if (targetY >= 0)"
        MethodNode mine = node.methods.stream().filter(m -> m.name.equals("mine") && m.desc.equals("()Z")).findFirst().orElse(null);
        if (mine == null || zeroTest(mine) == null) return 0;
        String world = "L" + version.linkPrefix() + "net/minecraft/world/World;";
        String access = "L" + version.linkPrefix() + "net/minecraft/world/IBlockAccess;";

        JumpInsnNode test = zeroTest(mine);
        InsnList bottom = new InsnList();
        bottom.add(new VarInsnNode(Opcodes.ALOAD, 0));
        bottom.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, node.name, "getWorldObj", "()" + world, false));
        bottom.add(new MethodInsnNode(Opcodes.INVOKESTATIC, BUILD_HEIGHT, "bottom", "(" + access + ")I", false));
        mine.instructions.insertBefore(test, bottom);
        test.setOpcode(test.getOpcode() == Opcodes.IFGE ? Opcodes.IF_ICMPGE : Opcodes.IF_ICMPLT);
        mine.maxStack += 1;

        int changed = 1;
        for (MethodNode m : node.methods) {
            for (AbstractInsnNode insn : m.instructions.toArray()) {
                if (insn.getOpcode() != Opcodes.PUTFIELD || !((FieldInsnNode) insn).name.equals("targetY")) continue;
                AbstractInsnNode value = insn.getPrevious();
                if (value.getOpcode() == Opcodes.ICONST_M1) {
                    m.instructions.set(value, new LdcInsnNode(NONE));
                    changed++;
                } else if (value instanceof MethodInsnNode) {
                    // read from the save: an idle miner saved by an earlier version holds -1
                    m.instructions.insertBefore(insn, new MethodInsnNode(Opcodes.INVOKESTATIC, HOOKS, "loadedTarget", "(I)I", false));
                    changed++;
                }
            }
        }
        return changed;
    }

    private static JumpInsnNode zeroTest(MethodNode m) {
        for (AbstractInsnNode insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() != Opcodes.GETFIELD || !((FieldInsnNode) insn).name.equals("targetY")) continue;
            AbstractInsnNode next = insn.getNext();
            return next.getOpcode() == Opcodes.IFGE || next.getOpcode() == Opcodes.IFLT ? (JumpInsnNode) next : null;
        }
        return null;
    }
}
