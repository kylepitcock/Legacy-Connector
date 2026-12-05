package org.kylepitcock.legacyconnector.loader.transform.compat;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.TypeInsnNode;

/** The optional string-deduplication provider can be absent while the original model mixin is hosted. */
public final class StellarCoreStringPoolFallback {
    private static final String OWNER = "github/kasuminova/stellarcore/client/util/AutoCanonizingStringMap";
    private StellarCoreStringPoolFallback() {}

    public static boolean apply(ClassNode node) {
        if (!OWNER.equals(node.name)) return false;
        for (var method : node.methods) {
            if (!"initCanonicalizer".equals(method.name) || !"()Ljava/util/function/Function;".equals(method.desc)) continue;
            for (AbstractInsnNode n = method.instructions.getFirst(); n != null; n = n.getNext()) {
                if (!(n instanceof TypeInsnNode type) || n.getOpcode() != Opcodes.NEW || !"java/lang/IllegalStateException".equals(type.desc)) continue;
                AbstractInsnNode dup = next(n), message = next(dup), init = next(message), thrown = next(init);
                if (dup == null || dup.getOpcode() != Opcodes.DUP || !(message instanceof LdcInsnNode text)
                        || !"No valid LowerCaseStringPool implementation found!".equals(text.cst)
                        || !(init instanceof MethodInsnNode call) || call.getOpcode() != Opcodes.INVOKESPECIAL
                        || !"java/lang/IllegalStateException".equals(call.owner) || !"<init>".equals(call.name)
                        || !"(Ljava/lang/String;)V".equals(call.desc) || thrown == null || thrown.getOpcode() != Opcodes.ATHROW) continue;
                // Both original provider functions intern without changing string contents. The same-value
                // fallback loses deduplication but keeps HashMap string equality and case semantics.
                method.instructions.insertBefore(n, new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "java/util/function/Function", "identity", "()Ljava/util/function/Function;", true));
                method.instructions.insertBefore(n, new InsnNode(Opcodes.ARETURN));
                for (AbstractInsnNode instruction : new AbstractInsnNode[] {n, dup, message, init, thrown}) method.instructions.remove(instruction);
                return true;
            }
        }
        return false;
    }

    private static AbstractInsnNode next(AbstractInsnNode node) {
        if (node == null) return null;
        for (node = node.getNext(); node != null && node.getOpcode() < 0; node = node.getNext()) { }
        return node;
    }
}
