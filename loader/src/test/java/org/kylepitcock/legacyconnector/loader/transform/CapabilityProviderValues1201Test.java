package org.kylepitcock.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** A lambda returning a block entity as the 1.20.1 CapabilityProvider (Hyperlink) no longer fails verification. */
class CapabilityProviderValues1201Test implements Opcodes {
    private static final String P = CapabilityProviderValues1201.PROVIDER;

    @Test
    void providerInOwnDescriptorsBecomesObject() {
        ClassNode node = new ClassNode();
        node.version = V17;
        node.name = "m/Menu";
        node.superName = "java/lang/Object";
        MethodNode m = new MethodNode(ACC_PRIVATE | ACC_STATIC, "lambda$new$0", "(Lnet/minecraft/world/level/block/entity/BlockEntity;)L" + P + ";", null, null);
        m.instructions.add(new VarInsnNode(ALOAD, 0));
        m.instructions.add(new InsnNode(ARETURN));
        node.methods.add(m);

        assertEquals(1, CapabilityProviderValues1201.apply(node, Set.of("m/Menu")));
        assertEquals("(Lnet/minecraft/world/level/block/entity/BlockEntity;)Ljava/lang/Object;", m.desc);
        assertEquals(0, CapabilityProviderValues1201.apply(node, Set.of("m/Menu")));
    }

    @Test
    void subclassesOfTheProviderAreLeftAlone() {
        ClassNode node = new ClassNode();
        node.version = V17;
        node.name = "m/Own";
        node.superName = P;
        node.methods.add(new MethodNode(ACC_PUBLIC, "get", "()L" + P + ";", null, null));
        assertEquals(0, CapabilityProviderValues1201.apply(node, Set.of("m/Own")));
    }
}
