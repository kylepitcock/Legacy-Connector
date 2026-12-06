package org.kylepitcock.legacyconnector.loader.transform.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

class JadeProviderCompat1201Test implements Opcodes {
    private static final String TOOLTIP = "snownee/jade/api/ITooltip";
    private static final String ACCESSOR = "snownee/jade/api/Accessor";
    private static final String PLUGIN_CONFIG = "snownee/jade/api/config/IPluginConfig";
    private static final String ENTITY_PROVIDER = "snownee/jade/api/IEntityComponentProvider";
    private static final String ENTITY_ACCESSOR = "snownee/jade/api/EntityAccessor";
    private static final String BLOCK_PROVIDER = "snownee/jade/api/IBlockComponentProvider";
    private static final String BLOCK_ACCESSOR = "snownee/jade/api/BlockAccessor";
    private static final String ERASED_DESC = "(L" + TOOLTIP + ";L" + ACCESSOR + ";L" + PLUGIN_CONFIG + ";)V";

    @Test
    void entityProviderGetsErasedAccessorBridge() {
        ClassNode node = provider("example/EntityProvider", ENTITY_PROVIDER, ENTITY_ACCESSOR);

        assertEquals(1, JadeProviderCompat1201.apply(node));

        MethodNode bridge = find(node, ERASED_DESC);
        assertNotNull(bridge);
        assertEquals(ACC_PUBLIC | ACC_BRIDGE | ACC_SYNTHETIC, bridge.access);
        assertForwarding(bridge, node.name, ENTITY_ACCESSOR);
        assertEquals(0, JadeProviderCompat1201.apply(node), "bridge generation is idempotent");
        assertEmittable(node);
    }

    @Test
    void blockProviderGetsErasedAccessorBridge() {
        ClassNode node = provider("example/BlockProvider", BLOCK_PROVIDER, BLOCK_ACCESSOR);

        assertEquals(1, JadeProviderCompat1201.apply(node));

        assertForwarding(find(node, ERASED_DESC), node.name, BLOCK_ACCESSOR);
        assertEmittable(node);
    }

    @Test
    void unrelatedAndAlreadyBridgedClassesStayUntouched() {
        ClassNode unrelated = provider("example/Other", "example/OtherProvider", ENTITY_ACCESSOR);
        ClassNode alreadyBridged = provider("example/AlreadyBridged", ENTITY_PROVIDER, ENTITY_ACCESSOR);
        MethodNode bridge = new MethodNode(ACC_PUBLIC | ACC_BRIDGE | ACC_SYNTHETIC, "appendTooltip", ERASED_DESC, null, null);
        alreadyBridged.methods.add(bridge);

        assertEquals(0, JadeProviderCompat1201.apply(unrelated));
        assertEquals(0, JadeProviderCompat1201.apply(alreadyBridged));
        assertNull(find(unrelated, ERASED_DESC));
    }

    private static ClassNode provider(String name, String providerInterface, String accessor) {
        ClassNode node = new ClassNode();
        node.version = V17;
        node.access = ACC_PUBLIC;
        node.name = name;
        node.superName = "java/lang/Object";
        node.interfaces = List.of(providerInterface);
        MethodNode method = new MethodNode(ACC_PUBLIC, "appendTooltip",
                "(L" + TOOLTIP + ";L" + accessor + ";L" + PLUGIN_CONFIG + ";)V", null, null);
        method.instructions.add(new org.objectweb.asm.tree.InsnNode(RETURN));
        method.maxStack = 0;
        method.maxLocals = 4;
        node.methods.add(method);
        return node;
    }

    private static MethodNode find(ClassNode node, String descriptor) {
        for (MethodNode method : node.methods) {
            if ("appendTooltip".equals(method.name) && descriptor.equals(method.desc)) return method;
        }
        return null;
    }

    private static void assertForwarding(MethodNode bridge, String owner, String accessor) {
        assertNotNull(bridge);
        boolean cast = false;
        MethodInsnNode invocation = null;
        for (AbstractInsnNode instruction : bridge.instructions) {
            if (instruction instanceof TypeInsnNode type && type.getOpcode() == CHECKCAST) {
                assertEquals(accessor, type.desc);
                cast = true;
            } else if (instruction instanceof MethodInsnNode call) {
                invocation = call;
            }
        }
        assertTrue(cast, "generic accessor is narrowed to the original specialized accessor");
        assertNotNull(invocation);
        assertEquals(INVOKEVIRTUAL, invocation.getOpcode());
        assertEquals(owner, invocation.owner);
        assertEquals("appendTooltip", invocation.name);
        assertEquals("(L" + TOOLTIP + ";L" + accessor + ";L" + PLUGIN_CONFIG + ";)V", invocation.desc);
        assertTrue(bridge.instructions.getFirst() instanceof VarInsnNode first && first.getOpcode() == ALOAD && first.var == 0);
    }

    private static void assertEmittable(ClassNode node) {
        ClassWriter writer = new ClassWriter(0);
        node.accept(writer);
        assertTrue(writer.toByteArray().length > 0);
    }
}
