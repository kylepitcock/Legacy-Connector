package org.kylepitcock.legacyconnector.loader.transform.compat;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/** An empty Thaumic Additions essentia container returns null, including when JEI asks for its subtype. */
public final class ThaumicAdditionsJei1122 {
    private static final String CLASS = "org/zeith/thaumicadditions/compat/jei/ThaumAddJEI";
    private static final String CONTAINER = "thaumcraft/api/aspects/IEssentiaContainerItem";
    private static final String ASPECTS = "thaumcraft/api/aspects/AspectList";
    private static final String STACK = "legacyconnector/v1_12_2/net/minecraft/item/ItemStack";

    private ThaumicAdditionsJei1122() {}

    public static boolean apply(ClassNode node) {
        if (!CLASS.equals(node.name)) return false;
        for (var method : node.methods) {
            if (!"lambda$registerItemSubtypes$0".equals(method.name) || (method.access & Opcodes.ACC_STATIC) == 0
                    || !("(L" + STACK + ";)Ljava/lang/String;").equals(method.desc)) continue;
            for (AbstractInsnNode n : method.instructions.toArray()) {
                if (!(n instanceof MethodInsnNode call) || call.getOpcode() != Opcodes.INVOKEINTERFACE
                        || !CONTAINER.equals(call.owner) || !"getAspects".equals(call.name)
                        || !("(L" + STACK + ";)L" + ASPECTS + ";").equals(call.desc)) continue;
                AbstractInsnNode stackArg = previous(call), containerArg = previous(stackArg), saveBuilder = previous(containerArg);
                if (!(stackArg instanceof VarInsnNode s) || s.getOpcode() != Opcodes.ALOAD || s.var != 0
                        || !(containerArg instanceof VarInsnNode c) || c.getOpcode() != Opcodes.ALOAD || c.var != 1
                        || !(saveBuilder instanceof VarInsnNode b) || b.getOpcode() != Opcodes.ASTORE || b.var != 2) continue;
                AbstractInsnNode next = call.getNext();
                while (next != null && next.getOpcode() < 0) next = next.getNext();
                if (!(next instanceof FieldInsnNode field) || field.getOpcode() != Opcodes.GETFIELD
                        || !ASPECTS.equals(field.owner) || !"aspects".equals(field.name)
                        || !"Ljava/util/LinkedHashMap;".equals(field.desc)) continue;
                // The original next compressed frame appends both the builder and iterator.
                // Our added frame already contains the builder, so preserve the original
                // full locals by making that frame append only the iterator.
                FrameNode nextFrame = null;
                for (AbstractInsnNode p = field.getNext(); p != null; p = p.getNext()) {
                    if (p instanceof FrameNode frame) { nextFrame = frame; break; }
                }
                if (nextFrame == null || nextFrame.type != Opcodes.F_APPEND || nextFrame.local == null
                        || nextFrame.local.size() != 2 || !"java/lang/StringBuilder".equals(nextFrame.local.get(0))
                        || !"java/util/Iterator".equals(nextFrame.local.get(1))) continue;
                // Preserve the returned list on the populated path; the existing lambda also
                // returns "" for an item with no essentia container.
                LabelNode populated = new LabelNode();
                InsnList guard = new InsnList();
                guard.add(new InsnNode(Opcodes.DUP));
                guard.add(new JumpInsnNode(Opcodes.IFNONNULL, populated));
                guard.add(new InsnNode(Opcodes.POP));
                guard.add(new LdcInsnNode(""));
                guard.add(new InsnNode(Opcodes.ARETURN));
                guard.add(populated);
                guard.add(new FrameNode(Opcodes.F_FULL, 3, new Object[] {STACK, CONTAINER, "java/lang/StringBuilder"},
                        1, new Object[] {ASPECTS}));
                method.instructions.insert(call, guard);
                nextFrame.local.remove(0);
                method.maxStack = Math.max(method.maxStack, 2);
                return true;
            }
        }
        return false;
    }

    private static AbstractInsnNode previous(AbstractInsnNode node) {
        if (node == null) return null;
        do { node = node.getPrevious(); } while (node != null && node.getOpcode() < 0);
        return node;
    }
}
