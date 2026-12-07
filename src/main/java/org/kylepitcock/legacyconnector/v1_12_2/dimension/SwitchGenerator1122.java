package org.kylepitcock.legacyconnector.v1_12_2.dimension;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * Overworld of a 1.12.2 world type that has no generator of its own but whose mod swaps dimension 0's world provider for its own while the server
 * starts (Topography: {@code DimensionManager.unregisterDimension(0)} + {@code registerDimension(0, ...)} with a void provider; SkyFactory 4 worlds).
 * The world preset is read before that happens, so this generator is the vanilla noise one until the dimension table names a mod provider for
 * dimension 0 ({@link #replacesTerrain()}), and from then on hosts that provider's {@code createChunkGenerator()} exactly as {@link LegacyChunkGenerator1122} does
 * for a type with its own generator. The vanilla noise settings stay the {@code RandomState}'s, so the vanilla behaviour is untouched when no mod replaced it.
 */
public class SwitchGenerator1122 extends NoiseBasedChunkGenerator {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/WorldTypes");

    public static final MapCodec<SwitchGenerator1122> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource),
            NoiseGeneratorSettings.CODEC.fieldOf("settings").forGetter(NoiseBasedChunkGenerator::generatorSettings),
            Codec.STRING.optionalFieldOf("world_type", "").forGetter(g -> g.worldType)).apply(i, SwitchGenerator1122::new));

    private final String worldType;
    private volatile LegacyChunkGenerator1122 legacy;

    public SwitchGenerator1122(BiomeSource biomeSource, Holder<NoiseGeneratorSettings> settings, String worldType) {
        super(biomeSource, settings);
        this.worldType = worldType;
    }

    /** Whether the provider class brings terrain of its own (many mods swap the overworld's provider only for its sky or weather). */
    private static final ClassValue<Boolean> OWN_TERRAIN = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            try {
                return !type.getMethod("createChunkGenerator").getDeclaringClass().getName().startsWith("legacyconnector.");
            } catch (ReflectiveOperationException | LinkageError e) {
                return false;
            }
        }
    };

    private static Class<?> providerOfOverworld() {
        try {
            var type = legacyconnector.v1_12_2.net.minecraftforge.common.DimensionManager.getProviderType(0);
            return type == null ? null : type.mcc$providerClass();
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    /**
     * True while a mod's world provider is registered for dimension 0. Not remembered: the mod puts the vanilla type back when the next world of
     * the session does not use it (Topography).
     */
    public static boolean replaced() {
        return providerOfOverworld() != null;
    }

    /** {@link #replaced()}, with a provider that makes its own chunk generator. */
    public static boolean replacesTerrain() {
        Class<?> provider = providerOfOverworld();
        return provider != null && OWN_TERRAIN.get(provider);
    }

    /**
     * The overworld's generator as the level is built: 1.12 asked dimension 0's provider whatever world type the world had, so a provider with its
     * own terrain hosts it for any preset (the default type, a world made by an earlier build), not only for the presets that name this class.
     */
    public static ChunkGenerator forOverworld(ChunkGenerator original, RegistryAccess registries) {
        if (original instanceof SwitchGenerator1122 || original instanceof LegacyChunkGenerator1122 || !replacesTerrain()) return original;
        var biomes = registries.registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
        List<Holder<net.minecraft.world.level.biome.Biome>> listed = new java.util.ArrayList<>();
        for (String id : Dimensions1122.providerBiomeIds()) {
            biomes.getHolder(net.minecraft.resources.ResourceLocation.parse(id)).ifPresent(listed::add);
        }
        var source = new LegacyBiomeSource1122(0, net.minecraft.core.HolderSet.direct(listed));
        var type = legacyconnector.v1_12_2.net.minecraft.world.WorldType.mcc$ofSettings(original);
        LOG.info("A mod replaced the world provider of dimension 0: its chunk generator makes the overworld");
        return new LegacyChunkGenerator1122(0, source, type != null ? type.getName() : "default");
    }

    public String mcc$worldType() {
        return worldType;
    }

    /** The generator of the mod's provider (null while the vanilla one is in use). */
    private LegacyChunkGenerator1122 legacy() {
        LegacyChunkGenerator1122 l = legacy;
        if (l == null) {
            if (!replacesTerrain() || !(getBiomeSource() instanceof SwitchBiomeSource1122 source)) return null;
            synchronized (this) {
                if (legacy == null) legacy = new LegacyChunkGenerator1122(0, source, worldType);
                l = legacy;
            }
        }
        return l;
    }

    /** Called when the overworld exists (before WorldEvent.Load), like {@link LegacyChunkGenerator1122#attach}. */
    public void attach(net.minecraft.server.level.ServerLevel level) {
        LegacyChunkGenerator1122 l = legacy();
        if (l != null) l.attachTo(level);
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState random, StructureManager structures, ChunkAccess chunk) {
        LegacyChunkGenerator1122 l = legacy();
        return l != null ? l.fillFromNoise(blender, random, structures, chunk) : super.fillFromNoise(blender, random, structures, chunk);
    }

    @Override
    public void createStructures(RegistryAccess registries, ChunkGeneratorStructureState state, StructureManager structures, ChunkAccess chunk,
            StructureTemplateManager templates) {
        if (legacy() == null) super.createStructures(registries, state, structures, chunk, templates);
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
        LegacyChunkGenerator1122 l = legacy();
        if (l != null) l.applyBiomeDecoration(level, chunk, structures);
        else super.applyBiomeDecoration(level, chunk, structures);
    }

    @Override
    public void applyCarvers(WorldGenRegion region, long seed, RandomState random, BiomeManager biomes, StructureManager structures, ChunkAccess chunk,
            GenerationStep.Carving step) {
        if (legacy() == null) super.applyCarvers(region, seed, random, biomes, structures, chunk, step);
    }

    @Override
    public void buildSurface(WorldGenRegion region, StructureManager structures, RandomState random, ChunkAccess chunk) {
        if (legacy() == null) super.buildSurface(region, structures, random, chunk);
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion region) {
        if (legacy() == null) super.spawnOriginalMobs(region);
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        LegacyChunkGenerator1122 l = legacy();
        return l != null ? l.getBaseHeight(x, z, type, level, random) : super.getBaseHeight(x, z, type, level, random);
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        LegacyChunkGenerator1122 l = legacy();
        return l != null ? l.getBaseColumn(x, z, level, random) : super.getBaseColumn(x, z, level, random);
    }

    @Override
    public void addDebugScreenInfo(List<String> info, RandomState random, BlockPos pos) {
        if (legacy() != null) info.add("Legacy 1.12.2 provider of dimension 0 (" + worldType + ")");
        else super.addDebugScreenInfo(info, random, pos);
    }
}
