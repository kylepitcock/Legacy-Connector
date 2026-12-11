package org.kylepitcock.legacyconnector.v1_6_4.bridge;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureAtlasSprite;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.util.IIcon;
import org.kylepitcock.legacyconnector.v1_7_10.Assets1710;

/**
 * Minecraft 1.4.7's textures are indices into 16x16 sprite sheets ({@code /terrain.png}, {@code /gui/items.png}, a mod's own sheet named by
 * {@code setTextureFile} / {@code ITextureProvider.getTextureFile()}); the game since 1.5 has icons. This maps (sheet, index) onto the sprite of the
 * generated resource pack:
 * <ul>
 *     <li>the vanilla sheets through the 256-entry tables {@code legacyconnector/v1_6_4/sheet-terrain.tsv} and {@code sheet-items.tsv} (index, tab,
 *     1.7.10 texture name), made from the 1.4.7 sheets by tools/gen_sheets_147.py;</li>
 *     <li>a mod's sheet through the tiles the loader cut from it ({@code assets/legacy147/textures/blocks/<sheet slug>/<index>.png}, see
 *     {@code SheetCutter} in the loader), sprite {@code legacy147:blocks/<slug>/<index>};</li>
 *     <li>ModLoader's {@code addOverride(sheet, file)} / {@code getUniqueSpriteIndex(sheet)}: virtual indices from 256 up, mapped to the single file
 *     the loader copied to {@code legacy147/override/<slug>}.</li>
 * </ul>
 * The whole sheet image stays in the jar for tessellator renderers that bind it themselves.
 */
public final class SpriteSheets147 {
    public static final String TERRAIN = "/terrain.png";
    public static final String ITEMS = "/gui/items.png";

    private static final Map<String, IIcon> ICONS = new ConcurrentHashMap<>();
    /** {@code sheet#index} of a ModLoader override (virtual index) to its sprite id. */
    private static final Map<String, String> OVERRIDES = new ConcurrentHashMap<>();
    private static final Map<String, Integer> NEXT_VIRTUAL = new HashMap<>();
    private static volatile String[] terrain;
    private static volatile String[] items;

    private SpriteSheets147() {}

    /** The sprite of the tile {@code index} of the sheet the block or item names, as the bridge methods and the shim's default {@code getIcon} ask. */
    public static IIcon mcc$icon(Object owner, int index) {
        String sheet;
        boolean block = !(owner instanceof Item);
        // an ItemBlock's getIconFromDamage answers a tile of its BLOCK's sheet (ExtrabiomesXL's MultiItemBlock: block.getBlockTextureFromSideAndMetadata(0, damage)),
        // not of /gui/items.png: saplings and plants drew helmets and ingots in the inventory (#357)
        if (owner instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemBlock ib && ib.mcc$block() != null) {
            return icon(ib.mcc$block().getTextureFile(), index, true);
        }
        if (owner instanceof Block b) sheet = b.getTextureFile();
        else if (owner instanceof Item i) sheet = i.getTextureFile();
        else sheet = TERRAIN;
        return icon(sheet, index, block);
    }

    public static IIcon icon(String sheet, int index, boolean block) {
        String key = normalize(sheet) + "#" + index + (block ? "b" : "i");
        IIcon icon = ICONS.get(key);
        if (icon == null) {
            String id = spriteId(sheet, index, block);
            icon = block && index >= 0 && index < 256 && normalize(sheet).equals(TERRAIN) ? new TerrainTile(id, index) : TextureAtlasSprite.makeAtlasSprite(id);
            REVERSE.putIfAbsent(id, index);
            ICONS.put(key, icon);
        }
        return icon;
    }

    /**
     * A tile a block named by its {@code /terrain.png} index. It keeps the index: 1.4.7 sampled it in whatever image was bound when the face was drawn,
     * and the vanilla texture it stands for does not give the index back (several tiles share one texture, unnamed ones share the missing texture).
     */
    public static final class TerrainTile extends TextureAtlasSprite {
        public final int index;

        TerrainTile(String id, int index) {
            super(id);
            this.index = index;
        }
    }

    /** Sprite id to sheet index of every tile handed out by {@link #icon}: mods that kept 1.4.7's index API ask for the index behind an icon. */
    private static final Map<String, Integer> REVERSE = new ConcurrentHashMap<>();

    /**
     * The sheet index behind an icon (1.4.7 {@code getIconFromDamage}/{@code getBlockTextureFromSide} returned it): the tile a cut-sheet icon came from, the vanilla
     * tile of a vanilla icon, 0 when it has none.
     */
    public static int indexOf(IIcon icon, boolean block) {
        if (icon == null) return 0;
        String name = icon.getIconName();
        Integer i = name == null ? null : REVERSE.get(name);
        if (i != null) return i;
        int vanilla = block ? terrainIndexOf(name) : itemsIndexOf(name);
        if (vanilla < 0 && name != null) vanilla = modernIndexOf(name, block);
        return Math.max(vanilla, 0);
    }

    private static final Map<Boolean, Map<String, Integer>> MODERN_INDEX = new ConcurrentHashMap<>();

    /**
     * The vanilla tile that shows the same modern texture as the icon, -1 for none: a vanilla item's icon is named as 1.21.1 names it
     * ("water_bucket"), the sheet tables as 1.7.10 did ("bucket_water").
     */
    private static int modernIndexOf(String name, boolean block) {
        Map<String, Integer> map = MODERN_INDEX.computeIfAbsent(block, b -> {
            Map<String, Integer> m = new HashMap<>();
            for (int i = 0; i < 256; i++) {
                String n = vanillaName(b, i);
                if (n != null) m.putIfAbsent(Assets1710.texture("minecraft:" + n, b), i);
            }
            return m;
        });
        // an icon of a vanilla item is named by its sprite already ("minecraft:item/water_bucket"): that is the key, not a name to resolve again
        String key = name.startsWith("minecraft:item/") || name.startsWith("minecraft:block/") ? name
                : Assets1710.texture(name.indexOf(':') < 0 ? "minecraft:" + name : name, block);
        Integer i = map.get(key);
        return i == null ? -1 : i;
    }

    private static volatile Map<String, Integer> itemsIndex;

    /** The {@code /gui/items.png} tile of a vanilla item texture by its name ("iron_ingot"), -1 when the sheet has no such tile. */
    public static int itemsIndexOf(String legacyName) {
        if (legacyName == null) return -1;
        Map<String, Integer> map = itemsIndex;
        if (map == null) {
            map = new HashMap<>();
            for (int i = 0; i < 256; i++) {
                String n = vanillaName(false, i);
                if (n != null) map.putIfAbsent(n, i);
            }
            itemsIndex = map;
        }
        String n = legacyName.startsWith("minecraft:") ? legacyName.substring(10) : legacyName;
        if (n.startsWith("items/")) n = n.substring(6);
        Integer i = map.get(n);
        return i == null ? -1 : i;
    }

    /** The modern sprite id of a tile (not registered; the pack generator and the atlas know it from the resource pack). */
    public static String spriteId(String sheet, int index, boolean block) {
        String norm = normalize(sheet);
        String override = OVERRIDES.get(norm + "#" + index);
        if (override != null) return override;
        if (norm.equals(TERRAIN) || norm.equals(ITEMS)) {
            String name = vanillaName(norm.equals(TERRAIN), index);
            if (name == null) return "minecraft:missingno";
            return Assets1710.texture("minecraft:" + name, norm.equals(TERRAIN));
        }
        return Assets1710.texture("legacy147:" + slug(norm) + "/" + index, true);
    }

    private static final Map<String, Boolean> CUT = new ConcurrentHashMap<>();

    /** Whether the sheet is one the pack has tiles for (a mod's cut sheet, or a vanilla sheet of the tables). */
    public static boolean isCutSheet(String sheet) {
        String norm = normalize(sheet);
        if (norm.equals(TERRAIN) || norm.equals(ITEMS)) return true;
        return CUT.computeIfAbsent(norm, n -> {
            try {
                var rm = net.minecraft.client.Minecraft.getInstance().getResourceManager();
                return !rm.listResources("textures/blocks/" + slug(n), rl -> rl.getNamespace().equals("legacy147")).isEmpty();
            } catch (RuntimeException | LinkageError e) {
                return false;
            }
        });
    }

    // ---- ModLoader

    /** {@code ModLoader.getUniqueSpriteIndex(sheet)}: a free index of the sheet (virtual: above the 256 the file has), which {@code addOverride} then fills. */
    public static synchronized int uniqueIndex(String sheet) {
        String norm = normalize(sheet);
        int next = NEXT_VIRTUAL.getOrDefault(norm, 256);
        NEXT_VIRTUAL.put(norm, next + 1);
        return next;
    }

    /** {@code ModLoader.addOverride(sheet, file)}: a new tile of the sheet, drawn from the (16x16) image {@code file} of the mod. */
    public static int override(String sheet, String file) {
        int index = uniqueIndex(sheet);
        override(sheet, file, index);
        return index;
    }

    public static void override(String sheet, String file, int index) {
        String norm = normalize(sheet);
        OVERRIDES.put(norm + "#" + index, Assets1710.texture("legacy147:override/" + slug(normalize(file)), true));
        ICONS.keySet().removeIf(k -> k.startsWith(norm + "#" + index));
    }

    // ---- names

    /** A sheet path in one form: leading slash, lower case. */
    public static String normalize(String path) {
        if (path == null) return TERRAIN;
        String p = path.replace('\\', '/').toLowerCase(Locale.ROOT);
        return p.startsWith("/") ? p : "/" + p;
    }

    /** The folder name of a sheet's tiles; the same function as the loader's {@code SheetCutter.slug}. */
    public static String slug(String normalizedPath) {
        String p = normalizedPath.startsWith("/") ? normalizedPath.substring(1) : normalizedPath;
        StringBuilder sb = new StringBuilder(p.length());
        for (char c : p.toCharArray()) sb.append((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') ? c : '_');
        return sb.toString();
    }

    private static String vanillaName(boolean isTerrain, int index) {
        String[] table = isTerrain ? terrain : items;
        if (table == null) {
            table = load(isTerrain ? "sheet-terrain.tsv" : "sheet-items.tsv");
            if (isTerrain) terrain = table;
            else items = table;
        }
        return index >= 0 && index < table.length ? table[index] : null;
    }

    private static volatile Map<String, Integer> terrainIndex;

    /** The {@code /terrain.png} tile of a vanilla block texture by its 1.7.10 name ("cobblestone"), -1 when the sheet has no such tile. */
    public static int terrainIndexOf(String legacyName) {
        if (legacyName == null) return -1;
        Map<String, Integer> map = terrainIndex;
        if (map == null) {
            map = new HashMap<>();
            for (int i = 0; i < 256; i++) {
                String n = vanillaName(true, i);
                if (n != null) map.putIfAbsent(n, i);
            }
            terrainIndex = map;
        }
        String n = legacyName.startsWith("minecraft:") ? legacyName.substring(10) : legacyName;
        if (n.startsWith("blocks/")) n = n.substring(7);
        Integer i = map.get(n);
        return i == null ? -1 : i;
    }

    private static String[] load(String file) {
        String[] out = new String[256];
        try (InputStream in = SpriteSheets147.class.getClassLoader().getResourceAsStream("legacyconnector/v1_6_4/" + file)) {
            if (in != null) {
                BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                    if (line.isBlank() || line.startsWith("#")) continue;
                    String[] p = line.strip().split("\t");
                    if (p.length >= 2) {
                        int i = Integer.parseInt(p[0]);
                        if (i >= 0 && i < 256) out[i] = p[1];
                    }
                }
            }
        } catch (IOException | NumberFormatException e) {
            throw new IllegalStateException("Corrupt sheet table " + file, e);
        }
        return out;
    }
}
