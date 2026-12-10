package org.kylepitcock.legacyconnector.v1_7_10.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import legacyconnector.v1_7_10.net.minecraft.client.renderer.ItemRenderer;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import org.junit.jupiter.api.Test;
import sun.misc.Unsafe;

/** Verifies {@link ItemRenderer#mcc$isItemToRenderOverridden()} detects reflective overrides of {@code itemToRender}. */
class ItemRendererOverrideTest {
    @Test
    void detectsReflectiveItemToRenderOverride() throws Exception {
        ItemRenderer ir = new ItemRenderer();
        assertFalse(ir.mcc$isItemToRenderOverridden());

        var f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        Unsafe unsafe = (Unsafe) f.get(null);
        ItemStack dummyStack = (ItemStack) unsafe.allocateInstance(ItemStack.class);

        ItemRenderer.class.getField("itemToRender").set(ir, dummyStack);
        assertTrue(ir.mcc$isItemToRenderOverridden());

        ItemRenderer.class.getField("itemToRender").set(ir, null);
        assertFalse(ir.mcc$isItemToRenderOverridden());
    }
}
