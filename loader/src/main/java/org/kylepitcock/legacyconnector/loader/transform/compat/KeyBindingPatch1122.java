package org.kylepitcock.legacyconnector.loader.transform.compat;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Preserve the original overwrite for patched bindings; use the shim poll for ordinary bindings. */
public final class KeyBindingPatch1122 {
    private static final String MIXIN = "com/kbp/client/mixin/GameSettingsMixin";
    private static final String INTERFACE = "com/kbp/client/api/IPatchedKeyBinding";
    private static final String BINDING = "legacyconnector/v1_12_2/net/minecraft/client/settings/KeyBinding";
    private static final String SETTINGS = "legacyconnector/v1_12_2/net/minecraft/client/settings/GameSettings";
    private static final String DESC = "(Llegacyconnector/v1_12_2/net/minecraft/client/settings/KeyBinding;)Z";
    private KeyBindingPatch1122() {}

    public static boolean apply(ClassNode node) {
        if (!MIXIN.equals(node.name)) return false;
        for (var method : node.methods) {
            if (!"isKeyDown".equals(method.name) || !DESC.equals(method.desc)
                    || (method.access & Opcodes.ACC_STATIC) == 0) continue;
            // Only the observed original entry sequence is safe to bypass: it reads the same
            // key code as the shim poll, then immediately casts that very argument.
            var first = next(method.instructions.getFirst());
            var code = next(first == null ? null : first.getNext());
            var save = next(code == null ? null : code.getNext());
            var arg = next(save == null ? null : save.getNext());
            var cast = next(arg == null ? null : arg.getNext());
            var combos = next(cast == null ? null : cast.getNext());
            if (!(first instanceof VarInsnNode a) || a.getOpcode() != Opcodes.ALOAD || a.var != 0
                    || !(code instanceof MethodInsnNode key) || key.getOpcode() != Opcodes.INVOKEVIRTUAL
                    || !BINDING.equals(key.owner) || !"getKeyCode".equals(key.name) || !"()I".equals(key.desc)
                    || !(save instanceof VarInsnNode s) || s.getOpcode() != Opcodes.ISTORE || s.var != 1
                    || !(arg instanceof VarInsnNode b) || b.getOpcode() != Opcodes.ALOAD || b.var != 0
                    || !(cast instanceof TypeInsnNode t) || t.getOpcode() != Opcodes.CHECKCAST || !INTERFACE.equals(t.desc)
                    || !(combos instanceof MethodInsnNode call) || call.getOpcode() != Opcodes.INVOKEINTERFACE
                    || !INTERFACE.equals(call.owner) || !"getCmbKeys".equals(call.name)
                    || !"()Lcom/google/common/collect/ImmutableSet;".equals(call.desc)) return false;
            LabelNode original = new LabelNode();
            InsnList guard = new InsnList();
            guard.add(new VarInsnNode(Opcodes.ALOAD, 0));
            guard.add(new TypeInsnNode(Opcodes.INSTANCEOF, INTERFACE));
            guard.add(new JumpInsnNode(Opcodes.IFNE, original));
            guard.add(new VarInsnNode(Opcodes.ALOAD, 0));
            guard.add(new MethodInsnNode(Opcodes.INVOKESTATIC, SETTINGS, "mcc$isKeyDown", DESC, false));
            guard.add(new InsnNode(Opcodes.IRETURN));
            guard.add(original);
            guard.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
            method.instructions.insert(guard);
            method.maxStack = Math.max(method.maxStack, 1);
            return true;
        }
        return false;
    }

    private static org.objectweb.asm.tree.AbstractInsnNode next(org.objectweb.asm.tree.AbstractInsnNode node) {
        while (node != null && node.getOpcode() < 0) node = node.getNext();
        return node;
    }
}
