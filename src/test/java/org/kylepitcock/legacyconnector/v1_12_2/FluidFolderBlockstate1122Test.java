package org.kylepitcock.legacyconnector.v1_12_2;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import legacyconnector.v1_12_2.net.minecraftforge.fluids.Fluid;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class FluidFolderBlockstate1122Test {
    private static final String ORIGINAL = """
            {"forge_marker":1,"defaults":{"model":"forge:fluid","custom":{"fluid":"testfluid"}},
             "variants":{"normal":[{}]}}
            """;
    private static JsonObject original() { return JsonParser.parseString(ORIGINAL).getAsJsonObject(); }
    private static Fluid fluid(String name) {
        return new Fluid(name, new legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation("example:blocks/test_still"),
                new legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation("example:blocks/test_flow"));
    }
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("example", "testfluid");
    private static String contents(Map<String, Supplier<byte[]>> files, String key) {
        return new String(files.get(key).get(), StandardCharsets.UTF_8);
    }

    @Test void boundFluidUsesStillTextureForParticleAndAllStates() {
        Map<String, Supplier<byte[]>> out = new HashMap<>();
        assertTrue(FluidFolderBlockstate1122.write(original(), fluid("testfluid"), ID, out));
        var state = JsonParser.parseString(contents(out, "assets/example/blockstates/testfluid.json")).getAsJsonObject();
        assertEquals("legacyconnector:fluid_particles/example/testfluid",
                state.getAsJsonObject("variants").getAsJsonObject("").get("model").getAsString());
        var model = JsonParser.parseString(contents(out, "assets/legacyconnector/models/fluid_particles/example/testfluid.json")).getAsJsonObject();
        assertEquals("example:blocks/test_still", model.getAsJsonObject("textures").get("particle").getAsString());
        assertFalse(model.has("elements"));
    }

    @Test void convertsActualDj2FluidFolderStatesWhenAvailable() throws Exception {
        String game = System.getenv("DJ2_RESOURCE_TEST_GAME_DIR");
        org.junit.jupiter.api.Assumptions.assumeTrue(game != null && !game.isBlank());
        for (String name : java.util.List.of("remedy", "cold_iron", "mercury", "impure_mercury_iodine_mixture",
                "liquid_iodine", "growth_infusion_liquid", "bromine", "space")) {
            var path = java.nio.file.Path.of(game, "resources", "contenttweaker", "blockstates", name + ".json");
            var original = JsonParser.parseString(java.nio.file.Files.readString(path)).getAsJsonObject();
            Map<String, Supplier<byte[]>> out = new HashMap<>();
            assertTrue(FluidFolderBlockstate1122.write(original, fluid(name),
                    ResourceLocation.fromNamespaceAndPath("contenttweaker", name), out), name);
        }
    }

    @Test void leavesUnboundOtherFluidCustomVariantsAndCollisionsAlone() {
        Map<String, Supplier<byte[]>> out = new HashMap<>();
        assertFalse(FluidFolderBlockstate1122.write(original(), null, ID, out));
        assertFalse(FluidFolderBlockstate1122.write(original(), fluid("other"), ID, out));
        JsonObject badMarker = original();
        badMarker.addProperty("forge_marker", 1.5);
        assertFalse(FluidFolderBlockstate1122.write(badMarker, fluid("testfluid"), ID, out));
        badMarker.addProperty("forge_marker", "1");
        assertFalse(FluidFolderBlockstate1122.write(badMarker, fluid("testfluid"), ID, out));
        JsonObject badType = original();
        badType.getAsJsonObject("defaults").getAsJsonObject("custom").addProperty("fluid", 12);
        assertFalse(FluidFolderBlockstate1122.write(badType, fluid("testfluid"), ID, out));
        JsonObject custom = original();
        custom.getAsJsonObject("defaults").getAsJsonObject("custom").addProperty("extra", "custom");
        assertFalse(FluidFolderBlockstate1122.write(custom, fluid("testfluid"), ID, out));
        JsonObject variants = original();
        variants.getAsJsonObject("variants").add("other", new com.google.gson.JsonArray());
        assertFalse(FluidFolderBlockstate1122.write(variants, fluid("testfluid"), ID, out));
        assertTrue(out.isEmpty());
        out.put("assets/example/blockstates/testfluid.json", () -> "existing".getBytes(StandardCharsets.UTF_8));
        assertFalse(FluidFolderBlockstate1122.write(original(), fluid("testfluid"), ID, out));
        assertEquals(1, out.size());
    }
}
