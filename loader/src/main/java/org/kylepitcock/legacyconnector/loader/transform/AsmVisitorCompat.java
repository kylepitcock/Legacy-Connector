package org.kylepitcock.legacyconnector.loader.transform;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

/** Allow old coremod ClassVisitors to forward newer class attributes such as records or nest members to their delegate. */
final class AsmVisitorCompat {
    private static final String CLASS_VISITOR = "org/objectweb/asm/ClassVisitor";

    private AsmVisitorCompat() {}

    static byte[] apply(byte[] bytes) {
        ClassReader reader = new ClassReader(bytes);
        if (!CLASS_VISITOR.equals(reader.getSuperName())) return bytes;
        ClassNode node = new ClassNode();
        reader.accept(node, 0);
        boolean changed = false;
        for (var method : node.methods) {
            if (!method.name.equals("<init>")) continue;
            for (var insn : method.instructions) {
                if (!(insn instanceof MethodInsnNode call) || !call.owner.equals(CLASS_VISITOR) || !call.name.equals("<init>")) continue;
                AbstractInsnNode api = previousInstruction(call);
                if (call.desc.equals("(ILorg/objectweb/asm/ClassVisitor;)V")) {
                    if (api == null || (api.getOpcode() != Opcodes.ALOAD && api.getOpcode() != Opcodes.ACONST_NULL)) continue;
                    api = previousInstruction(api);
                } else if (!call.desc.equals("(I)V")) continue;
                if (api instanceof LdcInsnNode literal && literal.cst instanceof Integer level
                        && level >= Opcodes.ASM4 && level < Opcodes.ASM9 && (level & 0xffff) == 0) {
                    literal.cst = Opcodes.ASM9;
                    changed = true;
                }
            }
        }
        if (!changed) return bytes;
        ClassWriter writer = new ClassWriter(0);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static AbstractInsnNode previousInstruction(AbstractInsnNode at) {
        do { at = at.getPrevious(); } while (at != null && at.getOpcode() < 0);
        return at;
    }
}
