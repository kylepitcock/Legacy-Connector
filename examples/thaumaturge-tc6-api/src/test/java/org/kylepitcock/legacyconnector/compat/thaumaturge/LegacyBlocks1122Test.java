package org.kylepitcock.legacyconnector.compat.thaumaturge;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class LegacyBlocks1122Test {
    @Test
    void mapsOnlyTheVerifiedStoneAncientFieldAndRequiresTheNativeBlock() {
        assertEquals("stone_ancient", LegacyBlocks1122.nativePath("stoneAncient", path -> true));
        assertNull(LegacyBlocks1122.nativePath("stoneAncient", path -> false));
        assertNull(LegacyBlocks1122.nativePath("stoneAncientTile", path -> true));
        assertNull(LegacyBlocks1122.nativePath("condenserlatticeDirty", path -> true));
        assertNull(LegacyBlocks1122.nativePath(null, path -> true));
    }

    @Test
    void waitsForTheNativeBlockRegistryEvent() {
        assertEquals(true, LegacyBlocks1122.isBlockRegistryEvent("minecraft", "block"));
        assertEquals(false, LegacyBlocks1122.isBlockRegistryEvent("minecraft", "item"));
        assertEquals(false, LegacyBlocks1122.isBlockRegistryEvent("thaumaturge", "block"));
    }
}
