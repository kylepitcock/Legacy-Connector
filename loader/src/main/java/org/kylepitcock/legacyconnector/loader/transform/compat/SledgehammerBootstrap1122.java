package org.kylepitcock.legacyconnector.loader.transform.compat;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;

/** Restore the original mixin plugin's initialization before the platform constructor checks it. */
public final class SledgehammerBootstrap1122 {
    private SledgehammerBootstrap1122() {}

    public static void apply(ClassNode node) {
        if (!"io/github/lxgaming/sledgehammer/SledgehammerPlatform".equals(node.name)) return;
        for (var method : node.methods) {
            if (!"<init>".equals(method.name) || !"()V".equals(method.desc)) continue;
            for (var insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode call) || call.getOpcode() != Opcodes.INVOKESTATIC
                        || !"io/github/lxgaming/sledgehammer/Sledgehammer".equals(call.owner)
                        || !"getInstance".equals(call.name)
                        || !"()Lio/github/lxgaming/sledgehammer/Sledgehammer;".equals(call.desc)) continue;
                method.instructions.insertBefore(call, new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "io/github/lxgaming/sledgehammer/Sledgehammer", "init", "()Z", false));
                method.instructions.insertBefore(call, new InsnNode(Opcodes.POP));
                return;
            }
        }
    }
}
