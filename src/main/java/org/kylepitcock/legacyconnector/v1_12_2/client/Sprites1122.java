package org.kylepitcock.legacyconnector.v1_12_2.client;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import org.kylepitcock.legacyconnector.core.Ids;

/**
 * Names of 1.12.2 atlas sprites and textures in the modern game. A mod's sprite keeps its name ("mod:blocks/ore": the loader adds the
 * legacy blocks/ and items/ folders to the block atlas); vanilla's moved ("minecraft:blocks/stone" is "minecraft:block/stone").
 * Sprites a mod registers in other folders are added to the block atlas by {@link #contribute}.
 */
public final class Sprites1122 {
    private static final ResourceLocation FORGE_WHITE = ResourceLocation.fromNamespaceAndPath("legacyconnector", "forge_white");
    /** Sprites registered through TextureMap.registerSprite outside the folders the atlas already scans. */
    private static final Set<ResourceLocation> EXTRA = ConcurrentHashMap.newKeySet();
    private static final Map<String, ResourceLocation> NAMES = new ConcurrentHashMap<>();

    private Sprites1122() {}

    /** The modern sprite id of a legacy sprite name ("mod:blocks/x", "minecraft:items/apple", "x" = minecraft:x). */
    public static ResourceLocation modernName(String legacy) {
        if (legacy == null) return ResourceLocation.withDefaultNamespace("missingno");
        return NAMES.computeIfAbsent(legacy, Sprites1122::computeName);
    }

    private static ResourceLocation computeName(String legacy) {
        int colon = legacy.indexOf(':');
        String ns = colon < 0 ? "minecraft" : Ids.namespace(legacy.substring(0, colon));
        String path = colon < 0 ? legacy : legacy.substring(colon + 1);
        if (path.endsWith(".png")) path = path.substring(0, path.length() - 4);
        if (path.startsWith("textures/")) path = path.substring("textures/".length());
        if (ns.equals("minecraft")) {
            // Forge's ModelLoader.White is a generated opaque-white atlas sprite. OBJ
            // materials also refer to the same white texture as builtin/white.
            if (path.equals("white") || path.equals("builtin/white")) return FORGE_WHITE;
            if (path.equals("missingno")) return ResourceLocation.withDefaultNamespace("missingno");
            // already a modern name (a legacy sprite made for a modern one)
            // In 1.12 paths are relative to textures/. Mods can stitch a font, GUI or any other named folder.
            if (path.contains("/") && !path.startsWith("blocks/") && !path.startsWith("items/")) {
                return ResourceLocation.withDefaultNamespace(Ids.normalizePath(path));
            }
            String modern = org.kylepitcock.legacyconnector.v1_7_10.Assets1710.texture(path, !path.startsWith("items/"));
            int c = modern.indexOf(':');
            return ResourceLocation.fromNamespaceAndPath(modern.substring(0, c), modern.substring(c + 1));
        }
        return ResourceLocation.fromNamespaceAndPath(ns, Ids.normalizePath(path));
    }

    /** The block atlas, or null before the client has one. */
    public static TextureAtlas blockAtlas() {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null || mc.getModelManager() == null) return null;
            return mc.getModelManager().getAtlas(TextureAtlas.LOCATION_BLOCKS);
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    /**
     * The block atlas sprites of the bake in progress: models are baked while the reload runs, before the atlas is uploaded (the first load has no
     * atlas to ask, a later one only the previous build's). A legacy model baked then reads its sprites' uvs from here.
     */
    private static volatile java.util.function.Function<ResourceLocation, TextureAtlasSprite> baking;

    public static void setBaking(java.util.function.Function<ResourceLocation, TextureAtlasSprite> getter) {
        baking = getter;
    }

    /** The modern sprite of a legacy name (the missing sprite when the atlas has none of that name), or null with no atlas yet. */
    public static TextureAtlasSprite sprite(String legacy) {
        var getter = baking;
        if (getter != null) {
            try {
                return getter.apply(modernName(legacy));
            } catch (RuntimeException e) {
                return null;
            }
        }
        TextureAtlas atlas = blockAtlas();
        if (atlas == null) return null;
        try {
            return atlas.getSprite(modernName(legacy));
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Remembers a sprite a mod registered, so the next atlas build includes it. */
    public static void register(String legacy) {
        ResourceLocation id = modernName(legacy);
        String p = id.getPath();
        if (p.startsWith("blocks/") || p.startsWith("items/") || p.startsWith("block/") || p.startsWith("item/") || p.equals("missingno")) return;
        EXTRA.add(id);
    }

    /** Atlas sources for the registered sprites in other folders ({@code single}: the sprite named like its texture file). */
    public static void contribute(Map<String, java.util.function.Supplier<byte[]>> out) {
        String path = "assets/minecraft/atlases/blocks.json";
        var existing = out.get(path);
        com.google.gson.JsonObject atlas = existing == null ? new com.google.gson.JsonObject()
                : com.google.gson.JsonParser.parseString(new String(existing.get(), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        com.google.gson.JsonArray sources = atlas.has("sources") ? atlas.getAsJsonArray("sources") : new com.google.gson.JsonArray();
        com.google.gson.JsonObject white = new com.google.gson.JsonObject();
        white.addProperty("type", "single");
        white.addProperty("resource", FORGE_WHITE.toString());
        sources.add(white);
        for (ResourceLocation id : EXTRA) {
            if (id.equals(FORGE_WHITE)) continue;
            com.google.gson.JsonObject single = new com.google.gson.JsonObject();
            single.addProperty("type", "single");
            single.addProperty("resource", id.toString());
            sources.add(single);
        }
        atlas.add("sources", sources);
        byte[] bytes = atlas.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        out.put(path, () -> bytes);
    }
}
