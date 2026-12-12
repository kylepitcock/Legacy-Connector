package org.kylepitcock.legacyconnector.v1_7_10.client;

import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.kylepitcock.legacyconnector.core.Ids;

/**
 * Vanilla 1.7.10 texture paths that moved. Mod textures keep their (normalized) paths, since the loader ships
 * them under the same names.
 */
public final class TextureLocations {
    private static final Map<String, String> RENAMES = new java.util.HashMap<>(Map.ofEntries(
            Map.entry("textures/atlas/items.png", "textures/atlas/blocks.png"),
            // the dirt tile behind 1.7.10's menus and lists (Gui.optionsBackground) is the dirt block texture
            Map.entry("textures/gui/options_background.png", "textures/block/dirt.png"),
            // the book sheet with its page arrows, rebuilt by LegacyGuiTextures
            Map.entry("textures/gui/book.png", LegacyGuiTextures.BOOK),
            Map.entry("textures/gui/title/minecraft.png", LegacyGuiTextures.TITLE),
            Map.entry("textures/gui/container/furnace.png", LegacyGuiTextures.FURNACE),
            Map.entry("textures/gui/container/brewing_stand.png", LegacyGuiTextures.BREWING),
            Map.entry("textures/gui/container/generic_54.png", "textures/gui/container/generic_54.png"),
            Map.entry("textures/entity/chest/normal.png", "textures/entity/chest/normal.png"),
            Map.entry("textures/entity/steve.png", "textures/entity/player/wide/steve.png"),
            Map.entry("textures/entity/alex.png", "textures/entity/player/slim/alex.png"),
            Map.entry("textures/entity/arrow.png", "textures/entity/projectiles/arrow.png"),
            // the enchantment glint (ChromatiCraft's item renderers draw it themselves)
            Map.entry("textures/misc/enchanted_item_glint.png", "textures/misc/enchanted_glint_item.png"),
            Map.entry("textures/entity/zombie_villager/zombie_villager.png", "textures/entity/zombie_villager/zombie_villager.png"),
            Map.entry("textures/entity/villager/villager.png", "textures/entity/villager/villager.png")));

    static {
        // vanilla textures a 1.12 mod binds by path in code (boats, llamas, shulkers, ...), from legacyconnector/resource/vanilla-texture-paths.tsv:
        // taken from Retromod (MIT, see THIRD_PARTY_NOTICES.md), each row checked against the 1.21.1 client jar; the entries above win
        try (java.io.InputStream in = TextureLocations.class.getResourceAsStream("/legacyconnector/resource/vanilla-texture-paths.tsv")) {
            if (in != null) {
                java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
                for (String line; (line = r.readLine()) != null; ) {
                    if (line.isEmpty() || line.charAt(0) == '#') continue;
                    String[] f = line.split("\t");
                    if (f.length >= 2) RENAMES.putIfAbsent("textures/" + f[0], "textures/" + f[1]);
                }
            }
        } catch (java.io.IOException ignored) {
            // a missing table only leaves the hand-written renames
        }
    }

    private TextureLocations() {}

    /** perf.cacheTextureLocations: a mod texture location keeps the modern location it maps to. */
    private static final boolean CACHE = org.kylepitcock.legacyconnector.core.LegacyConfig.perfCacheTextureLocations();

    /**
     * The modern texture of a legacy location. A plain location outside the vanilla namespace always maps to the same modern one (its
     * namespace and path normalized), so it is kept on the location (vanilla paths may name generated sheets that are made on demand).
     */
    public static ResourceLocation modern(legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation legacy) {
        ResourceLocation cached = legacy.mcc$texture;
        if (cached != null) return cached;
        ResourceLocation modern = modern(legacy.getResourceDomain(), legacy.getResourcePath());
        if (CACHE && legacy.getClass() == legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation.class && !modern.getNamespace().equals("minecraft")) {
            legacy.mcc$texture = modern;
        }
        return modern;
    }

    public static ResourceLocation modern(String domain, String path) {
        // "/Reika/RotaryCraft/Textures/GUI/x.png": a class path file, not an asset (an empty path segment is invalid in every pack)
        String ns = Ids.namespace(domain);
        if (ns.equals("minecraft") && ClasspathTextures.isClasspath(path)) return ClasspathTextures.location(path);
        String p = Ids.normalizePath(path);
        while (p.startsWith("/")) p = p.substring(1);
        if (p.contains("//")) p = p.replaceAll("/{2,}", "/");
        if (ns.equals("minecraft")) {
            p = RENAMES.getOrDefault(p, p);
            // 1.7.10 block and item textures under their old names (textures/blocks/planks_oak.png) live under other names now
            boolean block = p.startsWith("textures/blocks/");
            if ((block || p.startsWith("textures/items/")) && p.endsWith(".png")) {
                String name = p.substring(p.indexOf('/', "textures/".length()) + 1, p.length() - 4);
                String modern = org.kylepitcock.legacyconnector.v1_7_10.Assets1710.texture((block ? "blocks/" : "items/") + name, block);
                int colon = modern.indexOf(':');
                if (colon > 0) return ResourceLocation.fromNamespaceAndPath(modern.substring(0, colon), "textures/" + modern.substring(colon + 1) + ".png");
            }
        }
        // 1.7.10's default player skins are 64x32; modern 64x64 sheets make ModelBiped V-coordinates sample the torso/overlay
        if (ns.equals("minecraft") && p.equals("textures/entity/player/wide/steve.png")) return LegacyEntityTextures.steve();
        if (ns.equals("minecraft") && p.equals("textures/entity/player/slim/alex.png")) return LegacyEntityTextures.alex();
        // 1.7.10's zombie pigman skin (64x32 biped), composed from the zombified piglin's (1.12 asks for its 64x64 sheet before this)
        if (ns.equals("minecraft") && p.equals("textures/entity/zombie_pigman.png")) return LegacyEntityTextures.pigman(32);
        // the bat's 64x64 sheet of 1.7.10 and 1.12 (1.20.5 drew a new, 32x32 bat), composed from the modern one
        if (ns.equals("minecraft") && p.equals("textures/entity/bat.png")) return LegacyEntityTextures.bat();
        if (ns.equals("minecraft") && p.equals("textures/gui/icons.png")) LegacyIcons.ensure();
        if (ns.equals("minecraft") && p.equals("textures/gui/widgets.png")) LegacyWidgets.ensure();
        if (ns.equals("minecraft") && p.equals("textures/gui/container/creative_inventory/tabs.png")) LegacyCreativeTabs.ensure();
        if (ns.equals("minecraft") && (p.startsWith("textures/particle/") || p.equals("textures/entity/explosion.png"))) {
            ResourceLocation sheet = LegacyParticleSheets.forPath(p);
            if (sheet != null) return sheet;
        }
        return ResourceLocation.fromNamespaceAndPath(ns, p);
    }
}
