package org.kylepitcock.legacyconnector.v1_12_2.client;

import java.io.Reader;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.IBakedModel;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.resources.ResourceLocation;

/**
 * Forge 1.12's {@code IModel.bake(state, format, textureGetter)} of a json model: the model baked with the sprites the mod's getter gives for
 * the model's textures (EnderIO's paint registry bakes a vanilla wall model with the paint block's sprite for every texture). The game's own
 * baked model of that location has the textures of its json, so this bakes the json again, through the vanilla baking code, with the getter.
 */
public final class JsonBake1122 {
    private JsonBake1122() {}

    /** The model at a modern model location baked with the mod's sprites, or null when it is no plain json model. */
    public static IBakedModel bake(ResourceLocation location, Function<legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation, TextureAtlasSprite> getter) {
        Map<ResourceLocation, BlockModel> cache = new HashMap<>();
        return bake(location, load(location, cache), cache, getter, BlockModelRotation.X0_Y0);
    }

    /**
     * A json model with texture variables set and a rotation, as Forge's retextured vanilla model baked ({@code IModel.retexture(...).bake(rotation)}):
     * a model of its own whose parent is the json. Null when the json does not resolve.
     */
    public static IBakedModel bake(ResourceLocation location, Map<String, String> textures, int x, int y, boolean uvlock,
            Function<legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation, TextureAtlasSprite> getter) {
        try {
            Map<ResourceLocation, BlockModel> cache = new HashMap<>();
            if (load(location, cache) == null) return null;
            com.google.gson.JsonObject json = new com.google.gson.JsonObject();
            json.addProperty("parent", location.toString());
            if (textures != null && !textures.isEmpty()) {
                com.google.gson.JsonObject t = new com.google.gson.JsonObject();
                textures.forEach((key, value) -> {
                    // Legacy ResourceLocation lowercases resource IDs. Retexture values reach the
                    // modern JSON parser as raw strings, so apply that same conversion here while
                    // preserving case-sensitive #texture-variable references and empty values.
                    if (value != null && !value.isEmpty() && !value.startsWith("#")) {
                        value = new legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation(value).toString();
                    }
                    t.addProperty(key, value);
                });
                json.add("textures", t);
            }
            BlockModel model = BlockModel.fromStream(new java.io.StringReader(json.toString()));
            var rotation = BlockModelRotation.by(Math.floorMod(x, 360), Math.floorMod(y, 360));
            net.minecraft.client.resources.model.ModelState state = !uvlock ? rotation : new net.minecraft.client.resources.model.ModelState() {
                @Override
                public com.mojang.math.Transformation getRotation() {
                    return rotation.getRotation();
                }

                @Override
                public boolean isUvLocked() {
                    return true;
                }
            };
            return bake(location, model, cache, getter, state);
        } catch (RuntimeException | LinkageError e) {
            RenderErrors1122.report("baking the retextured json model " + location, e);
            return null;
        }
    }

    /**
     * A model written in code ({@code {"parent": ..., "textures": {...}}}, a blockstate variant that names a model and overrides its textures)
     * baked with the game's sprites and the variant's rotation; null when its parent chain does not resolve.
     */
    public static IBakedModel bakeVariant(String json, int x, int y) {
        try {
            Map<ResourceLocation, BlockModel> cache = new HashMap<>();
            BlockModel model = BlockModel.fromStream(new java.io.StringReader(json));
            var rotation = BlockModelRotation.by(Math.floorMod(x, 360), Math.floorMod(y, 360));
            return bake(ResourceLocation.parse("legacyconnector:variant"), model, cache, legacyconnector.v1_12_2.net.minecraftforge.client.model.ModelLoader.defaultTextureGetter(), rotation);
        } catch (RuntimeException | LinkageError e) {
            RenderErrors1122.report("baking a blockstate variant model", e);
            return null;
        }
    }

    private static IBakedModel bake(ResourceLocation location, BlockModel model, Map<ResourceLocation, BlockModel> cache,
            Function<legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation, TextureAtlasSprite> getter, net.minecraft.client.resources.model.ModelState rotation) {
        try {
            if (model == null) return null;
            model.resolveParents(id -> {
                BlockModel parent = load(id, cache);
                return parent == null ? null : (UnbakedModel) parent;
            });
            var sprites = new Function<net.minecraft.client.resources.model.Material, net.minecraft.client.renderer.texture.TextureAtlasSprite>() {
                @Override
                public net.minecraft.client.renderer.texture.TextureAtlasSprite apply(net.minecraft.client.resources.model.Material material) {
                    ResourceLocation texture = material.texture();
                    String path = texture.getPath();
                    if (path.startsWith("block/")) path = "blocks/" + path.substring(6);
                    else if (path.startsWith("item/")) path = "items/" + path.substring(5);
                    TextureAtlasSprite legacy = getter.apply(new legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation(texture.getNamespace(), path));
                    var modern = legacy == null ? null : legacy.mcc$modern();
                    return modern != null ? modern : Minecraft.getInstance().getModelManager().getMissingModel().getParticleIcon();
                }
            };
            ModelBaker baker = (ModelBaker) Proxy.newProxyInstance(JsonBake1122.class.getClassLoader(), new Class<?>[] {ModelBaker.class},
                    (proxy, method, args) -> {
                        if (method.getName().equals("getModelTextureGetter")) return sprites;
                        if (method.getReturnType() == boolean.class) return false;
                        return null;
                    });
            var baked = model.getRootModel() == net.minecraft.client.resources.model.ModelBakery.GENERATION_MARKER
                    ? new net.minecraft.client.renderer.block.model.ItemModelGenerator().generateBlockModel(sprites, model)
                            .bake(baker, model, sprites, rotation, false)
                    : model.bake(baker, sprites, rotation);
            return baked == null ? null : Models1122.legacy(baked);
        } catch (RuntimeException | LinkageError e) {
            RenderErrors1122.report("baking the json model " + location + " with a mod's textures", e);
            return null;
        }
    }

    private static BlockModel load(ResourceLocation id, Map<ResourceLocation, BlockModel> cache) {
        // a flat item model's chain ends in this marker, which the game's baking turns into the extruded item quads
        if (id.getPath().equals("builtin/generated")) return net.minecraft.client.resources.model.ModelBakery.GENERATION_MARKER;
        if (id.getPath().startsWith("builtin/")) return null;
        BlockModel known = cache.get(id);
        if (known != null) return known;
        try {
            var resource = Minecraft.getInstance().getResourceManager().getResource(id.withPrefix("models/").withSuffix(".json"));
            if (resource.isEmpty() && "minecraft".equals(id.getNamespace())) {
                // vanilla models renamed since 1.12 (the oak fence gate models were "oak_fence_gate_closed", "oak_wall_gate_open"...)
                String path = id.getPath()
                        .replaceAll("^block/(.+)_fence_gate_closed$", "block/$1_fence_gate")
                        .replaceAll("^block/(.+)_wall_gate_closed$", "block/$1_fence_gate_wall")
                        .replaceAll("^block/(.+)_wall_gate_open$", "block/$1_fence_gate_wall_open")
                        // slabs, stairs, pressure plates, trapdoors and iron doors were renamed in 1.13/1.14
                        .replaceAll("^block/half_slab_stone$", "block/stone_slab")
                        .replaceAll("^block/upper_slab_stone$", "block/stone_slab_top")
                        .replaceAll("^block/(.+)_(inner|outer)_stairs$", "block/$1_stairs_$2")
                        .replaceAll("^block/stone_pressure_plate_up$", "block/stone_pressure_plate")
                        .replaceAll("^block/wooden_trapdoor_(bottom|top|open)$", "block/oak_trapdoor_$1")
                        .replaceAll("^block/iron_door_(bottom|top)_rh(.*)$", "block/iron_door_$1_right$2")
                        .replaceAll("^block/iron_door_(bottom|top)(_open)?$", "block/iron_door_$1_left$2");
                // and the models 1.13 renamed (block/half_slab is block/slab), the table the blockstate translation uses
                String renamed = org.kylepitcock.legacyconnector.v1_12_2.Assets1122.renamedVanillaModel(path);
                if (renamed != null) path = renamed;
                if (!path.equals(id.getPath())) resource = Minecraft.getInstance().getResourceManager().getResource(ResourceLocation.withDefaultNamespace(path).withPrefix("models/").withSuffix(".json"));
            }
            if (resource.isEmpty()) return null;
            try (Reader reader = resource.get().openAsReader()) {
                BlockModel model = BlockModel.fromStream(reader);
                cache.put(id, model);
                return model;
            }
        } catch (java.io.IOException | RuntimeException e) {
            return null;
        }
    }
}
