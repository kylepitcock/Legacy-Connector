package org.kylepitcock.legacyconnector.v1_7_10.dimension;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.world.World;
import legacyconnector.v1_7_10.net.minecraft.world.chunk.Chunk;
import legacyconnector.v1_7_10.net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.BlockBridge;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.WorldGenBridge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Chunk generator of a mod dimension: runs the legacy {@code IChunkProvider} of the mod's world provider. Terrain
 * comes from {@code provideChunk} (block and metadata arrays copied into the chunk); structures, trees and ores
 * from {@code populate}, run against the generation region.
 */
public class LegacyChunkGenerator extends ChunkGenerator {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Dimensions");
    public static final MapCodec<LegacyChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.fieldOf("dimension").forGetter(g -> g.dimension),
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.biomeSource),
            Codec.STRING.optionalFieldOf("world_type", "").forGetter(g -> g.worldType)).apply(i, LegacyChunkGenerator::new));

    private final int dimension;
    /** Name of the legacy world type this generator is the overworld of ("" for a mod dimension; then {@code dimension} is its id, else 0). */
    private final String worldType;
    private volatile IChunkProvider legacy;
    private boolean failed;

    public LegacyChunkGenerator(int dimension, BiomeSource biomeSource) {
        this(dimension, biomeSource, "");
    }

    public LegacyChunkGenerator(int dimension, BiomeSource biomeSource, String worldType) {
        super(biomeSource);
        this.dimension = dimension;
        this.worldType = worldType;
    }

    /**
     * Whether a chunk of a legacy-generated level is in memory with its legacy terrain, full or not. 1.7.10 had no unfinished
     * chunks: once {@code provideChunk} ran, the chunk existed and was saved with the mods' data (LOTR keeps per-chunk biome
     * variants it drops for chunks that do not exist).
     */
    public static boolean generatedInMemory(net.minecraft.world.level.Level level, int chunkX, int chunkZ) {
        if (!(level instanceof net.minecraft.server.level.ServerLevel server) || !isLegacy(server)) return false;
        var holder = server.getChunkSource().chunkMap.getVisibleChunkIfPresent(net.minecraft.world.level.ChunkPos.asLong(chunkX, chunkZ));
        return holder != null && holder.getChunkIfPresentUnchecked(net.minecraft.world.level.chunk.status.ChunkStatus.NOISE) != null;
    }

    /** Whether a level's terrain comes from a legacy chunk provider. */
    public static boolean isLegacy(net.minecraft.server.level.ServerLevel level) {
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        return generator instanceof LegacyChunkGenerator || generator instanceof LegacyEndChunkGenerator;
    }

    /** The mod's chunk provider if it has been created, else null. */
    public IChunkProvider mcc$provider() {
        return legacy;
    }

    /** The legacy world type of a world preset whose overworld this generates ("" for a mod dimension). */
    public String mcc$worldType() {
        return worldType;
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    /** The mod's chunk provider (created once, from the provider of the dimension's level). */
    private synchronized IChunkProvider legacy() {
        if (legacy == null && !failed) {
            var provider = LegacyDimensions.provider(dimension);
            if (provider != null) {
                try {
                    legacy = provider.createChunkGenerator();
                    if (legacy == null) {
                        LOG.warn("The world provider of dimension {} has no chunk generator", dimension);
                        failed = true;
                    } else if (provider.worldObj != null && provider.worldObj.getChunkProvider()
                            instanceof legacyconnector.v1_7_10.net.minecraft.world.gen.ChunkProviderServer server && server.currentChunkProvider == null) {
                        // 1.7.10's ChunkProviderServer holds the generator: mods read WorldServer.theChunkProviderServer.currentChunkProvider
                        // and cast it to theirs (The Betweenlands' DecorationHelper: null here, every chunk's decoration threw).
                        server.currentChunkProvider = legacy;
                    }
                } catch (RuntimeException | LinkageError e) {
                    LOG.error("The chunk generator of dimension {} could not be created", dimension, e);
                    failed = true;
                }
            }
        }
        return legacy;
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState random, StructureManager structures, ChunkAccess chunk) {
        return CompletableFuture.supplyAsync(() -> fill(chunk, false), Util.backgroundExecutor());
    }

    /**
     * The legacy {@code provideChunk} of one chunk, copied into the modern chunk. {@code additive}: only into air (the legacy
     * terrain is added to terrain something else generated, see {@link LegacyEndChunkGenerator}).
     */
    ChunkAccess fill(ChunkAccess chunk, boolean additive) {
        IChunkProvider provider = legacy();
        if (provider == null) {
            diagnose("has no legacy chunk provider (generator creation failed or the world provider is missing): empty chunks");
            return chunk;
        }
        int cx = chunk.getPos().x, cz = chunk.getPos().z;
        Chunk generated;
        try {
            synchronized (LegacyGeneration.LOCK) {
                synchronized (provider) {
                    synchronized (biomeLock(provider)) {
                        Chunk.mcc$beginDetached();
                        try {
                            generated = provider.provideChunk(cx, cz);
                        } finally {
                            Chunk.mcc$endDetached();
                        }
                    }
                }
            }
        } catch (RuntimeException | LinkageError e) {
            LOG.error("Dimension {} failed to generate chunk {},{}", dimension, cx, cz, e);
            return chunk;
        }
        if (generated == null || !generated.mcc$hasArrays()) {
            diagnose(generated == null ? "provideChunk returned null: empty chunks"
                    : "provideChunk returned a chunk that has no block arrays (built from " + generated.getClass().getName() + "): empty chunks");
            return chunk;
        }
        Block[] blocks = generated.mcc$blocks();
        byte[] meta = generated.mcc$meta();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int height = generated.mcc$arrayHeight();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int column = (x * 16 + z) * height;
                for (int y = 0; y < height && y < 256; y++) {
                    Block block = blocks[column | y];
                    if (block == null) continue;
                    BlockState state = BlockBridge.toModern(block, meta[column | y] & 15);
                    if (state.isAir()) continue;
                    pos.set((cx << 4) + x, y, (cz << 4) + z);
                    if (additive && !chunk.getBlockState(pos).isAir()) continue;
                    chunk.setBlockState(pos, state, false);
                }
                if (!additive && !worldType.isEmpty()) fillBelowLegacyFloor(chunk, (cx << 4) + x, (cz << 4) + z, pos);
            }
        }
        return chunk;
    }

    /**
     * The overworld of a legacy world type is 256 blocks high from legacy y=0, while the 1.21.1 overworld reaches down to -64: below a column whose legacy
     * floor (bedrock at y=0) is solid the deep part is filled with deepslate and a bedrock floor, as the modern overworld has, so nothing falls into a void.
     */
    private static void fillBelowLegacyFloor(ChunkAccess chunk, int worldX, int worldZ, BlockPos.MutableBlockPos pos) {
        int min = chunk.getMinBuildHeight();
        if (min >= 0 || chunk.getBlockState(pos.set(worldX, 0, worldZ)).isAir()) return;
        BlockState deep = net.minecraft.world.level.block.Blocks.DEEPSLATE.defaultBlockState();
        for (int y = -1; y > min; y--) chunk.setBlockState(pos.set(worldX, y, worldZ), deep, false);
        chunk.setBlockState(pos.set(worldX, min, worldZ), net.minecraft.world.level.block.Blocks.BEDROCK.defaultBlockState(), false);
    }

    private volatile boolean diagnosed;

    /** One line per dimension, never per chunk. */
    private void diagnose(String what) {
        if (diagnosed) return;
        diagnosed = true;
        LOG.warn("Dimension {} {}", dimension, what);
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
        populate(level, chunk, true);
    }

    /** The legacy {@code populate} of one chunk, then (unless a vanilla feature runs them in this dimension) the mods' world generators. */
    void populate(WorldGenLevel level, ChunkAccess chunk, boolean worldGenerators) {
        IChunkProvider provider = legacy();
        LevelAccessor previous = World.mcc$enterRegion(level);
        try {
            boolean intercepted = false;
            if (provider != null) {
                try {
                    synchronized (LegacyGeneration.LOCK) {
                        synchronized (provider) {
                            synchronized (biomeLock(provider)) {
                                provider.populate(provider, chunk.getPos().x, chunk.getPos().z);
                                intercepted = intercept(chunk.getPos().x, chunk.getPos().z, provider);
                            }
                        }
                    }
                } catch (RuntimeException | LinkageError e) {
                    LOG.error("Dimension {} failed to populate chunk {}", dimension, chunk.getPos(), e);
                }
            }
            // Chunk.populateChunk ran the mods' IWorldGenerators right after the provider's populate, in every dimension
            // (Thaumcraft's Outer Lands maze, ores and structures other mods add to a mod's dimension).
            if (!intercepted && worldGenerators) WorldGenBridge.decorateModDimension(level, chunk.getPos().x, chunk.getPos().z, provider);
        } finally {
            World.mcc$leaveRegion(previous);
        }
    }

    /**
     * Code that coremods patched into {@code ChunkProviderServer.populate} around the IWorldGenerator pass (the call to
     * {@code GameRegistry.generateWorld}), run here at the same point: after the provider's populate, with the dimension's
     * world (its writes reach the generation region, see {@code World.mcc$enterRegion}). Returning true skips the pass, as a
     * cancelled hook did.
     */
    public interface PopulationInterceptor {
        boolean intercept(World world, int chunkX, int chunkZ, IChunkProvider generator);
    }

    private static final List<PopulationInterceptor> INTERCEPTORS = new java.util.concurrent.CopyOnWriteArrayList<>();

    public static void addPopulationInterceptor(PopulationInterceptor interceptor) {
        INTERCEPTORS.add(interceptor);
    }

    private boolean intercept(int chunkX, int chunkZ, IChunkProvider provider) {
        if (INTERCEPTORS.isEmpty()) return false;
        var wp = LegacyDimensions.provider(dimension);
        World world = wp == null ? null : wp.worldObj;
        if (world == null) return false;
        boolean skip = false;
        for (PopulationInterceptor i : INTERCEPTORS) {
            try {
                skip |= i.intercept(world, chunkX, chunkZ, provider);
            } catch (RuntimeException | LinkageError e) {
                LOG.error("Population hook {} failed in dimension {} at chunk {},{}", i, dimension, chunkX, chunkZ, e);
            }
        }
        return skip;
    }

    /** The chunk manager's own monitor, held inside {@link LegacyGeneration#LOCK} (mods synchronize on it too). */
    private Object biomeLock(IChunkProvider provider) {
        var wp = LegacyDimensions.provider(dimension);
        return wp != null && wp.worldChunkMgr != null ? wp.worldChunkMgr : provider;
    }

    @Override
    public void applyCarvers(WorldGenRegion region, long seed, RandomState random, BiomeManager biomes, StructureManager structures,
            ChunkAccess chunk, GenerationStep.Carving step) {
    }

    @Override
    public void buildSurface(WorldGenRegion region, StructureManager structures, RandomState random, ChunkAccess chunk) {
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion region) {
    }

    @Override
    public int getGenDepth() {
        return 256;
    }

    @Override
    public int getSeaLevel() {
        return 63;
    }

    @Override
    public int getMinY() {
        return 0;
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        return 64;
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        return new NoiseColumn(level.getMinBuildHeight(), new BlockState[0]);
    }

    @Override
    public void addDebugScreenInfo(List<String> info, RandomState random, BlockPos pos) {
        info.add("Legacy dimension " + dimension);
    }
}
