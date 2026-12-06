package org.kylepitcock.legacyconnector.compat.tinkers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Set;
import org.junit.jupiter.api.Test;

class TinkersJson1710Test {
    private static final Set<String> NATIVE = Set.of("tconstruct:molten_iron", "tconstruct:molten_aluminum", "tconstruct:molten_aluminum_brass",
            "tconstruct:molten_emerald", "tconstruct:blood");

    @Test
    void legacyFluidNamesMapToExistingNativeFluidsOnly() {
        assertEquals("tconstruct:molten_iron", TinkersJson1710.nativeFluid("iron.molten", NATIVE::contains));
        assertEquals("tconstruct:molten_emerald", TinkersJson1710.nativeFluid("emerald.liquid", NATIVE::contains));
        assertEquals("tconstruct:molten_aluminum", TinkersJson1710.nativeFluid("aluminium.molten", NATIVE::contains));
        assertEquals("tconstruct:molten_aluminum_brass", TinkersJson1710.nativeFluid("alubrass.molten", NATIVE::contains));
        assertEquals("tconstruct:blood", TinkersJson1710.nativeFluid("blood", NATIVE::contains));
        assertNull(TinkersJson1710.nativeFluid("ardite.molten", NATIVE::contains));
        assertNull(TinkersJson1710.nativeFluid("", NATIVE::contains));
        assertNull(TinkersJson1710.nativeFluid(null, NATIVE::contains));
    }

    @Test
    void meltingRecipeCarriesIngredientFluidAndTemperature() {
        var json = TinkersJson1710.melting("minecraft:iron_ore", "tconstruct:molten_iron", 144, 800);
        assertEquals("tconstruct:melting", json.get("type").getAsString());
        assertEquals("minecraft:iron_ore", json.getAsJsonObject("ingredient").get("item").getAsString());
        assertEquals("tconstruct:molten_iron", json.getAsJsonObject("result").get("fluid").getAsString());
        assertEquals(144, json.getAsJsonObject("result").get("amount").getAsInt());
        assertEquals(800, json.get("temperature").getAsInt());
        assertEquals(80, json.get("time").getAsInt());
        assertEquals(10, TinkersJson1710.meltTime(5));
    }

    @Test
    void castingRecipesPickTableOrBasinAndKeepTheCastOnlyWhenThereIsOne() {
        var table = TinkersJson1710.casting(false, "tconstruct:ingot_cast", false, "tconstruct:molten_iron", 144, "minecraft:iron_ingot", 24);
        assertEquals("tconstruct:casting_table", table.get("type").getAsString());
        assertEquals("tconstruct:ingot_cast", table.getAsJsonObject("cast").get("item").getAsString());
        assertFalse(table.get("cast_consumed").getAsBoolean());
        assertEquals("tconstruct:molten_iron", table.getAsJsonObject("fluid").get("name").getAsString());
        var basin = TinkersJson1710.casting(true, null, false, "tconstruct:molten_iron", 1296, "minecraft:iron_block", 0);
        assertEquals("tconstruct:casting_basin", basin.get("type").getAsString());
        assertFalse(basin.has("cast"));
        assertEquals(1, basin.get("cooling_time").getAsInt());
    }
}
