package org.kylepitcock.legacyconnector.compat.thaumaturge;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class LegacyAlias1122Test {
    @Test
    void mapsOnlyTheVerifiedStoneFieldsAndRequiresTheNativeBlock() {
        assertEquals("stone_ancient", LegacyBlocks1122.nativePath("stoneAncient", path -> true));
        assertEquals("stone_eldritch_tile", LegacyBlocks1122.nativePath("stoneEldritchTile", path -> true));
        assertEquals("amber_block", LegacyBlocks1122.nativePath("amberBlock", path -> true));
        assertEquals("amber_brick", LegacyBlocks1122.nativePath("amberBrick", path -> true));
        assertNull(LegacyBlocks1122.nativePath("stoneAncient", path -> false));
        assertNull(LegacyBlocks1122.nativePath("stoneEldritchTile", path -> false));
        assertNull(LegacyBlocks1122.nativePath("amberBlock", path -> false));
        assertNull(LegacyBlocks1122.nativePath("amberBrick", path -> false));
        assertEquals("stone_ancient_tile", LegacyBlocks1122.nativePath("stoneAncientTile", path -> true));
        assertEquals("stairs_ancient_tile", LegacyBlocks1122.nativePath("stairsAncient", path -> true));
        assertNull(LegacyBlocks1122.nativePath("stairsAncient", path -> false));
        assertNull(LegacyBlocks1122.nativePath("condenserlatticeDirty", path -> true));
        assertNull(LegacyBlocks1122.nativePath(null, path -> true));
    }

    @Test
    void waitsForTheNativeBlockRegistryEvent() {
        assertEquals(true, LegacyBlocks1122.isBlockRegistryEvent("minecraft", "block"));
        assertEquals(false, LegacyBlocks1122.isBlockRegistryEvent("minecraft", "item"));
        assertEquals(false, LegacyBlocks1122.isBlockRegistryEvent("thaumaturge", "block"));
    }

    @Test
    void mapsOnlyItemsWhoseNativeIdsExistAndUsesTheVerifiedEssentiaRename() {
        assertEquals("alumentum", LegacyItemIds1122.nativePath("alumentum", "alumentum"::equals));
        assertEquals("essentia_crystal", LegacyItemIds1122.nativePath("crystalEssence", "essentia_crystal"::equals));
        assertEquals("focus_3", LegacyItemIds1122.nativePath("focus3", "focus_3"::equals));
        assertEquals("goggles_revealing", LegacyItemIds1122.nativePath("goggles", "goggles_revealing"::equals));
        assertEquals("voidseer_charm", LegacyItemIds1122.nativePath("charmVoidseer", "voidseer_charm"::equals));
        assertNull(LegacyItemIds1122.nativePath("crystalEssence", path -> false));
        assertNull(LegacyItemIds1122.nativePath("casterBasic", path -> false));
    }

    @Test
    void waitsForTheNativeItemRegistryEvent() {
        assertEquals(true, LegacyItemIds1122.isItemRegistryEvent("minecraft", "item"));
        assertEquals(false, LegacyItemIds1122.isItemRegistryEvent("minecraft", "block"));
        assertEquals(false, LegacyItemIds1122.isItemRegistryEvent("thaumaturge", "item"));
    }
}
