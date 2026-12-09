package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import org.kylepitcock.legacyconnector.core.flags.Flags;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import legacyconnector.v1_12_2.net.minecraft.entity.EnumCreatureType;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import legacyconnector.v1_12_2.net.minecraft.world.chunk.Chunk;
import legacyconnector.v1_12_2.net.minecraft.world.gen.IChunkGenerator;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.IWorldGenerator;
import net.minecraft.world.level.WorldGenLevel;
import org.kylepitcock.legacyconnector.core.worldgen.LegacyWorldGenFeature;

/**
 * Runs the 1.12.2 {@link IWorldGenerator}s (ores, plants, small structures of mods) once per chunk, from the legacy world-gen
 * feature every biome carries, with Forge's per-chunk seeding so generation is reproducible. The world they get is a view of the
 * generation region (its own chunk and the neighbours 1.12 population spilled into). A failing generator is logged (throttled) and
 * the others still run. Legacy y=0..255 maps to the same modern heights; the deep layer below y=0 gets nothing. In ordinary dimensions
 * each generator is a placed feature of its own ({@link org.kylepitcock.legacyconnector.core.worldgen.LegacyGenerators}, run by
 * {@link #generateOne}); the catch-all feature posts the populate terrain events and runs the generators without one.
 */
public final class WorldGenBridge1122 {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/WorldGen");
    private static final AtomicInteger FAILURES = new AtomicInteger();
    private static final java.util.Map<IWorldGenerator, java.util.concurrent.locks.ReentrantLock> LOCKS =
            java.util.Collections.synchronizedMap(new java.util.IdentityHashMap<>());
    private static boolean hooked;

    /** -Dlegacyconnector.genTiming=true: logs the time each legacy generator takes per chunk (a line every 20 s while chunks generate). */
    private static final boolean TIMING = Flags.GEN_TIMING.on();
    private static final java.util.Map<String, long[]> TIMES = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.concurrent.atomic.AtomicLong LAST_LOG = new java.util.concurrent.atomic.AtomicLong(System.nanoTime());

    private WorldGenBridge1122() {}

    public static boolean timing() {
        return TIMING;
    }

    /** Adds one call to the totals: {count, total ns, max ns}. */
    public static void time(String what, long nanos) {
        long[] t = TIMES.computeIfAbsent(what, k -> new long[3]);
        synchronized (t) {
            t[0]++;
            t[1] += nanos;
            t[2] = Math.max(t[2], nanos);
        }
        long now = System.nanoTime();
        long last = LAST_LOG.get();
        if (now - last > 20_000_000_000L && LAST_LOG.compareAndSet(last, now)) logTimes();
    }

    private static void logTimes() {
        StringBuilder sb = new StringBuilder();
        TIMES.entrySet().stream().sorted((a, b) -> Long.compare(b.getValue()[1], a.getValue()[1])).limit(10).forEach(e -> {
            long[] t = e.getValue();
            synchronized (t) {
                sb.append(String.format("%n  %-70s %6d chunks, avg %7.2f ms, max %8.2f ms, total %8.1f ms", e.getKey(), t[0], t[1] / 1e6 / t[0], t[2] / 1e6, t[1] / 1e6));
            }
        });
        LOG.info("1.12.2 world generator timing (slowest by total time):{}", sb);
    }

    public static synchronized void hook() {
        if (hooked) return;
        hooked = true;
        if (TIMING) Runtime.getRuntime().addShutdownHook(new Thread(WorldGenBridge1122::logTimes));
        LegacyWorldGenFeature.addDecorator((level, chunkX, chunkZ, seed) -> decorate(level, chunkX, chunkZ, seed, false));
        org.kylepitcock.legacyconnector.core.worldgen.LegacyGenerators.addObservableSource(WorldGenBridge1122::features);
    }

    /** The generators in GameRegistry order (weight, then registration), each run as a feature of its own. */
    private static List<org.kylepitcock.legacyconnector.core.worldgen.LegacyGenerators.Generator> features() {
        List<org.kylepitcock.legacyconnector.core.worldgen.LegacyGenerators.Generator> out = new java.util.ArrayList<>();
        for (IWorldGenerator g : legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry.GameRegistry.mcc$worldGenerators()) {
            boolean shiftedPass = org.kylepitcock.legacyconnector.compat.DeepGenerationPolicy.permitsShiftedPass(g);
            // The feature already owns this mod id; reuse it during every chunk invocation.
            String modId = modIdOf(g);
            out.add(new org.kylepitcock.legacyconnector.core.worldgen.LegacyGenerators.Generator(g, modId,
                    (level, chunkX, chunkZ) -> generateOne(level, chunkX, chunkZ, g, modId),
                    shiftedPass ? (level, chunkX, chunkZ, bottomY) -> generateShifted(level, chunkX, chunkZ, g, bottomY) : null));
        }
        return out;
    }

    private static volatile java.util.Set<String> shiftedMods;

    /**
     * Whether a mod has a generator that runs the shifted pass (its legacy y=0 sits at the dimension's floor). What such a mod computes about where
     * its ores are (CustomOreGen's debug wireframes) is in legacy y, so a client that draws it moves it down by the floor.
     */
    public static boolean hasShiftedGenerator(String modId) {
        var set = shiftedMods;
        if (set == null) {
            set = new java.util.HashSet<>();
            for (IWorldGenerator g : legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry.GameRegistry.mcc$worldGenerators()) {
                String id = modIdOf(g);
                if (id != null && org.kylepitcock.legacyconnector.compat.DeepGenerationPolicy.permitsShiftedPass(g)
                        && org.kylepitcock.legacyconnector.core.LegacyConfig.deepLayerMode(id, g.getClass().getName())
                        == org.kylepitcock.legacyconnector.core.LegacyConfig.DeepMode.SHIFTED) set.add(id);
            }
            shiftedMods = set;
        }
        return set.contains(modId);
    }

    /** The legacy mod whose jar (module) a generator's class is in, or null. */
    private static String modIdOf(IWorldGenerator generator) {
        try {
            Class<?> type = generator.getClass();
            for (var c : legacyconnector.v1_12_2.net.minecraftforge.fml.common.Loader.instance().getActiveModList()) {
                Object mod = c.getMod();
                if (mod == null) continue;
                Class<?> modType = mod.getClass();
                if (type.getModule().isNamed() ? modType.getModule() == type.getModule() : modType.getClassLoader() == type.getClassLoader()) return c.getModId();
            }
        } catch (RuntimeException | LinkageError ignored) {
            // no id: the feature gets the layer's namespace
        }
        return null;
    }

    /**
     * Runs one generator for one chunk of an ordinary dimension, as {@link #decorate} would: Forge's chunk seed, the mod's lock, a view
     * of the generation region. A failure is logged (throttled) and swallowed.
     */
    private static void generateOne(WorldGenLevel level, int chunkX, int chunkZ, IWorldGenerator g, String modId) {
        World world = WorldBridge1122.wrap(level);
        legacyconnector.v1_12_2.net.minecraft.world.chunk.Chunk.mcc$beginPopulating(chunkX, chunkZ);
        // a generator with a shifted pass leaves its ores to it (the normal pass refuses ore writes)
        boolean shifted = level.getMinBuildHeight() < 0 && org.kylepitcock.legacyconnector.compat.DeepGenerationPolicy.permitsShiftedPass(g)
                && org.kylepitcock.legacyconnector.core.LegacyConfig.deepLayerMode(modId, g.getClass().getName())
                == org.kylepitcock.legacyconnector.core.LegacyConfig.DeepMode.SHIFTED;
        if (shifted) World.mcc$setRefuseOres(true);
        try {
            // what the generator builds in place is recorded as a locatable structure, and a call that builds into a modern structure is undone
            org.kylepitcock.legacyconnector.core.worldgen.InPlaceStructureGuard.run(level, g,
                    () -> runOne(world, chunkX, chunkZ, g, new Random(chunkSeed(level.getSeed(), chunkX, chunkZ)), world.getChunkProvider()));
        } finally {
            if (shifted) World.mcc$setRefuseOres(false);
            legacyconnector.v1_12_2.net.minecraft.world.chunk.Chunk.mcc$endPopulating();
            WorldBridge1122.mcc$releaseRegion();
        }
    }

    /**
     * The shifted pass of one generator ({@code deepLayer.mode = shifted}): the same run with the same seed as the normal pass, but with
     * legacy y=0 at {@code bottomY}, keeping only its ore writes. So the mod's ores come out as in 1.12, moved down by the difference of
     * the world bottoms, in whole veins.
     */
    private static void generateShifted(WorldGenLevel level, int chunkX, int chunkZ, IWorldGenerator g, int bottomY) {
        World world = WorldBridge1122.wrap(level);
        legacyconnector.v1_12_2.net.minecraft.world.chunk.Chunk.mcc$beginPopulating(chunkX, chunkZ);
        World.mcc$enterShifted(bottomY);
        try {
            runOne(world, chunkX, chunkZ, g, new Random(chunkSeed(level.getSeed(), chunkX, chunkZ)), world.getChunkProvider());
        } finally {
            World.mcc$leaveShifted();
            legacyconnector.v1_12_2.net.minecraft.world.chunk.Chunk.mcc$endPopulating();
            WorldBridge1122.mcc$releaseRegion();
        }
    }

    /** Forge's per-chunk seed ({@code GameRegistry.generateWorld}): every generator starts from it. */
    private static long chunkSeed(long worldSeed, int chunkX, int chunkZ) {
        Random fmlRandom = new Random(worldSeed);
        long xSeed = fmlRandom.nextLong() >> 2 + 1L;
        long zSeed = fmlRandom.nextLong() >> 2 + 1L;
        return (xSeed * chunkX + zSeed * chunkZ) ^ worldSeed;
    }

    private static void runOne(World world, int chunkX, int chunkZ, IWorldGenerator g, Random fmlRandom,
            legacyconnector.v1_12_2.net.minecraft.world.chunk.IChunkProvider provider) {
        var lock = LOCKS.computeIfAbsent(g, org.kylepitcock.legacyconnector.core.LegacyModLocks::of);
        try {
            // 1.12 decorated one chunk at a time on the server thread; a mod's generators keep state in plain fields
            long g0 = TIMING ? System.nanoTime() : 0;
            org.kylepitcock.legacyconnector.core.LegacyModLocks.generation(lock, () -> {
                boolean previousScope = org.kylepitcock.legacyconnector.compat.WorldGenerationScope.enter(g);
                try {
                    g.generate(fmlRandom, chunkX, chunkZ, world, GeneratorProviders1122.forWorld(world, DUMMY), provider);
                } finally {
                    org.kylepitcock.legacyconnector.compat.WorldGenerationScope.leave(previousScope);
                }
            });
            if (TIMING) time(g.getClass().getName(), System.nanoTime() - g0);
        } catch (RuntimeException | LinkageError e) {
            int n = FAILURES.incrementAndGet();
            if (n <= 3 || n % 500 == 0) {
                LOG.error("1.12.2 world generator {} failed in chunk {},{} ({} failures so far)", g.getClass().getName(), chunkX, chunkZ, n, e);
            }
        }
    }

    /** The mods' IWorldGenerators for a chunk of a mod dimension (1.12 ran them in every dimension after the provider's populate). */
    public static void decorateModDimension(WorldGenLevel level, int chunkX, int chunkZ) {
        decorate(level, chunkX, chunkZ, level.getSeed(), true);
    }

    private static void decorate(WorldGenLevel level, int chunkX, int chunkZ, long worldSeed, boolean modDimension) {
        List<IWorldGenerator> gens = legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry.GameRegistry.mcc$worldGenerators();
        // in ordinary dimensions the generators with a placed feature of their own run from it (after this one, in legacy order)
        if (!modDimension) gens.removeIf(g -> org.kylepitcock.legacyconnector.core.worldgen.LegacyGenerators.covered(level, g));
        boolean events = TerrainEvents1122.wanted();
        if (gens.isEmpty() && !events) return;
        World world = WorldBridge1122.wrap(level);
        legacyconnector.v1_12_2.net.minecraft.world.chunk.Chunk.mcc$beginPopulating(chunkX, chunkZ);
        try {
            // 1.12 populated the chunk (with its terrain events) before GameRegistry ran the mods' generators
            long t0 = TIMING ? System.nanoTime() : 0;
            if (events) TerrainEvents1122.populate(world, worldSeed, chunkX, chunkZ, GeneratorProviders1122.forWorld(world, DUMMY));
            if (TIMING) time("terrain events (populate)", System.nanoTime() - t0);
            Random fmlRandom = new Random(worldSeed);
            long chunkSeed = chunkSeed(worldSeed, chunkX, chunkZ);
            var provider = world.getChunkProvider();
            for (IWorldGenerator g : gens) {
                fmlRandom.setSeed(chunkSeed);
                runOne(world, chunkX, chunkZ, g, fmlRandom, provider);
            }
        } finally {
            legacyconnector.v1_12_2.net.minecraft.world.chunk.Chunk.mcc$endPopulating();
            WorldBridge1122.mcc$releaseRegion();
        }
    }

    /** The chunk generator legacy generators are handed: the modern game generates, so it offers nothing of its own. */
    private static final IChunkGenerator DUMMY = new IChunkGenerator() {
        @Override
        public Chunk generateChunk(int x, int z) {
            return null;
        }

        @Override
        public void populate(int x, int z) {
        }

        @Override
        public boolean generateStructures(Chunk chunkIn, int x, int z) {
            return false;
        }

        @Override
        public List<legacyconnector.v1_12_2.net.minecraft.world.biome.Biome.SpawnListEntry> getPossibleCreatures(EnumCreatureType creatureType, BlockPos pos) {
            return new java.util.ArrayList<>();
        }

        @Override
        public BlockPos getNearestStructurePos(World worldIn, String structureName, BlockPos position, boolean findUnexplored) {
            return null;
        }

        @Override
        public void recreateStructures(Chunk chunkIn, int x, int z) {
        }

        @Override
        public boolean isInsideStructure(World worldIn, String structureName, BlockPos pos) {
            return false;
        }
    };
}
