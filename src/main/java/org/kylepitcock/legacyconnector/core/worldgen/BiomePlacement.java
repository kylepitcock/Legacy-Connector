package org.kylepitcock.legacyconnector.core.worldgen;

import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import net.neoforged.fml.ModList;
import org.kylepitcock.legacyconnector.mixin.MultiNoiseBiomeSourceAccessor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Places legacy mod biomes in the overworld by sharing the climate points of their vanilla analogs: each legacy biome is
 * modelled on a vanilla land biome (its "analog", chosen by the legacy family from the legacy climate and type tags) and
 * takes a share of that biome's climate space in proportion to its legacy weight.
 *
 * <p>NeoForge has no API that adds a biome to the overworld, so the connector adds the biomes to the climate list of the
 * overworld's multi-noise biome source ({@link #blend}). TerraBlender is not a dependency. When a pack already has it, it
 * owns the overworld layout, and the legacy biomes join it as TerraBlender regions instead ({@link #region}).
 */
public final class BiomePlacement {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Biomes");

    /** A legacy biome, the vanilla biome whose climate points it shares, and its legacy generation weight (> 0). */
    public record Entry(ResourceKey<Biome> biome, ResourceKey<Biome> analog, int weight) {}

    private static final java.util.List<Supplier<List<Entry>>> suppliers = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static boolean terraBlenderRegistered;
    private static volatile MultiNoiseBiomeSource nativeSource;
    private static volatile Climate.ParameterList<Holder<Biome>> nativeParameters;

    private BiomePlacement() {}

    /** Installed by a legacy family once its biomes and their weights are known (after postInit). */
    public static synchronized void setEntries(Supplier<List<Entry>> supplier) {
        if (!suppliers.contains(supplier)) suppliers.add(supplier); // each legacy version adds its own source; entries() concatenates them
    }

    /** The legacy biomes to place in the overworld (empty when there are none or they cannot be read). */
    public static List<Entry> entries() {
        try {
            List<Entry> all = new java.util.ArrayList<>();
            for (Supplier<List<Entry>> supplier : suppliers) {
                List<Entry> list = supplier.get();
                if (list != null) all.addAll(list);
            }
            return all;
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("Legacy biome placement data could not be read: {}", e.toString());
            return List.of();
        }
    }

    private static boolean commonSetupDone;

    /**
     * TerraBlender's regions may only be registered from common setup (enqueued work): touching {@code terrablender.api.Regions}
     * earlier runs its static setup before TerraBlender's config is loaded, which fails and breaks the class for every mod (the
     * legacy biomes registered it right after legacy loading, during the registry events, and VanillaBackport crashed in ATM10).
     */
    public static void onCommonSetup(net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            synchronized (BiomePlacement.class) {
                commonSetupDone = true;
            }
            registerTerraBlender();
        });
    }

    /** Registers the optional TerraBlender region when that mod is already present. */
    public static synchronized void registerTerraBlender() {
        if (terraBlenderRegistered || !commonSetupDone || !ModList.get().isLoaded("terrablender")) return;
        List<Entry> list = entries();
        if (list.isEmpty() || org.kylepitcock.legacyconnector.core.LegacyConfig.legacyBiomeFrequency() <= 0) return;
        int total = 0;
        for (Entry e : list) total += e.weight();
        // TerraBlender's vanilla region has weight 10 by default: legacy biomes of total weight 30 make a region as common as it.
        int weight = Math.max(1, Math.min(12, Math.round((float) (total / 3.0F * org.kylepitcock.legacyconnector.core.LegacyConfig.legacyBiomeFrequency()))));
        // One region per biome of the most crowded analog (a region's weight is at least 1, so many regions may add up to more).
        int regions = regionCount(list);
        weight = Math.max(weight, regions);
        try {
            // Keep the optional API isolated: this class is not resolved unless TerraBlender is actually installed.
            Class<?> region = Class.forName("org.kylepitcock.legacyconnector.compat.terrablender.LegacyRegion", true,
                    BiomePlacement.class.getClassLoader());
            for (int i = 0; i < regions; i++) {
                region.getMethod("register", int.class, int.class, int.class)
                        .invoke(null, i, regions, weight / regions + (i < weight % regions ? 1 : 0));
                terraBlenderRegistered = true;
            }
            LOG.info("Legacy biomes: optional TerraBlender region registered (total weight {}, {} biome(s) over {} region(s))", weight, list.size(), regions);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LOG.warn("Optional TerraBlender integration is unavailable; the native biome-placement path will be used: {}", e.toString());
        }
    }

    public static boolean hasTerraBlenderRegion() {
        return terraBlenderRegistered;
    }

    /**
     * Installs a connector-owned climate overlay on the actual overworld multi-noise source. The source's current entries are the
     * base, so changes already made by other mods are retained. The custom legacy-world-type source uses its own layer stack and
     * must not be bound here.
     */
    public static synchronized boolean bindNative(MinecraftServer server, MultiNoiseBiomeSource source) {
        nativeSource = null;
        nativeParameters = null;
        if (terraBlenderRegistered || source == null) return false;

        double frequency = org.kylepitcock.legacyconnector.core.LegacyConfig.legacyBiomeFrequency();
        List<Entry> available = entries();
        if (frequency <= 0 || available.isEmpty()) return false;

        Registry<Biome> registry = server.registryAccess().registryOrThrow(Registries.BIOME);
        List<Entry> valid = available.stream()
                .filter(e -> registry.containsKey(e.biome()) && registry.containsKey(e.analog()))
                .toList();
        if (valid.isEmpty()) {
            LOG.info("Legacy biome placement: no registered biome/analog pairs are available for the native overworld source");
            return false;
        }

        try {
            Climate.ParameterList<Holder<Biome>> base =
                    ((MultiNoiseBiomeSourceAccessor) (Object) source).legacyconnector$parameters();
            List<Pair<Climate.ParameterPoint, Holder<Biome>>> blended = blend(
                    base.values(), valid,
                    holder -> holder.unwrapKey().orElse(null),
                    key -> registry.getHolder(key).orElseThrow(() -> new IllegalStateException("Missing biome holder " + key)),
                    frequency);
            nativeParameters = new Climate.ParameterList<>(blended);
            nativeSource = source;
            LOG.info("Legacy biomes: native overworld multi-noise overlay installed ({} biome(s), {} climate entries, frequency {})",
                    valid.size(), blended.size(), frequency);
            return true;
        } catch (RuntimeException | LinkageError e) {
            nativeParameters = null;
            nativeSource = null;
            LOG.error("Native legacy biome placement could not be installed; the original overworld biome source is preserved", e);
            return false;
        }
    }

    /** The replacement climate list is returned only for the exact source bound as this server's overworld. */
    public static Climate.ParameterList<Holder<Biome>> nativeParametersFor(MultiNoiseBiomeSource source) {
        return source == nativeSource ? nativeParameters : null;
    }

    public static synchronized void clearNative() {
        nativeSource = null;
        nativeParameters = null;
    }

    /** The vanilla overworld climate layout (parameter points to biome keys), independent of any registry. */
    public static List<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> vanillaOverworld() {
        return MultiNoiseBiomeSourceParameterList.knownPresets().get(MultiNoiseBiomeSourceParameterList.Preset.OVERWORLD).values();
    }

    /**
     * Weight the vanilla analog keeps in each of its parameter points: a vanilla biome is in two of Forge 1.7.10's
     * {@code BiomeManager} climate lists with weight 10 each, so a legacy biome of weight 10 takes a third of its analog's points.
     */
    public static final int ANALOG_WEIGHT = 20;

    /**
     * {@code base} with the points of every analog shared among the legacy biomes modelled on it. Whole climate cells change
     * owner: all points of an analog with the same temperature and humidity go to one biome, so it fills areas as large as a
     * vanilla biome's. Cutting every point into one slice per biome showed in the world as thin bands (#357). An analog with
     * too few cells is divided by erosion as well, then point by point; only one with fewer points than that needs has its
     * humidity intervals cut ({@link #cut}). Each legacy biome gets at least one cell, the rest go by weight, the analog's
     * own being {@code ANALOG_WEIGHT}. Points of other biomes are kept as they are.
     */
    public static <T> List<Pair<Climate.ParameterPoint, T>> blend(List<Pair<Climate.ParameterPoint, T>> base, List<Entry> entries,
            Function<T, ResourceKey<Biome>> keyOf, Function<ResourceKey<Biome>, T> valueOf, double frequency) {
        if (frequency <= 0 || entries.isEmpty()) return base;
        Map<ResourceKey<Biome>, List<Entry>> byAnalog = new LinkedHashMap<>();
        entries.stream().sorted(Comparator.comparing(e -> e.biome().location()))
                .forEach(e -> byAnalog.computeIfAbsent(e.analog(), k -> new ArrayList<>()).add(e));
        Map<ResourceKey<Biome>, List<Climate.ParameterPoint>> points = new HashMap<>();
        for (Pair<Climate.ParameterPoint, T> pair : base) {
            ResourceKey<Biome> key = keyOf.apply(pair.getSecond());
            if (key != null && byAnalog.containsKey(key)) points.computeIfAbsent(key, k -> new ArrayList<>()).add(pair.getFirst());
        }
        // coarsest first; depth is never part of a cell, so the ground and what is under it stay the same biome
        List<Function<Climate.ParameterPoint, Object>> cellKinds = List.of(
                p -> List.of(p.temperature(), p.humidity()),
                p -> List.of(p.temperature(), p.humidity(), p.erosion()),
                p -> List.of(p.temperature(), p.humidity(), p.erosion(), p.continentalness(), p.weirdness()));
        Map<ResourceKey<Biome>, Function<Climate.ParameterPoint, Object>> cellOf = new HashMap<>();
        Map<ResourceKey<Biome>, Map<Object, ResourceKey<Biome>>> owners = new HashMap<>(); // a null owner is the analog
        points.forEach((analog, list) -> {
            List<Entry> group = byAnalog.get(analog);
            for (Function<Climate.ParameterPoint, Object> kind : cellKinds) {
                List<Object> cells = list.stream().map(kind).distinct().toList();
                if (cells.size() <= group.size()) continue;
                List<ResourceKey<Biome>> slots = slots(group, cells.size(), frequency);
                Map<Object, ResourceKey<Biome>> owner = new HashMap<>();
                for (int i = 0; i < cells.size(); i++) owner.put(cells.get(i), slots.get(i));
                cellOf.put(analog, kind);
                owners.put(analog, owner);
                break;
            }
        });
        Map<ResourceKey<Biome>, T> values = new HashMap<>();
        List<Pair<Climate.ParameterPoint, T>> out = new ArrayList<>(base.size());
        for (Pair<Climate.ParameterPoint, T> pair : base) {
            ResourceKey<Biome> key = keyOf.apply(pair.getSecond());
            List<Entry> group = key == null ? null : byAnalog.get(key);
            if (group == null) {
                out.add(pair);
            } else if (!owners.containsKey(key)) {
                cut(pair, group, valueOf, values, frequency, out);
            } else {
                ResourceKey<Biome> owner = owners.get(key).get(cellOf.get(key).apply(pair.getFirst()));
                out.add(owner == null ? pair : Pair.of(pair.getFirst(), values.computeIfAbsent(owner, valueOf)));
            }
        }
        return out;
    }

    /**
     * For an analog with too few points to hand out whole: the humidity interval is cut into consecutive pieces, the analog
     * keeping {@code ANALOG_WEIGHT} parts and each legacy biome getting its weight, in the order analog / legacy / analog...
     */
    private static <T> void cut(Pair<Climate.ParameterPoint, T> pair, List<Entry> group, Function<ResourceKey<Biome>, T> valueOf,
            Map<ResourceKey<Biome>, T> values, double frequency, List<Pair<Climate.ParameterPoint, T>> out) {
        Climate.ParameterPoint p = pair.getFirst();
        long min = p.humidity().min();
        long max = p.humidity().max();
        int n = group.size();
        if (max - min < 2L * n + 1) { // too narrow to cut: the analog keeps it
            out.add(pair);
            return;
        }
        // the analog's weight is split into n+1 gaps around the legacy pieces
        double legacyTotal = 0;
        for (Entry e : group) legacyTotal += Math.max(1, e.weight()) * frequency;
        double gap = ANALOG_WEIGHT / (double) (n + 1);
        double total = legacyTotal + ANALOG_WEIGHT;
        long span = max - min;
        double cumulative = 0;
        long lo = min;
        for (int i = 0; i <= n; i++) {
            cumulative += gap;
            long hi = i == n ? max : Math.max(lo + 1, min + (long) (span * cumulative / total));
            out.add(Pair.of(withHumidity(p, lo, hi), pair.getSecond()));
            lo = hi;
            if (i == n) break;
            Entry e = group.get(i);
            cumulative += Math.max(1, e.weight()) * frequency;
            hi = Math.max(lo + 1, min + (long) (span * cumulative / total));
            if (hi > max) hi = max;
            out.add(Pair.of(withHumidity(p, lo, hi), values.computeIfAbsent(e.biome(), valueOf)));
            lo = hi;
        }
    }

    /** The most TerraBlender regions the legacy biomes are spread over (each holds a copy of the climate layout). */
    public static final int MAX_REGIONS = 16;

    /** How many TerraBlender regions the legacy biomes need: one per biome of the most crowded analog. */
    public static int regionCount(List<Entry> entries) {
        Map<ResourceKey<Biome>, Integer> sizes = new HashMap<>();
        int max = 1;
        for (Entry e : entries) max = Math.max(max, sizes.merge(e.analog(), 1, Integer::sum));
        return Math.min(MAX_REGIONS, max);
    }

    /**
     * {@code base} as one of {@code count} regions: all points of an analog go to ONE biome in it, so a legacy biome fills a whole
     * area instead of a slice of a climate interval (slices of the humidity axis show in the world as thin contour bands next to
     * each other). Over the regions each biome of an analog gets a number of regions in proportion to its weight (at least one);
     * the analog takes its own share ({@code ANALOG_WEIGHT}) of the regions that are left. With more biomes than regions a
     * region shares the analog's points among several biomes by erosion band.
     */
    public static <T> List<Pair<Climate.ParameterPoint, T>> region(List<Pair<Climate.ParameterPoint, T>> base, List<Entry> entries,
            int index, int count, Function<T, ResourceKey<Biome>> keyOf, Function<ResourceKey<Biome>, T> valueOf, double frequency) {
        if (frequency <= 0 || entries.isEmpty()) return base;
        Map<ResourceKey<Biome>, List<Entry>> byAnalog = new LinkedHashMap<>();
        entries.stream().sorted(Comparator.comparing(e -> e.biome().location()))
                .forEach(e -> byAnalog.computeIfAbsent(e.analog(), k -> new ArrayList<>()).add(e));
        Map<ResourceKey<Biome>, List<ResourceKey<Biome>>> chosen = new HashMap<>();
        int turn = 0; // analogs start at different regions, so one region is not "everyone's first biome"
        for (var group : byAnalog.entrySet()) {
            List<Entry> list = group.getValue();
            List<ResourceKey<Biome>> here = new ArrayList<>();
            if (list.size() > count) {
                for (int i = index; i < list.size(); i += count) here.add(list.get(i).biome());
            } else {
                ResourceKey<Biome> biome = slots(list, count, frequency).get((index + turn) % count);
                if (biome != null) here.add(biome); // null: the analog keeps its points in this region
            }
            chosen.put(group.getKey(), here);
            turn++;
        }
        Map<ResourceKey<Biome>, T> values = new HashMap<>();
        List<Pair<Climate.ParameterPoint, T>> out = new ArrayList<>(base.size());
        for (Pair<Climate.ParameterPoint, T> pair : base) {
            ResourceKey<Biome> key = keyOf.apply(pair.getSecond());
            List<ResourceKey<Biome>> here = key == null ? null : chosen.get(key);
            if (here == null || here.isEmpty()) {
                out.add(pair);
                continue;
            }
            Climate.Parameter erosion = pair.getFirst().erosion();
            int band = Math.floorMod(Long.hashCode(erosion.min() * 31 + erosion.max()), here.size());
            out.add(Pair.of(pair.getFirst(), values.computeIfAbsent(here.get(band), valueOf)));
        }
        return out;
    }

    /** {@code count} region slots of one analog ({@code null} = the analog itself): every legacy biome at least one, the rest by weight. */
    private static List<ResourceKey<Biome>> slots(List<Entry> list, int count, double frequency) {
        double[] weight = new double[list.size() + 1];
        int[] got = new int[list.size() + 1];
        weight[list.size()] = ANALOG_WEIGHT;
        for (int i = 0; i < list.size(); i++) {
            weight[i] = Math.max(1, list.get(i).weight()) * frequency;
            got[i] = 1;
        }
        for (int left = count - list.size(); left > 0; left--) {
            int best = 0;
            for (int i = 1; i < weight.length; i++) {
                if (weight[i] / (got[i] + 1) > weight[best] / (got[best] + 1)) best = i;
            }
            got[best]++;
        }
        // interleaved, so one biome's regions are spread over the indices
        List<ResourceKey<Biome>> slots = new ArrayList<>(count);
        for (int round = 0; slots.size() < count; round++) {
            for (int i = 0; i < got.length && slots.size() < count; i++) {
                if (got[i] > round) slots.add(i == list.size() ? null : list.get(i).biome());
            }
        }
        return slots;
    }

    private static Climate.ParameterPoint withHumidity(Climate.ParameterPoint p, long min, long max) {
        return new Climate.ParameterPoint(p.temperature(), new Climate.Parameter(min, max), p.continentalness(), p.erosion(), p.depth(),
                p.weirdness(), p.offset());
    }
}
