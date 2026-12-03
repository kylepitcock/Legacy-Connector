package org.kylepitcock.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.kylepitcock.legacyconnector.loader.LegacyVersion;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

class Wildcard147Test {
    private static final String STACK = "legacyconnector/v1_7_10/net/minecraft/item/ItemStack";

    private static ClassNode withCall(int opcode, String name, String desc) {
        ClassNode node = new ClassNode();
        node.name = "mod/Foo";
        node.superName = "java/lang/Object";
        MethodNode m = new MethodNode(Opcodes.ACC_PUBLIC, "run", "()V", null, null);
        m.instructions.add(new MethodInsnNode(opcode, STACK, name, desc, false));
        node.methods.add(m);
        return node;
    }

    @Test
    void theDamageOfAConstructedStackIsMappedBeforeTheCall() {
        ClassNode node = withCall(Opcodes.INVOKESPECIAL, "<init>", "(Llegacyconnector/v1_7_10/net/minecraft/block/Block;II)V");
        assertEquals(1, Wildcard147.apply(node, LegacyVersion.V1_4_7));
        MethodInsnNode first = (MethodInsnNode) node.methods.get(0).instructions.getFirst();
        assertEquals("wildcardDamageIn", first.name);
    }

    @Test
    void getItemDamageBecomesTheHelper() {
        ClassNode node = withCall(Opcodes.INVOKEVIRTUAL, "getItemDamage", "()I");
        assertEquals(1, Wildcard147.apply(node, LegacyVersion.V1_4_7));
        MethodInsnNode m = (MethodInsnNode) node.methods.get(0).instructions.getFirst();
        assertEquals(Opcodes.INVOKESTATIC, m.getOpcode());
        assertEquals("(L" + STACK + ";)I", m.desc);
    }

    @Test
    void laterVersionsAreLeftAlone() {
        assertEquals(0, Wildcard147.apply(withCall(Opcodes.INVOKEVIRTUAL, "getItemDamage", "()I"), LegacyVersion.V1_5_2));
    }
}
