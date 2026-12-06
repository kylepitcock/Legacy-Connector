package org.kylepitcock.legacyconnector.v1_12_2;

import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.function.Supplier;
import legacyconnector.v1_12_2.net.minecraftforge.fluids.Fluid;
import net.minecraft.resources.ResourceLocation;
import org.kylepitcock.legacyconnector.v1_12_2.client.Sprites1122;

/** Translates the simple Forge fluid folder state only for a fluid already bound to the native renderer. */
final class FluidFolderBlockstate1122 {
    private FluidFolderBlockstate1122() {}

    static boolean write(JsonObject original, Fluid fluid, ResourceLocation id, Map<String, Supplier<byte[]>> out) {
        if (fluid == null || original == null) return false;
        try {
            if (!original.keySet().equals(java.util.Set.of("forge_marker", "defaults", "variants"))
                    || !original.get("forge_marker").isJsonPrimitive()
                    || !original.getAsJsonPrimitive("forge_marker").isNumber()
                    || !"1".equals(original.getAsJsonPrimitive("forge_marker").getAsString())) return false;
            JsonObject defaults = original.getAsJsonObject("defaults");
            JsonObject variants = original.getAsJsonObject("variants");
            if (!defaults.keySet().equals(java.util.Set.of("model", "custom"))
                    || !defaults.get("model").isJsonPrimitive()
                    || !defaults.getAsJsonPrimitive("model").isString()
                    || !"forge:fluid".equals(defaults.get("model").getAsString())
                    || !variants.keySet().equals(java.util.Set.of("normal"))) return false;
            JsonObject custom = defaults.getAsJsonObject("custom");
            if (!custom.keySet().equals(java.util.Set.of("fluid"))
                    || !custom.get("fluid").isJsonPrimitive()
                    || !custom.getAsJsonPrimitive("fluid").isString()
                    || !fluid.getName().equals(custom.get("fluid").getAsString())) return false;
            var normal = variants.get("normal");
            if (!normal.isJsonArray() || normal.getAsJsonArray().size() != 1
                    || !normal.getAsJsonArray().get(0).isJsonObject()
                    || !normal.getAsJsonArray().get(0).getAsJsonObject().isEmpty()) return false;
            var still = fluid.getStill();
            if (still == null) return false;
            ResourceLocation sprite = Sprites1122.modernName(still.toString());
            String modelPath = "fluid_particles/" + id.getNamespace() + "/" + id.getPath();
            String modelFile = "assets/legacyconnector/models/" + modelPath + ".json";
            String stateFile = "assets/" + id.getNamespace() + "/blockstates/" + id.getPath() + ".json";
            if (out.containsKey(modelFile) || out.containsKey(stateFile)) return false;
            JsonObject textures = new JsonObject();
            textures.addProperty("particle", sprite.toString());
            JsonObject model = new JsonObject();
            model.add("textures", textures);
            JsonObject variant = new JsonObject();
            variant.addProperty("model", "legacyconnector:" + modelPath);
            JsonObject modernVariants = new JsonObject();
            modernVariants.add("", variant);
            JsonObject state = new JsonObject();
            state.add("variants", modernVariants);
            byte[] modelBytes = model.toString().getBytes(StandardCharsets.UTF_8);
            byte[] stateBytes = state.toString().getBytes(StandardCharsets.UTF_8);
            Sprites1122.register(still.toString());
            out.put(modelFile, () -> modelBytes);
            out.put(stateFile, () -> stateBytes);
            return true;
        } catch (RuntimeException | LinkageError malformedOrUnsupported) {
            return false;
        }
    }
}
