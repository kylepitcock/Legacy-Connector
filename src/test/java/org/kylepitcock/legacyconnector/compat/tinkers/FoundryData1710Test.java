package org.kylepitcock.legacyconnector.compat.tinkers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Fixtures follow the real Modern Foundry 1.21.1 documents (iron material, iron ingot melting, the bronze alloy, a gold cast). */
class FoundryData1710Test {
    private static final Set<String> FLUIDS = Set.of("modernfoundry:molten_iron", "modernfoundry:molten_emerald", "modernfoundry:seared_stone",
            "modernfoundry:molten_pig_iron", "modernfoundry:earth_slime", "modernfoundry:molten_platinum", "modernfoundry:molten_aluminum");

    private static FoundryData1710.Material ardite() {
        return new FoundryData1710.Material("Ardite", 5, 750, 800, 3, 1.5f, 2, 3.0f, 25, 1.4f, 300, true);
    }

    @Test
    void fluidNames() {
        assertEquals("modernfoundry:molten_iron", FoundryData1710.nativeFluid("iron.molten", FLUIDS::contains));
        assertEquals("modernfoundry:molten_emerald", FoundryData1710.nativeFluid("emerald.liquid", FLUIDS::contains));
        assertEquals("modernfoundry:seared_stone", FoundryData1710.nativeFluid("stone.seared", FLUIDS::contains));
        assertEquals("modernfoundry:molten_pig_iron", FoundryData1710.nativeFluid("pigiron.molten", FLUIDS::contains));
        assertEquals("modernfoundry:molten_platinum", FoundryData1710.nativeFluid("shiny.molten", FLUIDS::contains));
        assertEquals("modernfoundry:molten_aluminum", FoundryData1710.nativeFluid("aluminium.molten", FLUIDS::contains));
        assertNull(FoundryData1710.nativeFluid("ardite.molten", FLUIDS::contains));
        assertNull(FoundryData1710.nativeFluid("", FLUIDS::contains));
    }

    @Test
    void units() {
        assertEquals(90, FoundryData1710.amount(144));
        assertEquals(810, FoundryData1710.amount(1296));
        // the real iron ingot recipe: 800 degrees, 90 mB, 60 ticks
        assertTrue(Math.abs(FoundryData1710.meltTime(800, 90) - 60) <= 2);
        // the real iron block recipe: 800 degrees, 810 mB, 180 ticks
        assertTrue(Math.abs(FoundryData1710.meltTime(800, 810) - 180) <= 8);
    }

    @Test
    void names() {
        assertEquals("earthslime", FoundryData1710.snake("BlueSlime"));
        assertEquals("pig_iron", FoundryData1710.snake("Pigiron"));
        assertEquals("aluminum_brass", FoundryData1710.snake("Aluminum Brass"));
        assertEquals("rock", FoundryData1710.snake("Stone"));
    }

    @Test
    void materialDocuments() {
        JsonObject definition = FoundryData1710.definition(ardite());
        assertEquals(4, definition.get("tier").getAsInt()); // clamped to the highest tier
        assertTrue(definition.get("craftable").getAsBoolean());
        JsonObject stats = FoundryData1710.stats(ardite()).getAsJsonObject("stats");
        JsonObject head = stats.getAsJsonObject("modernfoundry:head");
        assertEquals(750, head.get("durability").getAsInt());
        assertEquals(8.0f, head.get("mining_speed").getAsFloat(), 1e-6);
        assertEquals("minecraft:netherite", head.get("mining_tier").getAsString());
        assertEquals(0.5f, stats.getAsJsonObject("modernfoundry:handle").get("durability").getAsFloat(), 1e-6);
        assertTrue(stats.has("modernfoundry:binding"));
        JsonObject limb = stats.getAsJsonObject("modernfoundry:limb");
        assertEquals(-0.1f, limb.get("draw_speed").getAsFloat(), 1e-6);
        assertEquals(0.4f, limb.get("velocity").getAsFloat(), 1e-6);
        assertEquals(300, limb.get("durability").getAsInt());
        JsonObject traits = FoundryData1710.traits(ardite());
        assertEquals("modernfoundry:stonebound", traits.getAsJsonArray("default").get(0).getAsJsonObject().get("name").getAsString());
        assertEquals("modernfoundry:reinforced", traits.getAsJsonArray("default").get(1).getAsJsonObject().get("name").getAsString());
        assertNull(FoundryData1710.traits(new FoundryData1710.Material("Plain", 1, 100, 100, 1, 1f, 0, 0f, null, null, null, true)));
        assertTrue(!FoundryData1710.stats(new FoundryData1710.Material("Plain", 1, 100, 100, 1, 1f, 0, 0f, null, null, null, true))
                .getAsJsonObject("stats").has("modernfoundry:limb"));
    }

    @Test
    void materialItemValues() {
        JsonObject ingot = FoundryData1710.materialItem("a:b", new FoundryData1710.MaterialItem("x:ingot", "Ardite", 2), "legacyconnector:ardite");
        assertEquals("modernfoundry:material", ingot.get("type").getAsString());
        assertEquals(1, ingot.get("needed").getAsInt());
        assertEquals(1, ingot.get("value").getAsInt());
        JsonObject block = FoundryData1710.materialItem("a:b", new FoundryData1710.MaterialItem("x:block", "Ardite", 18), "legacyconnector:ardite");
        assertEquals(9, block.get("value").getAsInt());
        JsonObject nugget = FoundryData1710.materialItem("a:b", new FoundryData1710.MaterialItem("x:nugget", "Ardite", 1), "legacyconnector:ardite");
        assertEquals(2, nugget.get("needed").getAsInt());
    }

    @Test
    void smelteryDocuments() {
        JsonObject melting = FoundryData1710.melting("a:m", "x:ardite_ingot", "modernfoundry:molten_iron", 144, 800);
        assertEquals("modernfoundry:melting", melting.get("type").getAsString());
        assertEquals("x:ardite_ingot", melting.getAsJsonObject("ingredient").get("item").getAsString());
        assertEquals(90, melting.getAsJsonObject("result").get("amount").getAsInt());
        assertEquals("modernfoundry:molten_iron", melting.getAsJsonObject("result").get("fluid").getAsString());

        JsonObject table = FoundryData1710.casting("a:c", false, "x:cast", true, "modernfoundry:molten_iron", 144, "x:part", 60);
        assertEquals("modernfoundry:casting_table", table.get("type").getAsString());
        assertTrue(table.get("cast_consumed").getAsBoolean());
        assertEquals("x:part", table.get("result").getAsString());
        JsonObject basin = FoundryData1710.casting("a:c", true, null, false, "modernfoundry:molten_iron", 1296, "x:block", 0);
        assertEquals("modernfoundry:casting_basin", basin.get("type").getAsString());
        assertTrue(!basin.has("cast"));
        assertEquals(1, basin.get("cooling_time").getAsInt());

        JsonObject alloy = FoundryData1710.alloy("a:a", List.of("modernfoundry:molten_copper", "modernfoundry:molten_tin"), List.of(432, 144),
                "modernfoundry:molten_bronze", 576, 700);
        assertEquals("modernfoundry:alloy", alloy.get("type").getAsString());
        assertEquals(270, alloy.getAsJsonArray("inputs").get(0).getAsJsonObject().get("amount").getAsInt());
        assertEquals(360, alloy.getAsJsonObject("result").get("amount").getAsInt());

        JsonObject fuel = FoundryData1710.fuel("a:f", "modernfoundry:molten_iron", 3, 80);
        assertEquals("modernfoundry:melting_fuel", fuel.get("type").getAsString());
        assertEquals(3, fuel.get("rate").getAsInt());
    }

    @Test
    void modifierAndMaterialFluidDocuments() {
        JsonObject modifier = FoundryData1710.modifier("a:mod", "modernfoundry:haste", List.of("x:dust"));
        assertEquals("modernfoundry:modifier", modifier.get("type").getAsString());
        assertEquals("modernfoundry:haste", modifier.get("result").getAsString());
        assertEquals("x:dust", modifier.getAsJsonArray("inputs").get(0).getAsJsonObject().get("item").getAsString());
        JsonObject cast = FoundryData1710.materialFluid("a:mf", "modernfoundry:molten_iron", 90, "legacyconnector:ardite", 800);
        assertEquals("modernfoundry:material_fluid", cast.get("type").getAsString());
        assertEquals("legacyconnector:ardite", cast.get("output").getAsString());
        JsonObject melt = FoundryData1710.materialMelting("a:mm", "legacyconnector:ardite", "modernfoundry:molten_iron", 90, 800);
        assertEquals("legacyconnector:ardite", melt.get("input").getAsString());
        assertTrue(FoundryData1710.coveredNatively("minecraft:iron_ingot"));
        assertTrue(!FoundryData1710.coveredNatively("tconstruct:ingot"));
    }
}
