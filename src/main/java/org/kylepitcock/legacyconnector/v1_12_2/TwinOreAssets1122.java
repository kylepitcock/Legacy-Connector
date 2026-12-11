package org.kylepitcock.legacyconnector.v1_12_2;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.TwinOres1122;
import org.slf4j.LoggerFactory;

/**
 * Models of the deepslate ore variants: the base ore's blockstate and item models, each model re-parented with deepslate textures (the stone
 * texture itself, or a mod texture with its stone background replaced).
 */
final class TwinOreAssets1122 {
    private final Map<String, Supplier<byte[]>> out;
    private final Map<String, String> models = new HashMap<>();

    private TwinOreAssets1122(Map<String, Supplier<byte[]>> out) {
        this.out = out;
    }

    static void contribute(Map<String, Supplier<byte[]>> out) {
        var assets = new TwinOreAssets1122(out);
        assets.addSubtypes();
        for (var t : TwinOres1122.all()) {
            try {
                assets.add(t);
            } catch (RuntimeException e) {
                LoggerFactory.getLogger("LegacyConnector/Assets").warn("No deepslate models for {}: {}", BuiltInRegistries.BLOCK.getKey(t.block()), e.toString());
            }
        }
    }

    /** The blockstate of a split block's other blocks (SubtypeBlocks1122): the original's, which names a model per metadata. */
    private void addSubtypes() {
        for (var parts : org.kylepitcock.legacyconnector.v1_12_2.bridge.SubtypeBlocks1122.splits()) {
            ResourceLocation base = BuiltInRegistries.BLOCK.getKey(parts.get(0).block());
            JsonObject state = json("assets/" + base.getNamespace() + "/blockstates/" + base.getPath() + ".json");
            if (state == null) continue;
            for (int i = 1; i < parts.size(); i++) {
                ResourceLocation id = BuiltInRegistries.BLOCK.getKey(parts.get(i).block());
                put("assets/" + id.getNamespace() + "/blockstates/" + id.getPath() + ".json", state);
            }
        }
    }

    private void add(TwinOres1122.Twin t) {
        ResourceLocation base = BuiltInRegistries.BLOCK.getKey(t.base());
        ResourceLocation twin = BuiltInRegistries.BLOCK.getKey(t.block());
        JsonObject state = json("assets/" + base.getNamespace() + "/blockstates/" + base.getPath() + ".json");
        if (state != null) put("assets/" + twin.getNamespace() + "/blockstates/" + twin.getPath() + ".json", repoint(state));
        for (var item : t.items().values()) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            String baseModel = id.getNamespace() + ":item/" + id.getPath().substring(0, id.getPath().length() - "_deepslate".length());
            JsonObject model = new JsonObject();
            model.addProperty("parent", deep(baseModel));
            put("assets/" + id.getNamespace() + "/models/item/" + id.getPath() + ".json", model);
        }
    }

    private JsonElement repoint(JsonElement e) {
        if (e instanceof JsonArray a) {
            JsonArray r = new JsonArray();
            a.forEach(x -> r.add(repoint(x)));
            return r;
        }
        if (!(e instanceof JsonObject o)) return e;
        JsonObject r = new JsonObject();
        for (var en : o.entrySet()) {
            r.add(en.getKey(), en.getKey().equals("model") && en.getValue().isJsonPrimitive()
                    ? new com.google.gson.JsonPrimitive(deep(en.getValue().getAsString())) : repoint(en.getValue()));
        }
        return r;
    }

    /** The deepslate form of a model, or the model itself when none of its textures changes. */
    private String deep(String model) {
        String known = models.get(model);
        if (known != null) return known;
        Map<String, String> textures = new LinkedHashMap<>();
        String at = model;
        for (int depth = 0; at != null && depth < 16; depth++) {
            ResourceLocation id = ResourceLocation.tryParse(at);
            JsonObject json = id == null ? null : json("assets/" + id.getNamespace() + "/models/" + id.getPath() + ".json");
            if (json == null) break;
            if (json.get("textures") instanceof JsonObject tx) {
                for (var en : tx.entrySet()) if (en.getValue().isJsonPrimitive()) textures.putIfAbsent(en.getKey(), en.getValue().getAsString());
            }
            at = json.has("parent") ? json.get("parent").getAsString() : null;
        }
        JsonObject changed = new JsonObject();
        for (var en : textures.entrySet()) {
            String replaced = en.getValue().startsWith("#") ? null : texture(en.getValue());
            if (replaced != null) changed.addProperty(en.getKey(), replaced);
        }
        String result = model;
        if (changed.size() > 0) {
            ResourceLocation id = ResourceLocation.parse(model);
            result = id.getNamespace() + ":block/deepslate_ore/" + id.getPath();
            JsonObject json = new JsonObject();
            json.addProperty("parent", model);
            json.add("textures", changed);
            put("assets/" + id.getNamespace() + "/models/block/deepslate_ore/" + id.getPath() + ".json", json);
        }
        models.put(model, result);
        return result;
    }

    private String texture(String sprite) {
        ResourceLocation id = ResourceLocation.tryParse(sprite.toLowerCase(Locale.ROOT));
        if (id == null) return null;
        if (id.getNamespace().equals("minecraft")) {
            return id.getPath().equals("block/stone") || id.getPath().equals("blocks/stone") ? "minecraft:block/deepslate" : null;
        }
        byte[] png = bytes("assets/" + id.getNamespace() + "/textures/" + id.getPath() + ".png");
        byte[] recolored = png == null ? null : org.kylepitcock.legacyconnector.v1_7_10.client.OreBackgrounds.onDeepslate(png, id.getPath());
        if (recolored == null) return null;
        out.put("assets/" + id.getNamespace() + "/textures/" + id.getPath() + "_deepslate.png", () -> recolored);
        byte[] animation = bytes("assets/" + id.getNamespace() + "/textures/" + id.getPath() + ".png.mcmeta");
        if (animation != null) out.put("assets/" + id.getNamespace() + "/textures/" + id.getPath() + "_deepslate.png.mcmeta", () -> animation);
        return id + "_deepslate";
    }

    private byte[] bytes(String path) {
        var generated = out.get(path);
        if (generated != null) return generated.get();
        try (InputStream in = Thread.currentThread().getContextClassLoader().getResourceAsStream(path)) {
            return in == null ? null : in.readAllBytes();
        } catch (IOException e) {
            return null;
        }
    }

    private JsonObject json(String path) {
        byte[] b = bytes(path);
        if (b == null) return null;
        try {
            return JsonParser.parseString(new String(b, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private void put(String path, JsonElement json) {
        byte[] bytes = json.toString().getBytes(StandardCharsets.UTF_8);
        out.put(path, () -> bytes);
    }
}
