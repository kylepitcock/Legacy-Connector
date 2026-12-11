package org.kylepitcock.legacyconnector.v1_7_10;

import org.kylepitcock.legacyconnector.core.flags.Flags;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.function.Supplier;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.IIconRegister;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemBlock;
import legacyconnector.v1_7_10.net.minecraft.util.IIcon;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import org.kylepitcock.legacyconnector.core.Ids;
import org.kylepitcock.legacyconnector.core.pack.GeneratedPack;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.BlockBridge;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.ItemBridge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Turns 1.7.10 icon-based rendering into modern JSON models.
 *
 * <p>1.7.10 blocks described their look in code: {@code registerBlockIcons} registered texture names and
 * {@code getIcon(side, meta)} picked one per face and metadata. This contributor runs exactly that code with a
 * recording icon register and writes one blockstate (16 metadata variants) and one cube/cross model per
 * metadata. Textures stay where the mod shipped them ({@code textures/blocks/}); the loader adds that folder to
 * the block atlas. Custom renderers (ISBRH, render types other than cube/cross) fall back to a cube.</p>
 */
public final class Assets1710 implements GeneratedPack.Contributor {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Models");
    private static final Map<String, String> VANILLA_TEXTURE_RENAMES = Map.ofEntries(
            Map.entry("planks", "oak_planks"), Map.entry("planks_oak", "oak_planks"), Map.entry("planks_spruce", "spruce_planks"), Map.entry("planks_birch", "birch_planks"),
            Map.entry("planks_jungle", "jungle_planks"), Map.entry("log_oak", "oak_log"), Map.entry("log_oak_top", "oak_log_top"),
            Map.entry("stonebrick", "stone_bricks"), Map.entry("brick", "bricks"), Map.entry("wool_colored_white", "white_wool"),
            Map.entry("iron_block", "iron_block"), Map.entry("gold_block", "gold_block"), Map.entry("glass", "glass"),
            Map.entry("furnace_front_off", "furnace_front"), Map.entry("furnace_side", "furnace_side"), Map.entry("furnace_top", "furnace_top"),
            Map.entry("grass_top", "grass_block_top"), Map.entry("grass_side", "grass_block_side"), Map.entry("stone_slab_top", "smooth_stone"),
            Map.entry("quartz_block_side", "quartz_block_side"), Map.entry("red_sand", "red_sand"), Map.entry("hardened_clay", "terracotta"),
            Map.entry("leaves_oak", "oak_leaves"), Map.entry("sapling_oak", "oak_sapling"), Map.entry("snow", "snow"), Map.entry("ice", "ice"));

    private static volatile legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureMap blockAtlas;
    private static volatile legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureMap itemAtlas;

    /** The blocks atlas legacy code registers into (what {@code Minecraft.getTextureMapBlocks()} returned); null before the first stitch ({@link #firstStitch}, client). */
    public static legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureMap blockAtlas() {
        return blockAtlas;
    }

    public static legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureMap itemAtlas() {
        return itemAtlas;
    }

    @Override
    public void contribute(PackType type, Map<String, Supplier<byte[]>> out) {
        if (type != PackType.CLIENT_RESOURCES) return;
        org.kylepitcock.legacyconnector.v1_7_10.entity.LegacySpawnEggs.contributeModels(out);
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) org.kylepitcock.legacyconnector.v1_7_10.client.LegacyFontPages.contribute(out);
        var blocks = new legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureMap(0, "textures/blocks");
        var items = new legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureMap(1, "textures/items");
        blockAtlas = blocks;
        itemAtlas = items;
        registerAll(blocks, items, net.neoforged.fml.loading.FMLEnvironment.dist.isClient());
        for (Block b : BlockBridge.modBlocks()) {
            try {
                blockModels(b, out);
            } catch (RuntimeException | LinkageError e) {
                // One broken legacy block (e.g. from a mod that failed to load) must not cost every other model.
                LOG.warn("Model generation failed for {}: {}", b, e.toString(), e);
            }
        }
        for (Item i : ItemBridge.modItems()) {
            try {
                itemModels(i, out);
            } catch (RuntimeException | LinkageError e) {
                LOG.warn("Model generation failed for {}: {}", i, e.toString(), e);
            }
        }
        mcc$finish(blocks, items, out);
    }

    /**
     * The first atlas load of 1.7.10's {@code Minecraft.startGame}: the block and item maps were stitched after every mod's preInit
     * and before init ({@code FMLClientHandler.finishMinecraftLoading} then ran init and postInit and reloaded the resources, which
     * stitched them again). Mods rely on what that first stitch set up: Forestry's {@code TextureStitchEvent.Pre} handler loads its
     * {@code TextureManager}, which fills {@code ForestryAPI.textureManager} that Binnie's Extra Trees reads in its init, and
     * {@code Minecraft.getTextureMapBlocks()} is not null during init. Client only (a dedicated server never stitched); the pack
     * build stitches again into new maps, as the resource reload did.
     */
    public static void firstStitch() {
        if (!net.neoforged.fml.loading.FMLEnvironment.dist.isClient() || blockAtlas != null) return;
        var blocks = new legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureMap(0, "textures/blocks");
        var items = new legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureMap(1, "textures/items");
        blockAtlas = blocks;
        itemAtlas = items;
        long start = System.nanoTime();
        registerAll(blocks, items, false);
        LOG.debug("First legacy atlas stitch (after preInit) took {} ms", (System.nanoTime() - start) / 1_000_000);
    }

    /**
     * One stitch of 1.7.10's {@code TextureMap.loadTextureAtlas} for the block and item maps: {@code TextureStitchEvent.Pre} per map,
     * every block's and item's icons, then {@code TextureStitchEvent.Post}. {@code noteLeaves}: record the icons of leaf blocks for
     * {@code ModernLeaves} (pack build only).
     */
    private static void registerAll(legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureMap blocks,
            legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureMap items, boolean noteLeaves) {
        boolean client = noteLeaves;
        // Blocks a mod swapped in for a vanilla one register first, as vanilla's own ids came before every mod's in 1.7.10: other
        // blocks' registerBlockIcons read them (Blocks.stone.getIcon(0, 0).getIconName()) and must not see a null icon.
        java.util.List<Block> ordered = new java.util.ArrayList<>(BlockBridge.modBlocks());
        ordered.sort(java.util.Comparator.comparingInt(b -> b.mcc$vanilla != null ? 0 : 1));
        for (Block b : ordered) {
            // the icons leaf blocks register are candidates for the modern leaf pattern (ModernLeaves)
            boolean leaves = client && org.kylepitcock.legacyconnector.v1_7_10.client.ModernLeaves.isLeafBlock(b);
            int mark = leaves ? org.kylepitcock.legacyconnector.v1_7_10.client.ModernLeaves.mark(blocks) : 0;
            int registeredBefore = blocks.mcc$count();
            try {
                b.registerBlockIcons(blocks);
            } catch (RuntimeException | LinkageError e) {
                LOG.warn("registerBlockIcons failed for {}", b, e);
            }
            if (blocks.mcc$count() > registeredBefore) b.mcc$registeredIcons = java.util.List.copyOf(blocks.mcc$since(registeredBefore, 6));
            if (leaves) org.kylepitcock.legacyconnector.v1_7_10.client.ModernLeaves.noteIcons(blocks, mark);
        }
        // 1.7.10 fired TextureStitchEvent.Pre for a map after that map's registerIcons calls (mods such as BuildCraft register more
        // icons there, Botania's prismarine fills the array its registerBlockIcons made).
        postStitch(new legacyconnector.v1_7_10.net.minecraftforge.client.event.TextureStitchEvent.Pre(blocks));
        for (Item i : ItemBridge.modItems()) {
            try {
                // 1.7.10 registered an item's icons in the atlas its sprite number names: items drawing with block
                // textures (AE2 parts and facades, Gendustry covers) find theirs under textures/blocks.
                i.registerIcons(legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureMap.mcc$forSpriteNumber(i.getSpriteNumber(), blocks, items));
            } catch (RuntimeException | LinkageError e) {
                LOG.warn("registerIcons failed for {}", i, e);
            }
        }
        postStitch(new legacyconnector.v1_7_10.net.minecraftforge.client.event.TextureStitchEvent.Pre(items));
        // As 1.7.10: every icon is registered, the atlas is stitched, then TextureStitchEvent.Post lets mods set up icons
        // that derive from the stitched ones (Chisel's leaves and connected textures); models read the icons after that.
        // (There is no atlas yet, so UVs are not final; the event fires again once the real atlas exists, see postStitched.)
        postStitch(new legacyconnector.v1_7_10.net.minecraftforge.client.event.TextureStitchEvent.Post(blocks));
        postStitch(new legacyconnector.v1_7_10.net.minecraftforge.client.event.TextureStitchEvent.Post(items));
    }

    /** The rest of the pack build, after the models: sprites mods built themselves and the client's texture rewrites. */
    private static void mcc$finish(legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureMap blocks,
            legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureMap items, Map<String, Supplier<byte[]>> out) {
        bakeSprites(blocks, true, out);
        bakeSprites(items, false, out);
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            contributeModAtlasFolders(out);
            try {
                org.kylepitcock.legacyconnector.v1_7_10.client.ModernLeaves.contribute(out);
            } catch (RuntimeException | LinkageError e) {
                LOG.warn("Modernizing leaf textures failed: {}", e.toString());
            }
            try {
                org.kylepitcock.legacyconnector.v1_7_10.client.OreBackgrounds.contribute(blocks, out);
            } catch (RuntimeException | LinkageError e) {
                LOG.warn("Replacing ore backgrounds failed: {}", e.toString());
            }
            org.kylepitcock.legacyconnector.v1_7_10.client.LegacyWater.contribute(out);
            org.kylepitcock.legacyconnector.v1_7_10.client.LegacyGuiTextures.contribute(out);
        }
    }

    /**
     * Mods' own atlases over a folder that is neither textures/blocks nor textures/items (Fisk's Heroes' booster icons in textures/icons)
     * name their sprites after the folder ({@code TextureMap.id}); the folder joins the modern block atlas as a directory source. Atlas
     * configurations of all packs are merged, so this adds to the converted jars' own.
     */
    private static void contributeModAtlasFolders(Map<String, Supplier<byte[]>> out) {
        java.util.Set<String> folders = legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureMap.mcc$extraFolders();
        if (folders.isEmpty()) return;
        com.google.gson.JsonArray sources = new com.google.gson.JsonArray();
        for (String folder : folders) {
            com.google.gson.JsonObject dir = new com.google.gson.JsonObject();
            dir.addProperty("type", "directory");
            dir.addProperty("source", folder);
            dir.addProperty("prefix", folder + "/");
            sources.add(dir);
        }
        com.google.gson.JsonObject atlas = new com.google.gson.JsonObject();
        atlas.add("sources", sources);
        byte[] bytes = atlas.toString().getBytes(StandardCharsets.UTF_8);
        out.putIfAbsent("assets/minecraft/atlases/blocks.json", () -> bytes);
        LOG.info("Mod atlas folders added to the block atlas: {}", folders);
    }

    /**
     * The real TextureStitchEvent.Post, fired when the modern block atlas has been stitched: only now do icons have their
     * atlas UVs, and mods that derive sub-icons from them (Chisel's connected textures) read them in this event. (The
     * Post fired while the pack is generated, above, runs before any atlas exists.)
     */
    public static void postStitched() {
        if (blockAtlas != null) postStitch(new legacyconnector.v1_7_10.net.minecraftforge.client.event.TextureStitchEvent.Post(blockAtlas));
        if (itemAtlas != null) postStitch(new legacyconnector.v1_7_10.net.minecraftforge.client.event.TextureStitchEvent.Post(itemAtlas));
    }

    private static void postStitch(legacyconnector.v1_7_10.net.minecraftforge.client.event.TextureStitchEvent event) {
        try {
            legacyconnector.v1_7_10.net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(event);
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("A TextureStitchEvent handler failed: {}", e.toString());
        }
    }

    /** (called after all registerIcons) writes the textures of sprites mods built themselves, e.g. unstitched sheets. */
    private static void bakeSprites(legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureMap map, boolean block,
            Map<String, Supplier<byte[]>> out) {
        org.kylepitcock.legacyconnector.v1_7_10.client.LegacySprites.bake(map, block, out);
    }

    /** {@code "modid:name"} -> {@code modid:blocks/name}; bare vanilla names map to the modern vanilla textures. */
    private static final Map<String, String> VANILLA_RENAMES = loadRenames();

    /** 1.7.10 vanilla texture names that 1.13+ renamed ({@code blocks/planks_oak} -> {@code block/oak_planks}). */
    private static Map<String, String> loadRenames() {
        Map<String, String> out = new java.util.HashMap<>();
        try (var in = Assets1710.class.getResourceAsStream("/legacyconnector/legacy/1.7.10/texture-renames.txt")) {
            if (in != null) {
                for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
                    String[] p = line.trim().split(" ");
                    if (p.length == 2) out.put(p[0], p[1]);
                }
            }
        } catch (java.io.IOException e) {
            // no table: legacy names are used as they are
        }
        return out;
    }

    private static volatile Map<String, String> legacyVanillaNames;

    /**
     * The 1.7.10 name of a modern vanilla texture ({@code minecraft:block/oak_sapling} -> {@code sapling_oak}), one that
     * {@link #texture} maps back to it: bare in its own atlas ({@code block}: the blocks one), else with its legacy folder
     * ({@code blocks/sapling_oak} for an item drawn with a block texture); null for other namespaces and folders.
     */
    public static String legacyVanillaTexture(ResourceLocation modern, boolean block) {
        String path = modern.getPath();
        boolean isBlock = path.startsWith("block/");
        if (!modern.getNamespace().equals("minecraft") || !isBlock && !path.startsWith("item/")) return null;
        Map<String, String> names = legacyVanillaNames;
        if (names == null) {
            names = new java.util.HashMap<>();
            for (var e : VANILLA_RENAMES.entrySet()) names.putIfAbsent(e.getValue(), e.getKey());
            legacyVanillaNames = names;
        }
        String folder = isBlock ? "blocks/" : "items/";
        String legacy = names.get(path);
        if (legacy == null || !legacy.startsWith(folder)) legacy = folder + path.substring(path.indexOf('/') + 1);
        return isBlock == block ? legacy.substring(folder.length()) : legacy;
    }

    /** {@code "modid:name"} -> {@code modid:blocks/name}; bare vanilla names map to the modern vanilla textures. */
    public static String texture(String legacy, boolean block) {
        if (legacy == null) return "minecraft:missingno";
        int colon = legacy.indexOf(':');
        String domain = colon < 0 ? "minecraft" : Ids.namespace(legacy.substring(0, colon));
        String name = colon < 0 ? legacy : legacy.substring(colon + 1);
        if (domain.equals("minecraft")) {
            // Vanilla names may carry their folder ("blocks/stone") or not.
            String bare = name.startsWith("blocks/") || name.startsWith("items/") ? name.substring(name.indexOf('/') + 1) : name;
            String folder = name.startsWith("items/") ? "items/" : name.startsWith("blocks/") ? "blocks/" : block ? "blocks/" : "items/";
            if (folder.equals("blocks/") && net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                String water = org.kylepitcock.legacyconnector.v1_7_10.client.LegacyWater.sprite(bare);
                if (water != null) return water;
            }
            String renamed = VANILLA_RENAMES.get(folder + bare);
            if (renamed == null && !folder.equals(block ? "blocks/" : "items/")) renamed = null;
            if (renamed != null) return "minecraft:" + renamed;
            // ModLoader-era mods (and MCreator's) put their own textures in assets/minecraft/textures/{blocks,items}: no vanilla texture of that name, so the file
            // the mod ships is stitched under its legacy folder
            String shipped = modShippedMinecraftTexture(folder, bare);
            if (shipped != null) return shipped;
            String n = folder.equals("blocks/") ? VANILLA_TEXTURE_RENAMES.getOrDefault(bare, bare) : bare;
            return "minecraft:" + (folder.equals("items/") ? "item/" : "block/") + Ids.normalizePath(n);
        }
        return domain + ":" + (block ? "blocks/" : "items/") + Ids.normalizePath(name);
    }

    private static volatile java.util.Set<String> shippedMinecraftTextures;

    /** {@code minecraft:blocks/name} when a legacy mod ships assets/minecraft/textures/blocks/name.png and the game has no texture of that name, else null. */
    private static String modShippedMinecraftTexture(String folder, String bare) {
        java.util.Set<String> set = shippedMinecraftTextures;
        if (set == null) {
            set = new java.util.HashSet<>();
            for (org.kylepitcock.legacyconnector.core.LegacyModRecord m : org.kylepitcock.legacyconnector.core.LegacyMods.ordered()) {
                try (var zip = new java.util.zip.ZipFile(m.originalFile().toFile())) {
                    for (var en = zip.entries(); en.hasMoreElements();) {
                        String n = Ids.normalizePath(en.nextElement().getName());
                        if (n.startsWith("assets/minecraft/textures/blocks/") || n.startsWith("assets/minecraft/textures/items/")) {
                            if (n.endsWith(".png")) set.add(n.substring("assets/minecraft/textures/".length(), n.length() - 4));
                        }
                    }
                } catch (java.io.IOException | RuntimeException e) {
                    // not a zip (a directory mod): its textures are not found this way
                }
            }
            shippedMinecraftTextures = set;
        }
        String name = Ids.normalizePath(bare);
        if (!set.contains(folder + name)) return null;
        // a texture the game has itself wins (mods that ship vanilla-named files are resource packs, not content)
        String modern = (folder.equals("items/") ? "item/" : "block/") + name;
        if (Assets1710.class.getResource("/assets/minecraft/textures/" + modern + ".png") != null) return null;
        return "minecraft:" + folder + name;
    }

    /** perf.shareBlockModels: metadata values with identical models share the first one's file. */
    private static final boolean SHARE_MODELS = org.kylepitcock.legacyconnector.core.LegacyConfig.perfShareBlockModels();

    /** A metadata model that was not written ({@code ns:block/x_m3}) -> the identical model written for it ({@code ns:block/x_m0}). */
    private static final Map<String, String> SHARED_MODELS = new java.util.concurrent.ConcurrentHashMap<>();

    /** The generated model file of a block's metadata model ({@code ns:block/x_mN}), which may be an earlier value's identical one. */
    public static String blockModel(String model) {
        return SHARED_MODELS.getOrDefault(model, model);
    }

    private static void blockModels(Block b, Map<String, Supplier<byte[]>> out) {
        if (b.mcc$modern == null) return;
        writeBlockModels(b, BuiltInRegistries.BLOCK.getKey(b.mcc$modern), false, out);
        if (b.mcc$modern instanceof org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter a && a.deepVariant() != null) {
            ResourceLocation deep = BuiltInRegistries.BLOCK.getKey(a.deepVariant());
            writeBlockModels(b, deep, true, out);
            for (var t : org.kylepitcock.legacyconnector.v1_7_10.bridge.TwinOreItems1710.all()) {
                if (!org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter.sameFamily(t.item().getBlock(), a.deepVariant())) continue;
                ResourceLocation item = BuiltInRegistries.ITEM.getKey(t.item());
                JsonObject model = new JsonObject();
                if (isbrhIn3d(b)) {
                    // drawn by the ore's own block renderer, like the ore's item, with deepslate icons (DeepSprites)
                    model.addProperty("parent", "minecraft:builtin/entity");
                    model.add("display", BLOCK_DISPLAY.deepCopy());
                    JsonObject tex = new JsonObject();
                    tex.addProperty("particle", org.kylepitcock.legacyconnector.v1_7_10.client.OreBackgrounds.deepslateSprite(iconName(b, 1, t.blockMeta())));
                    model.add("textures", tex);
                } else {
                    model.addProperty("parent", blockModel(deep.getNamespace() + ":block/" + deep.getPath() + "_m" + t.blockMeta()));
                }
                put(out, "assets/" + item.getNamespace() + "/models/item/" + item.getPath() + ".json", model);
            }
        }
    }

    private static void writeBlockModels(Block b, ResourceLocation id, boolean deepslate, Map<String, Supplier<byte[]>> out) {
        boolean oreBlock = b.mcc$modern instanceof org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter a && a.deepVariant() != null;
        JsonObject variants = new JsonObject();
        Map<String, String> written = SHARE_MODELS ? new java.util.HashMap<>() : null;
        for (int meta = 0; meta < 16; meta++) {
            String[] faces = new String[6];
            for (int side = 0; side < 6; side++) {
                faces[side] = iconName(b, side, meta);
                if (deepslate) faces[side] = org.kylepitcock.legacyconnector.v1_7_10.client.OreBackgrounds.deepslateTexture(faces[side], out);
                else if (oreBlock && net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                    org.kylepitcock.legacyconnector.v1_7_10.client.OreBackgrounds.noteOreSprite(faces[side]);
                }
            }
            boolean stairs = b.getRenderType() == 10;
            boolean torch = b.getRenderType() == 2;
            // a mod slab's box depends on the metadata (upper half: bit 8), which the block's bounds alone do not show
            if (b instanceof legacyconnector.v1_7_10.net.minecraft.block.BlockSlab slab) slab.mcc$modelBounds(meta);
            JsonObject model = stairs ? stairsModel(faces) : torch ? torchModel(faces[0], (meta & 7) >= 1 && (meta & 7) <= 4)
                    : b.getRenderType() == 20 ? vineModel(b, faces[0], meta) : model(b, faces);
            String path = "block/" + id.getPath() + "_m" + meta;
            String same = written == null ? null : written.putIfAbsent(model.toString(), path);
            if (same != null) {
                // the model of an earlier metadata value, unchanged (most blocks draw all 16 values alike; stairs rotate one
                // model in the variant): the variant names that model, which is baked once instead of once per value
                SHARED_MODELS.put(id.getNamespace() + ":" + path, id.getNamespace() + ":" + same);
                path = same;
            } else {
                SHARED_MODELS.remove(id.getNamespace() + ":" + path);
                put(out, "assets/" + id.getNamespace() + "/models/" + path + ".json", model);
            }
            JsonObject v = new JsonObject();
            v.addProperty("model", id.getNamespace() + ":" + path);
            if (stairs) {
                // Legacy facing bits: 0 east, 1 west, 2 south, 3 north; bit 2 upside-down. The model faces east.
                int y = new int[] {0, 180, 90, 270}[meta & 3];
                if (y != 0) v.addProperty("y", y);
                if ((meta & 4) != 0) v.addProperty("x", 180);
                v.addProperty("uvlock", true);
            }
            if (torch && (meta & 7) >= 1 && (meta & 7) <= 4) {
                // the wall torch model faces east; the metadata names the wall (west, east, north, south neighbour)
                int y = new int[] {0, 180, 90, 270}[(meta & 7) - 1];
                if (y != 0) v.addProperty("y", y);
            }
            variants.add("meta=" + meta, v);
        }
        if (b instanceof legacyconnector.v1_7_10.net.minecraft.block.BlockSlab slab) slab.mcc$modelBounds(0);
        JsonObject state = new JsonObject();
        state.add("variants", variants);
        put(out, "assets/" + id.getNamespace() + "/blockstates/" + id.getPath() + ".json", state);
        if (b.mcc$modern instanceof org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter base && (!deepslate || base.deepVariant() != null)) {
            // flattened subtype blocks (BlockFlattening1710) show the base block's models of the metadata values they hold
            for (var member : (deepslate ? base.deepVariant() : base).members()) {
                ResourceLocation mid = BuiltInRegistries.BLOCK.getKey(member);
                int[] metas = member.ownMetas();
                JsonObject memberVariants = new JsonObject();
                for (int meta : metas) memberVariants.add(metas.length == 1 ? "" : "meta=" + meta, variants.get("meta=" + meta).deepCopy());
                JsonObject memberState = new JsonObject();
                memberState.add("variants", memberVariants);
                put(out, "assets/" + mid.getNamespace() + "/blockstates/" + mid.getPath() + ".json", memberState);
            }
        }
    }

    /**
     * Render type 20, vines (RenderBlocks.renderBlockVine): a plane 0.05 in front of each side the metadata names (1 south, 2 west,
     * 4 north, 8 east), and under the block above for metadata 0; drawn from both sides, tinted like foliage when the block colours
     * itself. Witchery's Spanish moss is one.
     */
    private static JsonObject vineModel(Block b, String texture, int meta) {
        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.addProperty("ambientocclusion", false);
        model.addProperty("render_type", "minecraft:cutout");
        JsonObject tex = new JsonObject();
        tex.addProperty("vine", texture);
        tex.addProperty("particle", texture);
        model.add("textures", tex);
        boolean tint = tinted(b);
        JsonArray els = new JsonArray();
        double f = 0.8; // 0.05 of a block, in model units
        if ((meta & 1) != 0) els.add(plane(new double[] {0, 0, 16 - f}, new double[] {16, 16, 16 - f}, "north", "south", tint));
        if ((meta & 2) != 0) els.add(plane(new double[] {f, 0, 0}, new double[] {f, 16, 16}, "west", "east", tint));
        if ((meta & 4) != 0) els.add(plane(new double[] {0, 0, f}, new double[] {16, 16, f}, "north", "south", tint));
        if ((meta & 8) != 0) els.add(plane(new double[] {16 - f, 0, 0}, new double[] {16 - f, 16, 16}, "west", "east", tint));
        if (meta == 0) els.add(plane(new double[] {0, 16 - f, 0}, new double[] {16, 16 - f, 16}, "down", "up", tint));
        model.add("elements", els);
        return model;
    }

    /** A zero-thickness element showing the vine texture on its two opposite faces. */
    private static JsonObject plane(double[] from, double[] to, String face1, String face2, boolean tint) {
        JsonObject el = new JsonObject();
        JsonArray a = new JsonArray();
        for (double d : from) a.add(d);
        JsonArray c = new JsonArray();
        for (double d : to) c.add(d);
        el.add("from", a);
        el.add("to", c);
        el.addProperty("shade", false);
        JsonObject faces = new JsonObject();
        for (String n : new String[] {face1, face2}) {
            JsonObject face = new JsonObject();
            face.addProperty("texture", "#vine");
            JsonArray uv = new JsonArray();
            uv.add(0);
            uv.add(0);
            uv.add(16);
            uv.add(16);
            face.add("uv", uv);
            if (tint) face.addProperty("tintindex", 0);
            faces.add(n, face);
        }
        el.add("faces", faces);
        return el;
    }

    /**
     * Render type 2, torches (RenderBlocks.renderBlockTorch): vanilla's torch or wall torch model with the block's own sprite. A plain
     * box of the torch's bounds drew the torch sprite on every face (several torches inside one block).
     */
    private static JsonObject torchModel(String texture, boolean wall) {
        JsonObject model = new JsonObject();
        model.addProperty("parent", wall ? "minecraft:block/template_torch_wall" : "minecraft:block/template_torch");
        model.addProperty("render_type", "minecraft:cutout");
        JsonObject tex = new JsonObject();
        tex.addProperty("torch", texture);
        tex.addProperty("particle", texture);
        model.add("textures", tex);
        return model;
    }

    private static JsonObject stairsModel(String[] faces) {
        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:block/stairs");
        JsonObject tex = new JsonObject();
        tex.addProperty("bottom", faces[0]);
        tex.addProperty("top", faces[1]);
        tex.addProperty("side", faces[2]);
        tex.addProperty("particle", faces[2]);
        model.add("textures", tex);
        return model;
    }

    private static boolean isbrhIn3d(Block b) {
        try {
            int rt = b.getRenderType();
            var h = legacyconnector.v1_7_10.cpw.mods.fml.client.registry.RenderingRegistry.mcc$blockHandler(rt);
            return h != null && h.shouldRender3DInInventory(rt);
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    /** Whether 1.7.10 drew the block's item as a 3D block (RenderItem: RenderBlocks.renderItemIn3d, FML for ISBRH ids). */
    private static boolean inventory3d(Block b) {
        try {
            int rt = b.getRenderType();
            if (legacyconnector.v1_7_10.net.minecraft.client.renderer.RenderBlocks.renderItemIn3d(rt)) return true;
            var h = legacyconnector.v1_7_10.cpw.mods.fml.client.registry.RenderingRegistry.mcc$blockHandler(rt);
            return h != null && h.shouldRender3DInInventory(rt);
        } catch (RuntimeException | LinkageError e) {
            return true;
        }
    }

    /** An icon's sprite name; mods' own icon classes can be half-initialised (wrapping a sprite that never registered). */
    private static String nameOf(IIcon icon) {
        try {
            String name = icon == null ? null : icon.mcc$modernName();
            // A sub-icon of a texture sheet (connected textures: "chisel:blocks/x-ctmv|0.0") is named after its sheet; the
            // suffix is no valid resource location, so models point at the whole sheet.
            if (name != null && name.indexOf('|') > 0) name = name.substring(0, name.indexOf('|'));
            // A mod's own IIcon wrapping a vanilla one (Twilight Forest's giant blocks) reports the bare 1.7.10 name ("obsidian"),
            // which is no modern sprite id; name folders mark ids the shim already produced.
            if (name != null && name.indexOf('/') < 0 && !name.endsWith("missingno")) name = texture(name, true);
            if (name != null) return name;
        } catch (RuntimeException | LinkageError e) {
            // falls through
        }
        return "minecraft:missingno";
    }

    /**
     * A block with no icon at all that something else draws (a tile entity renderer, a block rendering handler: Witchery's chests, Minechem's
     * storage, EnderIO's walls) shows a plain texture of its material in inventories and as break particles, not the purple-black cube; a block
     * the game draws from icons stays the missing texture, so a real defect is still visible.
     */
    private static String neutralTexture(Block b) {
        try {
            boolean drawnElsewhere = b.getRenderType() != 0 || b.hasTileEntity(0);
            if (!drawnElsewhere) return "minecraft:missingno";
            var m = b.getMaterial();
            if (m == legacyconnector.v1_7_10.net.minecraft.block.material.Material.wood) return "minecraft:block/oak_planks";
            if (m == legacyconnector.v1_7_10.net.minecraft.block.material.Material.iron || m == legacyconnector.v1_7_10.net.minecraft.block.material.Material.anvil) {
                return "minecraft:block/iron_block";
            }
            if (m == legacyconnector.v1_7_10.net.minecraft.block.material.Material.glass) return "minecraft:block/glass";
            if (m == legacyconnector.v1_7_10.net.minecraft.block.material.Material.cloth) return "minecraft:block/white_wool";
            return "minecraft:block/stone";
        } catch (RuntimeException | LinkageError e) {
            return "minecraft:missingno";
        }
    }

    private static final java.util.Set<String> ICON_FAILURES = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /**
     * The icon a block that never registered one got from vanilla's default ({@code MISSING_ICON_BLOCK_<id>_<name>}, a sprite no file backs):
     * it counts as no icon, so the other fallbacks (the block's own registrations, a neutral texture) are tried before it is drawn.
     */
    private static boolean placeholder(String modernName) {
        return modernName.equals("minecraft:missingno") || modernName.contains("missing_icon_block_") || modernName.contains("missing_icon_item_");
    }

    private static String iconName(Block b, int side, int meta) {
        try {
            IIcon icon = b.getIcon(side, meta);
            if (Flags.DEBUG_ICONS.get() != null && b.getClass().getName().contains(Flags.DEBUG_ICONS.get()) && meta < 3) {
                LOG.info("icon debug {} side {} meta {} -> {} ({})", b.getClass().getName(), side, meta, icon == null ? null : icon.getIconName(), icon == null ? null : icon.getClass().getName());
            }
            if (icon != null) {
                String name = nameOf(icon);
                if (!name.contains("missing_icon_block_") && !name.contains("missing_icon_item_")) return name;
            }
            if (meta == 0 && ICON_FAILURES.add(b.getClass().getName())) {
                LOG.warn("getIcon({}, 0) of {} returned null; its model uses the missing texture", side, b.getClass().getName());
            }
        } catch (RuntimeException e) {
            // invalid metadata for this block (array index etc.): fall back to metadata 0
            if (meta == 0 && ICON_FAILURES.add(b.getClass().getName())) {
                LOG.warn("getIcon({}, 0) of {} failed; its model uses the missing texture: {}", side, b.getClass().getName(), e.toString());
            }
        }
        if (meta != 0) return iconName(b, side, 0);
        // no icon for metadata 0 (a block that only draws some variants): any other metadata's icon beats the missing-texture cube
        for (int m = 1; m < 16; m++) {
            try {
                IIcon icon = b.getIcon(side, m);
                String name = icon == null ? null : nameOf(icon);
                if (name != null && !placeholder(name)) return name;
            } catch (RuntimeException e) {
                // next metadata
            }
        }
        // getIcon overridden to read a table registerBlockIcons left empty for this block (ChromatiCraft's TESR-drawn machines,
        // BlockModelledChromaTile): the icon it did register in blockIcon (their particle texture) beats the missing texture.
        IIcon own = b.mcc$blockIcon();
        if (own != null && !placeholder(nameOf(own))) return nameOf(own);
        // the icons it registered, wherever it keeps them (Binnie's machines hand theirs to their own tables, drawn by a TESR)
        for (IIcon registered : b.mcc$registeredIcons) {
            String name = nameOf(registered);
            if (!placeholder(name)) return name;
        }
        if (ICON_FAILURES.add(b.getClass().getName() + "#none")) {
            LOG.warn("{} has no icon for side {} in any metadata; its model uses a neutral texture if something else draws it", b.getClass().getName(), side);
        }
        return neutralTexture(b);
    }

    /**
     * Plants drawn by a mod's own block renderer (a custom render id): legacy plants are BlockBush subclasses and
     * their renderers draw crossed planes, which the vanilla cross model reproduces.
     */
    private static boolean plantLike(Block b, int renderType) {
        return renderType > 41 && b instanceof legacyconnector.v1_7_10.net.minecraft.block.BlockBush;
    }

    /** Whether a legacy block colours itself (its model then marks its faces as tinted). */
    public static boolean tinted(Block b) {
        if (b instanceof legacyconnector.v1_7_10.net.minecraft.block.BlockLeaves || b instanceof legacyconnector.v1_7_10.net.minecraft.block.BlockGrass
                || b instanceof legacyconnector.v1_7_10.net.minecraft.block.BlockTallGrass || b instanceof legacyconnector.v1_7_10.net.minecraft.block.BlockVine) {
            return true;
        }
        try {
            return org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter.overrides(b, "colorMultiplier",
                    legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess.class, int.class, int.class, int.class)
                    || org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter.overrides(b, "getRenderColor", int.class)
                    || org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter.overrides(b, "getBlockColor");
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    /**
     * Whether a standard block refuses every side even next to air: 1.7.10 then drew nothing for it, while its icon (often the
     * TESR's model texture) as a cube hid the real model.
     */
    private static boolean noSides(Block b) {
        if (b.getRenderType() != 0) return false;
        try {
            var air = org.kylepitcock.legacyconnector.v1_7_10.bridge.BlockAccessView.of(net.minecraft.world.level.EmptyBlockGetter.INSTANCE);
            for (int side = 0; side < 6; side++) {
                int x = side == 4 ? -1 : side == 5 ? 1 : 0, y = 64 + (side == 0 ? -1 : side == 1 ? 1 : 0), z = side == 2 ? -1 : side == 3 ? 1 : 0;
                if (b.shouldSideBeRendered(air, x, y, z, side)) return false;
            }
            return true;
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    private static JsonObject model(Block b, String[] faces) {
        JsonObject model = new JsonObject();
        JsonObject tex = new JsonObject();
        if (b.getRenderType() == 22 || b.getRenderType() == -1 || org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter.drawnByNobody(b.getRenderType())
                || noSides(b)) {
            // 22: chest; -1: not drawn as a block at all (a TileEntitySpecialRenderer draws it, e.g. BiblioCraft); a standard
            // block that draws none of its sides is the same (Witchery's oven, distillery, candelabra: TESR models).
            // Chest-style: no geometry, the tile entity renderer draws it; keep the particle texture for breaking.
            tex.addProperty("particle", faces[0]);
            model.add("textures", tex);
            return model;
        }
        int rt = b.getRenderType();
        if (rt == 6) {
            // Crops: four planes in a '#'.
            model.addProperty("parent", "minecraft:block/crop");
            tex.addProperty("crop", faces[0]);
            model.addProperty("render_type", "minecraft:cutout");
        } else if (rt == 32) {
            // Wall: the world shape is drawn by VanillaBlockRenderers (it depends on the neighbours); this model is the item's and the particles'
            model.addProperty("parent", "minecraft:block/wall_inventory");
            tex.addProperty("wall", faces[2]);
        } else if (rt == 27) {
            // Dragon egg shape (RenderBlocks.renderBlockDragonEgg): Witchery's infinity egg is a recoloured one.
            model.addProperty("parent", "minecraft:block/dragon_egg");
            tex.addProperty("all", faces[1]);
        } else if (rt == 1 || rt == 40 || plantLike(b, rt)) {
            model.addProperty("parent", tinted(b) ? "minecraft:block/tinted_cross" : "minecraft:block/cross");
            tex.addProperty("cross", faces[0]);
            model.addProperty("render_type", "minecraft:cutout");
        } else {
            org.kylepitcock.legacyconnector.v1_7_10.client.VanillaBlockRenderers.noteIfUnhandled(b, rt,
                    legacyconnector.v1_7_10.cpw.mods.fml.client.registry.RenderingRegistry.mcc$blockHandler(rt) != null);
            String[] names = {"down", "up", "north", "south", "west", "east"};
            for (int i = 0; i < 6; i++) tex.addProperty(names[i], faces[i]);
            double x1 = b.getBlockBoundsMinX(), y1 = b.getBlockBoundsMinY(), z1 = b.getBlockBoundsMinZ();
            double x2 = b.getBlockBoundsMaxX(), y2 = b.getBlockBoundsMaxY(), z2 = b.getBlockBoundsMaxZ();
            boolean full = x1 <= 0 && y1 <= 0 && z1 <= 0 && x2 >= 1 && y2 >= 1 && z2 >= 1;
            if (full && !tinted(b)) {
                model.addProperty("parent", "minecraft:block/cube");
            } else {
                model.addProperty("parent", "minecraft:block/block");
                JsonObject el = new JsonObject();
                el.add("from", vec(x1, y1, z1));
                el.add("to", vec(x2, y2, z2));
                JsonObject f = new JsonObject();
                boolean tint = tinted(b);
                for (String n : names) {
                    JsonObject face = new JsonObject();
                    face.addProperty("texture", "#" + n);
                    // a face on the block's boundary is hidden by an opaque neighbour, as in 1.7.10
                    String cull = boundary(n, x1, y1, z1, x2, y2, z2);
                    if (cull != null) face.addProperty("cullface", cull);
                    if (tint) face.addProperty("tintindex", 0);
                    f.add(n, face);
                }
                el.add("faces", f);
                JsonArray els = new JsonArray();
                els.add(el);
                model.add("elements", els);
            }
            if (!b.isOpaqueCube()) model.addProperty("render_type", b.getRenderBlockPass() == 1 ? "minecraft:translucent" : "minecraft:cutout");
        }
        // 1.7.10's digging and breaking particles took getIcon(0, meta): the other sides may be other variants (painted cable rows)
        tex.addProperty("particle", faces[0]);
        model.add("textures", tex);
        return model;
    }

    private static String boundary(String face, double x1, double y1, double z1, double x2, double y2, double z2) {
        return switch (face) {
            case "down" -> y1 <= 0 ? face : null;
            case "up" -> y2 >= 1 ? face : null;
            case "north" -> z1 <= 0 ? face : null;
            case "south" -> z2 >= 1 ? face : null;
            case "west" -> x1 <= 0 ? face : null;
            default -> x2 >= 1 ? face : null;
        };
    }

    private static JsonArray plain(double x, double y, double z) {
        JsonArray a = new JsonArray();
        a.add(x);
        a.add(y);
        a.add(z);
        return a;
    }

    /** Whether the four side faces of a block do not all show the same icon (a front, or a different back). */
    private static boolean sidesDiffer(Block b, int meta) {
        String north = iconName(b, 2, meta);
        return !north.equals(iconName(b, 3, meta)) || !north.equals(iconName(b, 4, meta)) || !north.equals(iconName(b, 5, meta));
    }

    private static JsonArray vec(double x, double y, double z) {
        JsonArray a = new JsonArray();
        a.add(Math.round(Math.max(0, Math.min(1, x)) * 1600) / 100.0);
        a.add(Math.round(Math.max(0, Math.min(1, y)) * 1600) / 100.0);
        a.add(Math.round(Math.max(0, Math.min(1, z)) * 1600) / 100.0);
        return a;
    }

    /** Whether a mod class overrides {@code getIcon(ItemStack, int)}: the icon then depends on the stack, not just its damage. */
    private static boolean stackIcons(Item item) {
        if (damageIcons(item)) return true;
        for (Class<?> c = item.getClass(); c != null && c != Item.class; c = c.getSuperclass()) {
            if (c.getName().startsWith("legacyconnector.")) continue; // shim classes forward to the damage-based icons
            try {
                c.getDeclaredMethod("getIcon", legacyconnector.v1_7_10.net.minecraft.item.ItemStack.class, int.class);
                return true;
            } catch (NoSuchMethodException ignored) {
            } catch (LinkageError e) {
                return false;
            }
        }
        return false;
    }

    /**
     * A single registered variant whose icon still changes with the damage value (Thaumcraft's research notes turn into a
     * discovery at damage 64): one static model cannot show it.
     */
    private static boolean damageIcons(Item item) {
        if (item.mcc$variants.size() != 1) return false;
        try {
            IIcon base = item.getIconFromDamage(0);
            for (int damage : new int[] {1, 2, 8, 16, 32, 64, 100}) {
                IIcon other = item.getIconFromDamage(damage);
                if (other != null && other != base) return true;
            }
        } catch (RuntimeException | LinkageError ignored) {
        }
        return false;
    }

    /** Cube (0), stairs (10), pillar (31) and quartz (39): render types whose item is the block's own static model. */
    private static boolean staticBlockShape(int renderType) {
        return renderType == 0 || renderType == 10 || renderType == 31 || renderType == 39;
    }

    /** Whether the item's Forge IItemRenderer draws a 3D block in slots (INVENTORY_BLOCK); false without a renderer. */
    private static boolean inventoryBlockRenderer(Item item, int meta) {
        var renderer = legacyconnector.v1_7_10.net.minecraftforge.client.MinecraftForgeClient.mcc$renderer(item);
        if (renderer == null) return false;
        try {
            var stack = new legacyconnector.v1_7_10.net.minecraft.item.ItemStack(item, 1, meta);
            var inventory = legacyconnector.v1_7_10.net.minecraftforge.client.IItemRenderer.ItemRenderType.INVENTORY;
            // a helper counts only for a type the renderer handles: a block's flat slot icon is lit from the front whatever the helpers
            // say (Advanced Lightsabers' holocrons answer true to every helper but leave the inventory to the icon: they were dim)
            return renderer.handleRenderType(stack, inventory) && renderer.shouldUseRenderHelper(inventory, stack,
                    legacyconnector.v1_7_10.net.minecraftforge.client.IItemRenderer.ItemRendererHelper.INVENTORY_BLOCK);
        } catch (RuntimeException | LinkageError e) {
            return true;
        }
    }

    private static void itemModels(Item item, Map<String, Supplier<byte[]>> out) {
        for (var e : item.mcc$variants.entrySet()) {
            int meta = e.getKey();
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(e.getValue());
            JsonObject model = new JsonObject();
            IIcon icon = null;
            try {
                icon = item.getIconFromDamage(meta);
            } catch (RuntimeException ignored) {
            }
            // a block item whose icon is vanilla's MISSING_ICON placeholder has no icon: the block's own fallbacks (iconName) apply
            if (icon != null && item instanceof ItemBlock && placeholder(nameOf(icon))) icon = null;
            // (a cube block whose item class overrides getIcon(stack, pass) is still drawn as the block: Thaumcraft's double slabs were
            // flat sprites several times the size of a block in the hand)
            // the same for pillars, quartz and stairs: a mod pillar's side icon changes with the axis bits of the damage, which made its item
            // look like one with damage-dependent icons and drew it flat (Advanced Lightsabers' activated forcestone)
            boolean cubeItem = item instanceof ItemBlock cb && staticBlockShape(cb.mcc$block().getRenderType()) && inventory3d(cb.mcc$block());
            if (legacyconnector.v1_7_10.net.minecraftforge.client.MinecraftForgeClient.mcc$hasRenderer(item) || (stackIcons(item) && !cubeItem)) {
                // Forge IItemRenderer, or icons that depend on the stack's NBT (TConstruct tools, Forestry saplings, BuildCraft
                // gates: their damage-based icons are empty): LegacyItemRenderer draws it (item/generated transforms).
                model.addProperty("parent", "minecraft:builtin/entity");
                // a block drawn by its rendering handler is a cube in hands and as a drop (Thaumcraft's double slabs were 3 times too large)
                model.add("display", (item instanceof ItemBlock ib0 && isbrhIn3d(ib0.mcc$block()) ? BLOCK_DISPLAY : GENERATED_DISPLAY).deepCopy());
                // flat sprites are lit from the front in slots, as item/generated is (side lighting left them dim)
                // (an item renderer that draws a 3D block in slots keeps the side lighting; the icon it falls back to is flat)
                if (!inventoryBlockRenderer(item, meta)) model.addProperty("gui_light", "front");
                JsonObject tex = new JsonObject();
                tex.addProperty("particle", nameOf(icon));
                model.add("textures", tex);
            } else if (item instanceof ItemBlock ib && isbrhIn3d(ib.mcc$block())) {
                // Drawn by the block's ISimpleBlockRenderingHandler (LegacyItemRenderer): a cube, so in hands and as a drop it is as
                // big as a block, not as a flat sprite (item/generated's scales made it half as large again)
                model.addProperty("parent", "minecraft:builtin/entity");
                model.add("display", BLOCK_DISPLAY.deepCopy());
                JsonObject tex = new JsonObject();
                tex.addProperty("particle", iconName(ib.mcc$block(), 1, item.getMetadata(meta) & 15));
                model.add("textures", tex);
            } else if (item instanceof ItemBlock ib && ib.mcc$block().getRenderType() == -1) {
                // 1.7.10 drew blocks without a block model as their 2D icon.
                model.addProperty("parent", "minecraft:item/generated");
                JsonObject tex = new JsonObject();
                tex.addProperty("layer0", icon != null ? nameOf(icon) : iconName(ib.mcc$block(), 1, item.getMetadata(meta) & 15));
                passLayers(item, meta, tex);
                model.add("textures", tex);
            } else if (item instanceof ItemBlock ib && ib.mcc$block().getRenderType() == 22) {
                // builtin/entity + chest display transforms; the BEWLR registered in Client1710 draws the legacy model.
                model.addProperty("parent", "minecraft:item/chest");
                JsonObject tex = new JsonObject();
                tex.addProperty("particle", iconName(ib.mcc$block(), 1, item.getMetadata(meta) & 15));
                model.add("textures", tex);
            } else if (item instanceof ItemBlock ib && icon != null && ib.mcc$block().getItemIconName() == null && !inventory3d(ib.mcc$block())) {
                // 1.7.10 drew an ItemBlock as a block only for the render types RenderBlocks.renderItemIn3d lists (and block
                // renderers that ask for it); the others (panes, bars, torches, plants, rails) were their flat icon.
                model.addProperty("parent", "minecraft:item/generated");
                JsonObject tex = new JsonObject();
                tex.addProperty("layer0", nameOf(icon));
                passLayers(item, meta, tex);
                model.add("textures", tex);
            } else if (item instanceof ItemBlock ib && (icon == null || ib.mcc$block().getItemIconName() == null)) {
                Block block = ib.mcc$block();
                ResourceLocation bid = BuiltInRegistries.BLOCK.getKey(block.mcc$modern);
                int blockMeta = item.getMetadata(meta) & 15;
                model.addProperty("parent", blockModel(bid.getNamespace() + ":block/" + bid.getPath() + "_m" + blockMeta));
                // 1.7.10's slot view of a cube showed its south face on the left and its east face on the right (RenderItem: rotate 210
                // about x, then 45 and -90 about y); minecraft:block/block turns the cube the other way (north/east visible), which hid
                // the front of a machine whose icon differs by side (Thermal Expansion's machines showed the plain side in the slot).
                if (sidesDiffer(block, blockMeta)) {
                    JsonObject gui = new JsonObject();
                    gui.add("rotation", plain(30, 315, 0));
                    gui.add("translation", plain(0, 0, 0));
                    gui.add("scale", plain(0.625, 0.625, 0.625));
                    JsonObject display = new JsonObject();
                    display.add("gui", gui);
                    model.add("display", display);
                }
            } else {
                model.addProperty("parent", item.isFull3D() ? "minecraft:item/handheld" : "minecraft:item/generated");
                JsonObject tex = new JsonObject();
                tex.addProperty("layer0", nameOf(icon));
                passLayers(item, meta, tex);
                model.add("textures", tex);
            }
            put(out, "assets/" + id.getNamespace() + "/models/item/" + id.getPath() + ".json", model);
            if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) org.kylepitcock.legacyconnector.v1_7_10.client.SharedItemModels.note(id, model.toString());
        }
    }

    /**
     * One layer per render pass of an item drawn as a flat icon (item/generated tints layer N with tint index N, the legacy pass). A block
     * item without a block shape was drawn this way too (Thaumcraft's mirrors: frame and pane are two passes of the ItemBlock, #144).
     */
    private static void passLayers(Item item, int meta, JsonObject tex) {
        try {
            if (!item.requiresMultipleRenderPasses()) return;
        } catch (RuntimeException | LinkageError e) {
            return;
        }
        int passes = 2;
        try {
            passes = Math.max(1, Math.min(8, item.getRenderPasses(meta)));
        } catch (RuntimeException ignored) {
        }
        for (int pass = 0; pass < passes; pass++) {
            try {
                IIcon layer = item.getIconFromDamageForRenderPass(meta, pass);
                if (layer != null && !placeholder(nameOf(layer))) tex.addProperty("layer" + pass, nameOf(layer));
            } catch (RuntimeException | LinkageError ignored) {
            }
        }
    }

    /** minecraft:block/block's display transforms for blocks the legacy renderer draws as 0..1 cubes (the slot is posed by the renderer). */
    private static final JsonObject BLOCK_DISPLAY = com.google.gson.JsonParser.parseString("""
            {"ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
             "head": {"rotation": [0, 180, 0], "translation": [0, 13, 7], "scale": [1, 1, 1]},
             "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
             "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
             "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [0.4, 0.4, 0.4]},
             "firstperson_lefthand": {"rotation": [0, 225, 0], "scale": [0.4, 0.4, 0.4]},
             "fixed": {"rotation": [0, 180, 0], "scale": [0.5, 0.5, 0.5]},
             "gui": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]}}
            """).getAsJsonObject();

    /** item/generated's display transforms (builtin/entity models have none of their own). */
    private static final JsonObject GENERATED_DISPLAY = com.google.gson.JsonParser.parseString("""
            {"ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
             "head": {"rotation": [0, 180, 0], "translation": [0, 13, 7], "scale": [1, 1, 1]},
             "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 3, 1], "scale": [0.55, 0.55, 0.55]},
             "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
             "fixed": {"rotation": [0, 180, 0], "scale": [1, 1, 1]},
             "gui": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]}}
            """).getAsJsonObject();

    /** Textures referenced by generated models, by the model's namespace (checked by the client self test). */
    public static final Map<String, java.util.Set<String>> TEXTURE_REFS = new java.util.concurrent.ConcurrentHashMap<>();

    private static void put(Map<String, Supplier<byte[]>> out, String path, JsonObject json) {
        if (json.has("textures") && path.startsWith("assets/")) {
            String ns = path.substring("assets/".length(), path.indexOf('/', "assets/".length()));
            for (var t : json.getAsJsonObject("textures").entrySet()) {
                String ref = t.getValue().getAsString();
                if (!ref.startsWith("#")) TEXTURE_REFS.computeIfAbsent(ns, k -> java.util.concurrent.ConcurrentHashMap.newKeySet()).add(ref);
            }
        }
        byte[] bytes = json.toString().getBytes(StandardCharsets.UTF_8);
        out.put(path, () -> bytes);
    }

    /**
     * Recorded icon; its "name" is already the modern sprite id. On the client its UVs are the sprite's position in
     * the block atlas (legacy code draws atlas-textured quads with them); elsewhere they cover the whole texture.
     */
    record Icon(String getIconName) implements IIcon {
        private float[] uv() {
            return net.neoforged.fml.loading.FMLEnvironment.dist.isClient() ? org.kylepitcock.legacyconnector.v1_7_10.client.AtlasUV.of(getIconName) : null;
        }

        @Override
        public int getIconWidth() {
            float[] uv = uv();
            return uv == null ? 16 : (int) uv[4];
        }

        @Override
        public int getIconHeight() {
            float[] uv = uv();
            return uv == null ? 16 : (int) uv[5];
        }

        @Override
        public float getMinU() {
            float[] uv = uv();
            return uv == null ? 0 : uv[0];
        }

        @Override
        public float getMaxU() {
            float[] uv = uv();
            return uv == null ? 1 : uv[1];
        }

        @Override
        public float getInterpolatedU(double u) {
            return getMinU() + (getMaxU() - getMinU()) * (float) u / 16.0F;
        }

        @Override
        public float getMinV() {
            float[] uv = uv();
            return uv == null ? 0 : uv[2];
        }

        @Override
        public float getMaxV() {
            float[] uv = uv();
            return uv == null ? 1 : uv[3];
        }

        @Override
        public float getInterpolatedV(double v) {
            return getMinV() + (getMaxV() - getMinV()) * (float) v / 16.0F;
        }
    }

    @Override
    public String toString() {
        return "1.7.10 models";
    }
}
