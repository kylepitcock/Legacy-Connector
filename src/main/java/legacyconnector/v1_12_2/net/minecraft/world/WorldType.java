package legacyconnector.v1_12_2.net.minecraft.world;

/**
 * A 1.12.2 world type (generator preset). The vanilla ones keep their ids and names; mods' types take the next free id as Forge
 * did ({@code new WorldType(name)}). The modern world reports the type it was created with through {@link #mcc$of}.
 */
public class WorldType {
    public static WorldType[] WORLD_TYPES = new WorldType[16];

    public static final WorldType DEFAULT = new WorldType(0, "default", 1).setVersioned();
    public static final WorldType FLAT = new WorldType(1, "flat");
    public static final WorldType LARGE_BIOMES = new WorldType(2, "largeBiomes");
    public static final WorldType AMPLIFIED = new WorldType(3, "amplified").enableInfoNotice();
    public static final WorldType CUSTOMIZED = new WorldType(4, "customized");
    public static final WorldType DEBUG_ALL_BLOCK_STATES = new WorldType(5, "debug_all_block_states");
    public static final WorldType DEFAULT_1_1 = new WorldType(8, "default_1_1", 0).setCanBeCreated(false);

    private final int id;
    private final String name;
    private final int version;
    private boolean canBeCreated = true;
    private boolean versioned;
    private boolean hasInfoNotice;
    /** Modern id of the legacy mod that registered this world type (null for the vanilla types, even when this class loads while a mod initialises). */
    public final String mcc$owner;

    /** Forge: a mod's world type, at the next free id. */
    public WorldType(String name) {
        this(getNextID(), name, 0, mcc$activeMod());
    }

    private WorldType(int id, String name) {
        this(id, name, 0);
    }

    private WorldType(int id, String name, int version) {
        this(id, name, version, null);
    }

    private static String mcc$activeMod() {
        var owner = org.kylepitcock.legacyconnector.v1_12_2.LegacyModContainer1122.active();
        return owner == null ? "legacyconnector" : owner.record().modernId;
    }

    /** Id of the world preset generated for a mod's world type. */
    public net.minecraft.resources.ResourceLocation mcc$presetId() {
        return org.kylepitcock.legacyconnector.core.worldgen.LegacyWorldPresetPack.presetId(mcc$owner, name);
    }

    private WorldType(int id, String name, int version, String owner) {
        this.mcc$owner = owner;
        this.name = name;
        this.version = version;
        this.id = id;
        synchronized (WorldType.class) {
            if (id >= WORLD_TYPES.length) WORLD_TYPES = java.util.Arrays.copyOf(WORLD_TYPES, Math.max(id + 1, WORLD_TYPES.length + 16));
            WORLD_TYPES[id] = this;
        }
    }

    private static synchronized int getNextID() {
        for (int x = 0; x < WORLD_TYPES.length; x++) {
            if (WORLD_TYPES[x] == null) return x;
        }
        int old = WORLD_TYPES.length;
        WORLD_TYPES = java.util.Arrays.copyOf(WORLD_TYPES, old + 16);
        return old;
    }

    public String getName() {
        return name;
    }

    public String getTranslationKey() {
        return "generator." + name;
    }

    public String getInfoTranslationKey() {
        return getTranslationKey() + ".info";
    }

    public int getVersion() {
        return version;
    }

    public WorldType getWorldTypeForGeneratorVersion(int version) {
        return this == DEFAULT && version == 0 ? DEFAULT_1_1 : this;
    }

    private WorldType setCanBeCreated(boolean enable) {
        this.canBeCreated = enable;
        return this;
    }

    public boolean canBeCreated() {
        return canBeCreated;
    }

    private WorldType setVersioned() {
        this.versioned = true;
        return this;
    }

    public boolean isVersioned() {
        return versioned;
    }

    public static WorldType byName(String type) {
        for (WorldType t : WORLD_TYPES) {
            if (t != null && t.name.equalsIgnoreCase(type)) return t;
        }
        return null;
    }

    public int getId() {
        return id;
    }

    public boolean hasInfoNotice() {
        return hasInfoNotice;
    }

    public WorldType enableInfoNotice() {
        this.hasInfoNotice = true;
        return this;
    }

    // Forge hooks with plain types (the ones naming generator classes are left to the mod's own overrides)

    public int getMinimumSpawnHeight(World world) {
        return this == FLAT ? 4 : world.getSeaLevel() + 1;
    }

    public double getHorizon(World world) {
        return this == FLAT ? 0.0D : 63.0D;
    }

    public double voidFadeMagnitude() {
        return this == FLAT ? 1.0D : 0.03125D;
    }

    public boolean handleSlimeSpawnReduction(java.util.Random random, World world) {
        return this == FLAT && random.nextInt(4) != 1;
    }

    public void onGUICreateWorldPress() {
    }

    public float getCloudHeight() {
        return 128.0F;
    }

    /** The create-world screen's "customize" button of a customizable type; the base type has no customisation screen of its own. */
    public void onCustomizeButton(legacyconnector.v1_12_2.net.minecraft.client.Minecraft mc, legacyconnector.v1_12_2.net.minecraft.client.gui.GuiCreateWorld guiCreateWorld) {
    }

    public boolean isCustomizable() {
        return this == FLAT || this == CUSTOMIZED;
    }

    public boolean hasVoidParticles(boolean flag) {
        return this != FLAT && !flag;
    }

    /** The type a modern level was generated with: flat and debug worlds are recognised from their chunk generator. */
    public static WorldType mcc$of(net.minecraft.world.level.LevelAccessor level) {
        net.minecraft.world.level.Level full = level instanceof net.minecraft.world.level.Level l ? l
                : level instanceof net.minecraft.world.level.WorldGenLevel g ? g.getLevel() : null;
        if (full == null) return DEFAULT;
        if (full.isDebug()) return DEBUG_ALL_BLOCK_STATES;
        if (full instanceof net.minecraft.server.level.ServerLevel s
                && s.getChunkSource().getGenerator() instanceof net.minecraft.world.level.levelgen.FlatLevelSource) return FLAT;
        // a world created with a mod's world type: the overworld's noise settings are the type's preset (LegacyWorldPresetPack)
        if (full instanceof net.minecraft.server.level.ServerLevel s) {
            var overworld = s.getServer().overworld();
            if (overworld == null && s.dimension() == net.minecraft.world.level.Level.OVERWORLD) overworld = s; // the overworld's own Load event: the server has not registered it yet
            WorldType own = overworld == null ? null : mcc$ofSettings(overworld.getChunkSource().getGenerator());
            if (own != null) return own;
        }
        return DEFAULT;
    }

    private static volatile java.util.Map<net.minecraft.resources.ResourceLocation, WorldType> byPreset;
    private static volatile int byPresetCount = -1;

    /** The mod world type whose preset the generator was created from (its noise settings), or null. */
    public static WorldType mcc$ofSettings(net.minecraft.world.level.chunk.ChunkGenerator generator) {
        if (generator instanceof org.kylepitcock.legacyconnector.v1_12_2.dimension.LegacyChunkGenerator1122 hosted) {
            // the mod's own generator hosts the overworld of its type (LegacyWorldPresets1122)
            String name = hosted.mcc$worldType();
            if (name.isEmpty()) return null;
            for (WorldType t : WORLD_TYPES) if (t != null && t.mcc$owner != null && name.equals(t.name)) return t;
            return null;
        }
        if (!(generator instanceof net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator noise)) return null;
        var key = noise.generatorSettings().unwrapKey();
        if (key.isEmpty()) return null;
        if ("minecraft".equals(key.get().location().getNamespace())) {
            // 1.12's amplified and large biomes types are noise settings of the same name here
            return switch (key.get().location().getPath()) {
                case "amplified" -> AMPLIFIED;
                case "large_biomes" -> LARGE_BIOMES;
                default -> null;
            };
        }
        var map = byPreset;
        int count = countMod();
        if (map == null || byPresetCount != count) {
            map = new java.util.HashMap<>();
            for (WorldType t : WORLD_TYPES) if (t != null && t.mcc$owner != null) map.putIfAbsent(t.mcc$presetId(), t);
            byPreset = map;
            byPresetCount = count;
        }
        return map.get(key.get().location());
    }

    private static int countMod() {
        int n = 0;
        for (WorldType t : WORLD_TYPES) if (t != null && t.mcc$owner != null) n++;
        return n;
    }

    @Override
    public String toString() {
        return name;
    }

    /** Forge: the layer turning climate codes into biomes (vanilla's GenLayerBiome; mod world types override it). */
    public legacyconnector.v1_12_2.net.minecraft.world.gen.layer.GenLayer getBiomeLayer(long worldSeed, legacyconnector.v1_12_2.net.minecraft.world.gen.layer.GenLayer parentLayer,
            legacyconnector.v1_12_2.net.minecraft.world.gen.ChunkGeneratorSettings chunkSettings) {
        var biome = new legacyconnector.v1_12_2.net.minecraft.world.gen.layer.GenLayerBiome(200L, parentLayer, this, chunkSettings);
        var zoomed = legacyconnector.v1_12_2.net.minecraft.world.gen.layer.GenLayerZoom.magnify(1000L, biome, 2);
        return new legacyconnector.v1_12_2.net.minecraft.world.gen.layer.GenLayerBiomeEdge(1000L, zoomed);
    }

    /** Forge: how far from the spawn point players appear (the spawnRadius game rule). */
    public int getSpawnFuzz(WorldServer world, legacyconnector.v1_12_2.net.minecraft.server.MinecraftServer server) {
        var level = world == null ? null : world.mcc$level();
        return level == null ? 10 : Math.max(0, level.getGameRules().getInt(net.minecraft.world.level.GameRules.RULE_SPAWN_RADIUS));
    }

    /** Forge: the biome provider of a world of this type (layer-based for the vanilla types, flat worlds one biome). */
    public legacyconnector.v1_12_2.net.minecraft.world.biome.BiomeProvider getBiomeProvider(World world) {
        if (this == FLAT) return new legacyconnector.v1_12_2.net.minecraft.world.biome.BiomeProviderSingle(legacyconnector.v1_12_2.net.minecraft.init.Biomes.PLAINS);
        return world == null ? null : world.getBiomeProvider();
    }

    /** Forge: the chunk generator of a world of this type; the modern game generates vanilla worlds, so there is none of its own. */
    public legacyconnector.v1_12_2.net.minecraft.world.gen.IChunkGenerator getChunkGenerator(World world, String generatorOptions) {
        return null;
    }
}
