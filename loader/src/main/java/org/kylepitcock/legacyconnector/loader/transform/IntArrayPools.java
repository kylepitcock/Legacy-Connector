package org.kylepitcock.legacyconnector.loader.transform;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Mods' copies of 1.7.10's {@code IntCache} (biome layer scratch arrays handed out of shared lists) lack its
 * {@code synchronized}: the old server only ever used them from one thread. World generation now runs on workers while the
 * server and render threads ask the same mod for biomes, and two threads inside the lists at once leave a null in them,
 * which is handed out from then on (every following chunk fails with "ints is null"). A method that is nothing but such a
 * pool ({@code int[] get(int)}, only list calls and {@code new int[]}) now returns a new array of the pool's minimum size
 * (256) or the requested one: nothing is shared, and the pool's reset has nothing to do.
 */
public final class IntArrayPools {
    private IntArrayPools() {}

    /** Returns the number of pool methods replaced. */
    public static int apply(ClassNode node) {
        int replaced = 0;
        for (MethodNode method : node.methods) {
            if (!method.desc.equals("(I)[I") || !isPool(method)) continue;
            InsnList code = new InsnList();
            code.add(new VarInsnNode(Opcodes.ILOAD, (method.access & Opcodes.ACC_STATIC) != 0 ? 0 : 1));
            code.add(new IntInsnNode(Opcodes.SIPUSH, 256));
            code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "java/lang/Math", "max", "(II)I", false));
            code.add(new IntInsnNode(Opcodes.NEWARRAY, Opcodes.T_INT));
            code.add(new InsnNode(Opcodes.ARETURN));
            method.instructions = code;
            method.tryCatchBlocks.clear();
            if (method.localVariables != null) method.localVariables.clear();
            method.maxStack = 2;
            method.maxLocals = Math.max(method.maxLocals, Type.getArgumentsAndReturnSizes(method.desc) >> 2);
            replaced++;
        }
        return replaced;
    }

    private static boolean isPool(MethodNode method) {
        boolean allocates = false;
        boolean takes = false;
        boolean keeps = false;
        for (AbstractInsnNode insn : method.instructions) {
            if (insn instanceof IntInsnNode i && i.getOpcode() == Opcodes.NEWARRAY && i.operand == Opcodes.T_INT) {
                allocates = true;
            } else if (insn instanceof MethodInsnNode call) {
                if (!call.owner.equals("java/util/List") && !call.owner.equals("java/util/ArrayList")) return false;
                if (call.name.equals("remove") && call.desc.equals("(I)Ljava/lang/Object;")) takes = true;
                if (call.name.equals("add")) keeps = true;
            }
        }
        return allocates && takes && keeps;
    }
}
