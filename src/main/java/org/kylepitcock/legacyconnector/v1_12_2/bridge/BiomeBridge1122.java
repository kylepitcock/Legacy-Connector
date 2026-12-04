package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import legacyconnector.v1_12_2.net.minecraft.world.biome.Biome;
import net.minecraft.resources.ResourceLocation;

/**
 * Modern biome -> the 1.12.2 biome legacy code sees there: a vanilla biome as its 1.12 counterpart (the {@code Biomes} constant of
 * the closest 1.12 biome), a biome whose id a legacy mod registered as itself. Lookups are cached (mods sample biomes per block).
 */
public final class BiomeBridge1122 {
    private BiomeBridge1122() {}

    /** modern vanilla biome path -> 1.12 Biomes field. */
    private static final Map<String, String> VANILLA = new HashMap<>();
    private static final Map<ResourceLocation, Biome> CACHE = new ConcurrentHashMap<>();

    private static void map(String legacyField, String... modern) {
        for (String m : modern) VANILLA.put(m, legacyField);
    }

    static {
        map("OCEAN", "ocean", "warm_ocean", "lukewarm_ocean", "cold_ocean");
        map("DEEP_OCEAN", "deep_ocean", "deep_lukewarm_ocean", "deep_cold_ocean");
        map("FROZEN_OCEAN", "frozen_ocean", "deep_frozen_ocean");
        map("PLAINS", "plains", "meadow");
        map("MUTATED_PLAINS", "sunflower_plains");
        map("DESERT", "desert");
        map("EXTREME_HILLS", "windswept_hills", "stony_peaks");
        map("EXTREME_HILLS_WITH_TREES", "windswept_forest");
        map("MUTATED_EXTREME_HILLS", "windswept_gravelly_hills");
        map("FOREST", "forest");
        map("MUTATED_FOREST", "flower_forest");
        map("TAIGA", "taiga", "grove");
        map("REDWOOD_TAIGA", "old_growth_pine_taiga");
        map("MUTATED_REDWOOD_TAIGA", "old_growth_spruce_taiga");
        map("COLD_TAIGA", "snowy_taiga");
        map("SWAMPLAND", "swamp", "mangrove_swamp");
        map("RIVER", "river");
        map("FROZEN_RIVER", "frozen_river");
        map("HELL", "nether_wastes", "soul_sand_valley", "crimson_forest", "warped_forest", "basalt_deltas");
        map("SKY", "the_end", "end_highlands", "end_midlands", "small_end_islands", "end_barrens");
        map("VOID", "the_void");
        map("ICE_PLAINS", "snowy_plains", "snowy_slopes");
        map("MUTATED_ICE_FLATS", "ice_spikes");
        map("ICE_MOUNTAINS", "frozen_peaks", "jagged_peaks");
        map("MUSHROOM_ISLAND", "mushroom_fields");
        map("BEACH", "beach");
        map("COLD_BEACH", "snowy_beach");
        map("STONE_BEACH", "stony_shore");
        map("JUNGLE", "jungle");
        map("JUNGLE_EDGE", "sparse_jungle");
        map("MUTATED_JUNGLE", "bamboo_jungle");
        map("BIRCH_FOREST", "birch_forest");
        map("MUTATED_BIRCH_FOREST", "old_growth_birch_forest");
        map("ROOFED_FOREST", "dark_forest");
        map("SAVANNA", "savanna");
        map("SAVANNA_PLATEAU", "savanna_plateau");
        map("MUTATED_SAVANNA", "windswept_savanna");
        map("MESA", "badlands");
        map("MESA_ROCK", "wooded_badlands");
        map("MUTATED_MESA", "eroded_badlands");
        // 1.12 forest hills is a hills variant of forest (modernIds falls back to forest); cherry groves read as forest
        map("FOREST", "cherry_grove");
        map("PLAINS", "dripstone_caves", "lush_caves", "deep_dark");
    }

    /** The legacy biome at a modern biome (plains when there is none). */
    public static Biome legacy(net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> holder) {
        ResourceLocation key = holder == null ? null : holder.unwrapKey().map(net.minecraft.resources.ResourceKey::location).orElse(null);
        return legacy(key);
    }

    public static Biome legacy(ResourceLocation key) {
        if (key == null) return fallback();
        Biome cached = CACHE.get(key);
        if (cached != null) return cached;
        Biome found = null;
        try {
            found = Registries1122.BIOMES.getValue(new legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation(key.getNamespace(), key.getPath()));
            if (found == null && !"minecraft".equals(key.getNamespace())) found = byModernId(key);
            if ("minecraft".equals(key.getNamespace())) {
                String field = VANILLA.get(key.getPath());
                Biome vanilla = field == null ? null : (Biome) legacyconnector.v1_12_2.net.minecraft.init.Biomes.class.getField(field).get(null);
                if (vanilla != null) found = vanilla;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            // plains
        }
        if (found == null) found = fallback();
        if (found != null) CACHE.put(key, found);
        return found;
    }

    /**
     * The mod biome placed as a modern id that is not its own registry name: 1.12 names could hold spaces ({@link #modernId} replaces them). Looked up
     * by registry name alone, every Galacticraft planet biome ("Outer Space") answered as plains, which decorated the Moon with oak trees and flowers
     * and left Kepler-22b without its trees and ores (#336, #375).
     */
    private static Biome byModernId(ResourceLocation key) {
        for (Biome b : Registries1122.BIOMES.getValuesCollection()) {
            if (b != null && isModBiome(b) && b.getRegistryName() != null && key.equals(modernId(b))) return b;
        }
        return null;
    }

    private static Biome fallback() {
        return legacyconnector.v1_12_2.net.minecraft.init.Biomes.PLAINS;
    }

    // ------------------------------------------------------------------ legacy -> modern (area F: natural spawns)

    /**
     * The modern biomes a legacy biome stands for: a 1.12 vanilla biome's modern counterparts (hills, edges and mutated variants
     * fall back to their base biome), or nothing for a mod biome.
     */
    public static java.util.List<ResourceLocation> modernIds(Biome biome) {
        java.util.List<ResourceLocation> out = new java.util.ArrayList<>();
        var name = biome == null ? null : biome.getRegistryName();
        if (name == null || !"minecraft".equals(name.getNamespace())) return out;
        String field = name.getPath().toUpperCase(java.util.Locale.ROOT);
        for (String candidate : new String[] {field, field.replace("_HILLS", "").replace("_EDGE", ""), field.replace("MUTATED_", ""),
                field.replace("MUTATED_", "").replace("_HILLS", "").replace("_EDGE", "").replace("_ROCK", "")}) {
            for (var e : VANILLA.entrySet()) {
                if (e.getValue().equals(candidate)) out.add(ResourceLocation.withDefaultNamespace(e.getKey()));
            }
            if (!out.isEmpty()) break;
        }
        // cave biomes map to plains for lookups; they are not plains for spawning
        out.removeIf(id -> id.getPath().equals("dripstone_caves") || id.getPath().equals("lush_caves") || id.getPath().equals("deep_dark"));
        return out;
    }

    /** Whether the biome is a mod's: it has a registry name outside {@code minecraft}. */
    public static boolean isModBiome(Biome biome) {
        var name = biome == null ? null : biome.getRegistryName();
        return name != null && !"minecraft".equals(name.getNamespace());
    }

    /**
     * The modern biome a legacy biome is placed as: a mod biome as its own generated biome ({@code <namespace>:<name>}, see
     * {@link LegacyBiomes1122}), a vanilla one as its first modern counterpart, plains for anything else.
     */
    public static ResourceLocation modernId(Biome biome) {
        if (biome != null) {
            var name = biome.getRegistryName();
            // 1.12 registry names could hold anything (Galacticraft's "outer space"); a modern path is [a-z0-9/._-]
            if (isModBiome(biome)) return ResourceLocation.fromNamespaceAndPath(name.getNamespace(), name.getPath().toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9/._-]", "_"));
            var modern = modernIds(biome);
            if (!modern.isEmpty()) return modern.get(0);
        }
        return ResourceLocation.withDefaultNamespace("plains");
    }

    /** The paths of the modern vanilla biomes that have a 1.12 counterpart. */
    public static java.util.Set<String> vanillaModernPaths() {
        return java.util.Set.copyOf(VANILLA.keySet());
    }
}
