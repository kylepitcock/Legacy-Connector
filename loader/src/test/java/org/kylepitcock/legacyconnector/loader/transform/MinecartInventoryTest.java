package org.kylepitcock.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.*;

import org.kylepitcock.legacyconnector.loader.LegacyVersion;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.tree.ClassNode;

class MinecartInventoryTest {
    private static ClassNode cart() {
        ClassNode node = new ClassNode();
        node.name = "mod/EntityCartChest";
        node.superName = "legacyconnector/v1_7_10/net/minecraft/entity/item/EntityMinecart";
        return node;
    }

    @Test
    void cartsOfVersionsBeforeOneSixAreInventories() {
        ClassNode node = cart();
        assertTrue(ForwardRedirects.minecartIsInventory(node, LegacyVersion.V1_4_7));
        assertEquals(1, node.interfaces.size());
        assertFalse(ForwardRedirects.minecartIsInventory(node, LegacyVersion.V1_4_7));
    }

    @Test
    void laterCartsAreNot() {
        assertFalse(ForwardRedirects.minecartIsInventory(cart(), LegacyVersion.V1_6_4));
        assertFalse(ForwardRedirects.minecartIsInventory(cart(), LegacyVersion.V1_7_10));
    }
}
