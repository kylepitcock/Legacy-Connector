package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import legacyconnector.v1_12_2.net.minecraft.item.Item;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ItemBridge1122SubtypeTest {
    @Test
    void failedSubtypeCallbackDoesNotAbortRegistrationAndIsRetried() {
        class DeferredItem extends Item {
            boolean ready;
            @Override public boolean getHasSubtypes() {
                if (!ready) throw new IllegalStateException("dependency not ready");
                return true;
            }
        }
        DeferredItem item = new DeferredItem();
        assertFalse(ItemBridge1122.hasSubtypes(item));
        assertEquals(java.util.List.of(0), ItemBridge1122.metas(item));
        item.ready = true;
        assertTrue(ItemBridge1122.hasSubtypes(item));
    }
}
