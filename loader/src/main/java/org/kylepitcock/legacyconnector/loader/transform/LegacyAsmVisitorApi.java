package org.kylepitcock.legacyconnector.loader.transform;

import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Lets legacy coremod visitors forward post-1.12 class features through the host ASM. */
final class LegacyAsmVisitorApi {
    private static final Set<String> VISITORS = Set.of("ClassVisitor", "FieldVisitor", "MethodVisitor",
            "AnnotationVisitor", "ModuleVisitor", "RecordComponentVisitor");
    private LegacyAsmVisitorApi() {}

    static byte[] upgrade(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        if (!upgrade(node)) return bytes;
        ClassWriter writer = new ClassWriter(0);
        node.accept(writer);
        return writer.toByteArray();
    }

    /** Also upgrade visitors in translated mod jars, whose transformers may run again at runtime. */
    static boolean upgrade(ClassNode node) {
        if (node.superName == null || !node.superName.startsWith("org/objectweb/asm/")
                || !VISITORS.contains(node.superName.substring("org/objectweb/asm/".length()))) return false;
        boolean changed = false;
        for (var method : node.methods) {
            if (!method.name.equals("<init>")) continue;
            for (AbstractInsnNode n = method.instructions.getFirst(); n != null; n = n.getNext()) {
                if (!(n instanceof MethodInsnNode call) || call.getOpcode() != Opcodes.INVOKESPECIAL
                        || !call.owner.equals(node.superName) || !call.name.equals("<init>")
                        || !(call.desc.equals("(I)V") || call.desc.equals("(IL" + node.superName + ";)V"))) continue;
                AbstractInsnNode arg = previous(call);
                if (!call.desc.equals("(I)V")) {
                    if (!(arg instanceof VarInsnNode v) || v.getOpcode() != Opcodes.ALOAD) continue;
                    arg = previous(arg);
                }
                if (!(arg instanceof LdcInsnNode literal) || !(literal.cst instanceof Integer api)
                        || api < Opcodes.ASM4 || api >= Opcodes.ASM9 || (api & 0xffff) != 0) continue;
                AbstractInsnNode receiver = previous(arg);
                if (!(receiver instanceof VarInsnNode v) || v.getOpcode() != Opcodes.ALOAD || v.var != 0) continue;
                literal.cst = Opcodes.ASM9;
                changed = true;
            }
        }
        return changed;
    }

    private static AbstractInsnNode previous(AbstractInsnNode node) {
        do { node = node.getPrevious(); } while (node != null && node.getOpcode() < 0);
        return node;
    }
}
