package org.kylepitcock.legacyconnector.loader.transform;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** Makes an exact boolean-only LaunchClassLoader existence probe see known isolated shim classes. */
final class CoremodPresenceProbe {
    private CoremodPresenceProbe() {}

    static byte[] rewrite(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        boolean changed = false;
        for (MethodNode method : node.methods) {
            if (!method.desc.endsWith(")Z")) continue;
            for (AbstractInsnNode n : method.instructions.toArray()) {
                if (!(n instanceof MethodInsnNode call) || call.getOpcode() != Opcodes.INVOKEVIRTUAL
                        || !call.owner.equals("net/minecraft/launchwrapper/LaunchClassLoader")
                        || !call.name.equals("findClass") || !call.desc.equals("(Ljava/lang/String;)Ljava/lang/Class;")) continue;
                AbstractInsnNode jumpNode = next(call);
                if (!(jumpNode instanceof JumpInsnNode jump) || jump.getOpcode() != Opcodes.IFNONNULL) continue;
                AbstractInsnNode zero = next(jump), skipNode = next(zero);
                AbstractInsnNode one = next(jump.label), skipTrueNode = next(one);
                if (zero == null || zero.getOpcode() != Opcodes.ICONST_0
                        || !(skipNode instanceof JumpInsnNode skip) || skip.getOpcode() != Opcodes.GOTO
                        || one == null || one.getOpcode() != Opcodes.ICONST_1
                        || !(skipTrueNode instanceof JumpInsnNode skipTrue) || skipTrue.getOpcode() != Opcodes.GOTO
                        || skip.label != skipTrue.label || next(skip.label) == null || next(skip.label).getOpcode() != Opcodes.IRETURN) continue;
                boolean catchesMissing = method.tryCatchBlocks.stream().anyMatch(t ->
                        "java/lang/ClassNotFoundException".equals(t.type)
                        && method.instructions.indexOf(t.start) <= method.instructions.indexOf(call)
                        && method.instructions.indexOf(call) < method.instructions.indexOf(t.end)
                        && next(t.handler) != null && next(t.handler).getOpcode() == Opcodes.POP
                        && next(next(t.handler)) != null && next(next(t.handler)).getOpcode() == Opcodes.ICONST_0
                        && next(next(next(t.handler))) == next(skip.label));
                if (!catchesMissing) continue;
                call.name = "mcc$knownClass";
                call.desc = "(Ljava/lang/String;)Z";
                jump.setOpcode(Opcodes.IFNE);
                changed = true;
            }
        }
        if (!changed) return bytes;
        ClassWriter writer = new ClassWriter(0);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static AbstractInsnNode next(AbstractInsnNode n) {
        if (n == null) return null;
        do { n = n.getNext(); } while (n != null && n.getOpcode() < 0);
        return n;
    }
}
