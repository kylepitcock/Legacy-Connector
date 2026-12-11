package legacyconnector.v1_12_2.net.minecraft.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import legacyconnector.v1_12_2.net.minecraft.block.Block;
import legacyconnector.v1_12_2.net.minecraft.block.material.Material;
import legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState;
import legacyconnector.v1_12_2.net.minecraft.entity.Entity;
import legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_12_2.net.minecraft.tileentity.TileEntity;
import legacyconnector.v1_12_2.net.minecraft.util.EnumFacing;
import legacyconnector.v1_12_2.net.minecraft.util.SoundCategory;
import legacyconnector.v1_12_2.net.minecraft.util.SoundEvent;
import legacyconnector.v1_12_2.net.minecraft.util.math.AxisAlignedBB;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.util.math.Vec3d;
import legacyconnector.v1_12_2.net.minecraft.world.biome.Biome;
import legacyconnector.v1_12_2.net.minecraft.world.chunk.Chunk;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.SignalGetter;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.EntityBridge1122;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.StatesBridge1122;

/**
 * The 1.12.2 World API as a view over a modern {@link LevelAccessor}: a live {@link Level} during play, or a generation region
 * while legacy world generators run (blocks are then read and written through the region only, and nothing reaches the live
 * level: no neighbour updates, sounds or entity searches). Coordinates are absolute, so legacy code sees the modern height range.
 */
public class World implements IBlockAccess {
    private static final int LOADED_ENTITY_CAPACITY_LIMIT = 16_384;
    private final LevelAccessor access;
    private final Level level;

    public final boolean isRemote;
    /** 1.12's {@code World.advancementManager} (a mod reads it reflectively): the one manager of the server. */
    protected final legacyconnector.v1_12_2.net.minecraft.advancements.AdvancementManager advancementManager =
            legacyconnector.v1_12_2.net.minecraft.advancements.AdvancementManager.INSTANCE;
    /** True while the world looks for a player's spawn point (1.12 sets it around its own search; mods read it to skip work). */
    public boolean findingSpawnPoint;
    public final Random rand = new Random();
    /** 1.12's linear congruential generator state for random block ticks (mods step it: {@code updateLCG * 3 + 1013904223}). */
    protected int updateLCG = new Random().nextInt();
    public final legacyconnector.v1_12_2.net.minecraft.profiler.Profiler profiler = new legacyconnector.v1_12_2.net.minecraft.profiler.Profiler();
    /** Forge: how far an entity's box may reach past its chunk. */
    public static double MAX_ENTITY_RADIUS = 2.0D;
    public boolean captureBlockSnapshots;
    public boolean restoringBlockSnapshots;
    public java.util.ArrayList<Object> capturedBlockSnapshots = new java.util.ArrayList<>();
    public final List<Object> eventListeners = new ArrayList<>();
    public final List<Entity> weatherEffects = new ArrayList<>();

    /** Phantom: redirected to {@link #mcc$get$provider} (created on first use). */
    @Deprecated
    public WorldProvider provider;
    private volatile WorldProvider mcc$provider;
    /** Phantom: redirected to {@link #mcc$get$playerEntities}. */
    @Deprecated
    public List<EntityPlayer> playerEntities;
    /** Phantom: redirected to {@link #mcc$get$loadedEntityList}. */
    @Deprecated
    public List<Entity> loadedEntityList;
    /** 1.12's queue of tile entities added during a tick; the game adds them at once, so it stays empty. */
    protected final List<TileEntity> addedTileEntityList = new ArrayList<>();
    /** Phantom: redirected to {@link #mcc$get$loadedTileEntityList}. */
    @Deprecated
    public List<TileEntity> loadedTileEntityList;
    /** Phantom: redirected to {@link #mcc$get$tickableTileEntities}. */
    @Deprecated
    public List<TileEntity> tickableTileEntities;
    /** Phantom: redirected to {@link #mcc$get$worldInfo}. */
    @Deprecated
    public legacyconnector.v1_12_2.net.minecraft.world.storage.WorldInfo worldInfo;
    /** Phantom: redirected to {@link #mcc$get$saveHandler}. */
    @Deprecated
    public legacyconnector.v1_12_2.net.minecraft.world.storage.ISaveHandler saveHandler;
    /** Phantom: redirected to {@link #mcc$get$chunkProvider}. */
    @Deprecated
    public legacyconnector.v1_12_2.net.minecraft.world.chunk.IChunkProvider chunkProvider;
    /** Phantom: redirected to {@link #mcc$get$mapStorage}. */
    @Deprecated
    public legacyconnector.v1_12_2.net.minecraft.world.storage.MapStorage mapStorage;
    /** Phantom: redirected to {@link #mcc$get$rainingStrength}. */
    @Deprecated
    public float rainingStrength;
    /** Phantom: redirected to {@link #mcc$get$prevRainingStrength}. */
    @Deprecated
    public float prevRainingStrength;
    /** Phantom: redirected to {@link #mcc$get$thunderingStrength}. */
    @Deprecated
    public float thunderingStrength;
    /** Phantom: redirected to {@link #mcc$get$prevThunderingStrength}. */
    @Deprecated
    public float prevThunderingStrength;

    private int seaLevel = 63;
    private int lastLightningBolt;
    private legacyconnector.v1_12_2.net.minecraft.world.gen.ChunkProviderServer mcc$chunkProvider;
    private legacyconnector.v1_12_2.net.minecraft.world.storage.WorldInfo mcc$ownInfo;
    private volatile int mcc$loadedEntityCapacityHint;

    protected World(Level level) {
        this((LevelAccessor) level);
    }

    protected World(LevelAccessor access) {
        this.access = access;
        this.level = acc() instanceof Level l ? l : acc() instanceof WorldGenLevel g ? g.getLevel() : null;
        this.isRemote = acc() != null && acc().isClientSide();
        if (level != null) this.seaLevel = level.getSeaLevel();
    }

    /** A world a mod builds itself (a fake world for rendering or simulation): no level behind it, every query sees empty space. */
    protected World(legacyconnector.v1_12_2.net.minecraft.world.storage.ISaveHandler saveHandler, legacyconnector.v1_12_2.net.minecraft.world.storage.WorldInfo info,
            WorldProvider provider, legacyconnector.v1_12_2.net.minecraft.profiler.Profiler profiler, boolean client) {
        this.access = null;
        this.level = null;
        this.isRemote = client;
        this.mcc$provider = provider;
        this.mcc$ownInfo = info;
    }

    // ------------------------------------------------------------------ the modern level

    /** The full level (also for a generation region's view), or null for a detached world. */
    public Level mcc$level() {
        if (org.kylepitcock.legacyconnector.core.worldgen.RealLevelGuard.enabled() && acc() != null && !(acc() instanceof Level)) {
            org.kylepitcock.legacyconnector.core.worldgen.RealLevelGuard.reached("mcc$level()");
        }
        return level;
    }

    /**
     * The dimension's {@code Level} as an object, also for a generation region's view: for what needs the level itself and never
     * reads or writes its blocks, heights, biomes, chunks or light (entity construction, the generator, registries, the save folder).
     * RealLevelGuard does not report it; block access goes through {@link #mcc$access()}.
     */
    public Level mcc$levelObject() {
        return level;
    }

    /** What block reads and writes go through: the level, or the generation region. */
    public LevelAccessor mcc$access() {
        return acc();
    }

    private static final ThreadLocal<net.minecraft.world.level.WorldGenLevel> REGION = new ThreadLocal<>();
    private static final java.util.concurrent.atomic.AtomicInteger REGIONS = new java.util.concurrent.atomic.AtomicInteger();

    /**
     * The accessor block reads and writes go through: the level, or, on a thread that is generating a mod dimension's chunk
     * ({@link #mcc$enterRegion}), the generation region of that level (a mod's chunk generator keeps the level's world and must
     * write into the region, never wait on the real level).
     */
    private LevelAccessor acc() {
        if (REGIONS.get() != 0 && access instanceof Level full) {
            var region = REGION.get();
            if (region != null && region.getLevel() == full) return region;
        }
        return access;
    }

    /** Whether this thread is outside a mod dimension's chunk generation (where a synchronous chunk load must not happen). */
    public static boolean mcc$notGenerating() {
        return REGION.get() == null;
    }

    /** Routes this thread's access to the level's world through a generation region until {@link #mcc$leaveRegion}; returns the previous one. */
    public static net.minecraft.world.level.WorldGenLevel mcc$enterRegion(net.minecraft.world.level.WorldGenLevel region) {
        var previous = REGION.get();
        REGION.set(region);
        if (previous == null) REGIONS.incrementAndGet();
        return previous;
    }

    public static void mcc$leaveRegion(net.minecraft.world.level.WorldGenLevel previous) {
        if (previous == null) {
            if (REGION.get() != null) REGIONS.decrementAndGet();
            REGION.remove();
            OUTSIDE_WRITES.remove();
        } else {
            REGION.set(previous);
        }
    }

    /** The level for updates, sounds and entities; null while this world is a generation region (those calls would deadlock). */
    public Level mcc$liveLevel() {
        return acc() instanceof Level l ? l : null;
    }

    private ServerLevel serverLevel() {
        return acc() instanceof ServerLevel s ? s : null;
    }

    private static net.minecraft.core.BlockPos modern(BlockPos p) {
        int shift = SHIFT.get()[0];
        return new net.minecraft.core.BlockPos(p.getX(), p.getY() + shift, p.getZ());
    }

    /**
     * Shifted pass ({@code deepLayer.mode = shifted}, see LegacyGenerators.DeepRunner): while a legacy generator runs its shifted pass on
     * this thread, legacy y=0 is modern {@code shift} (-64), so a generator keyed to the old world bottom fills the real one; deepslate
     * reads as stone and only ore writes (natural stone replaced by another block) are kept. The normal pass of the same generator
     * refuses exactly those writes ({@link #mcc$setRefuseOres}), so every ore comes from the one shifted pass and no vein is cut.
     * Slot 0: shift (0 outside the pass); slot 1: the normal pass refuses ore writes.
     */
    private static final ThreadLocal<int[]> SHIFT = ThreadLocal.withInitial(() -> new int[2]);

    public static void mcc$enterShifted(int shift) {
        SHIFT.get()[0] = shift;
    }

    public static void mcc$leaveShifted() {
        SHIFT.get()[0] = 0;
    }

    public static void mcc$setRefuseOres(boolean on) {
        SHIFT.get()[1] = on ? 1 : 0;
    }

    /** Chunk views must use the world's translated reads and ore partition during a generator pass. */
    public static boolean mcc$oreViewActive() {
        int[] s = SHIFT.get();
        return s[0] != 0 || s[1] != 0;
    }

    private static boolean shifted() {
        return SHIFT.get()[0] != 0;
    }

    /**
     * Whether a write is refused by the ore partition: the shifted pass keeps only ore writes, the normal pass of a generator with a
     * shifted pass keeps all but them. An ore write replaces natural overworld stone with a block that is not.
     */
    private boolean refusedByOrePartition(net.minecraft.core.BlockPos p, BlockState state) {
        int[] s = SHIFT.get();
        if (s[0] == 0 && s[1] == 0) return false;
        if (!(acc() instanceof net.minecraft.server.level.WorldGenRegion region)) return false;
        return mcc$refuseOrePartition(region.getBlockState(p), state, s[0] != 0);
    }

    static boolean mcc$refuseOrePartition(BlockState current, BlockState state, boolean shiftedPass) {
        boolean ore = state != null && !state.isAir() && current.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)
                && !state.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD);
        // a bedrock ore (bedrock replaced by a solid block) belongs to the floor only the shifted pass reaches (#380)
        if (state != null && !state.isAir() && current.is(net.minecraft.world.level.block.Blocks.BEDROCK)
                && !state.is(net.minecraft.world.level.block.Blocks.BEDROCK)) ore = true;
        return shiftedPass ? !ore : ore;
    }

    /** An ore a legacy generator put into deepslate becomes its deepslate variant (vanilla's, or the one made for the mod's ore). */
    private BlockState deepslateVariant(net.minecraft.core.BlockPos p, BlockState state) {
        if (!(acc() instanceof net.minecraft.server.level.WorldGenRegion region) || !region.getBlockState(p).is(net.minecraft.world.level.block.Blocks.DEEPSLATE)) return state;
        if (state.getBlock() instanceof org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122Block) {
            return org.kylepitcock.legacyconnector.v1_12_2.bridge.TwinOres1122.inDeepslate(state);
        }
        var key = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (!"minecraft".equals(key.getNamespace()) || !key.getPath().endsWith("_ore") || key.getPath().startsWith("deepslate_")) return state;
        var twin = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(
                net.minecraft.resources.ResourceLocation.withDefaultNamespace("deepslate_" + key.getPath()));
        return twin.isPresent() ? twin.get().defaultBlockState() : state;
    }

    private static net.minecraft.world.level.block.Block modernBlock(Block block) {
        return block != null && block.mcc$modern instanceof net.minecraft.world.level.block.Block b ? b : net.minecraft.world.level.block.Blocks.AIR;
    }

    /**
     * Views of one level are the same world (1.12 had one World per dimension): generation hands out a view per region, and mods
     * keep per-world data in hash maps.
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        return o instanceof World other && level != null && level == other.level;
    }

    @Override
    public int hashCode() {
        return level != null ? System.identityHashCode(level) : System.identityHashCode(this);
    }

    // ------------------------------------------------------------------ virtual fields

    /** The provider whose {@code setWorld} is running on the thread holding this world's lock (see {@link #mcc$get$provider}). */
    WorldProvider mcc$building;

    public static WorldProvider mcc$get$provider(World w) {
        WorldProvider p = w.mcc$provider;
        if (p != null) return p;
        synchronized (w) {
            // the provider being built (same thread, the lock is held): a mod's init() and a world type's getBiomeProvider(world) read world.provider
            if (w.mcc$provider == null && w.mcc$building != null) return w.mcc$building;
            if (w.mcc$provider == null) {
                if (w.level == null) {
                    WorldProviderSurface surface = new WorldProviderSurface();
                    w.mcc$provider = surface;
                    try {
                        surface.setWorld(w);
                    } catch (RuntimeException | LinkageError e) {
                        // a detached world's provider stays bare
                    }
                } else {
                    w.mcc$provider = WorldProvider.mcc$forLevel(w.level, w);
                }
            }
            return w.mcc$provider;
        }
    }

    public static void mcc$set$provider(World w, WorldProvider provider) {
        w.mcc$provider = provider;
    }

    // Per-tick snapshots of the entity, tile entity and player lists. Mods read these fields on every step of a loop or for every mob
    // (Scape and Run Parasites scan loadedEntityList in each mob's AI), so building them per read cost entities squared per tick.
    // A snapshot is a plain list, so a mob spawned while iterating cannot throw ConcurrentModificationException.
    private List<Entity> mcc$entityList;
    private long mcc$entityListKey = Long.MIN_VALUE;
    private List<TileEntity> mcc$tileList;
    private long mcc$tileListKey = Long.MIN_VALUE;
    private List<EntityPlayer> mcc$playerList;
    private long mcc$playerListKey = Long.MIN_VALUE;

    /** Changes once per server tick (client: per game tick), identifying the snapshot generation; Long.MIN_VALUE when there is no level. */
    private static long mcc$tickKey(Level level) {
        if (level instanceof ServerLevel s) return s.getServer().getTickCount();
        return level == null ? Long.MIN_VALUE : level.getGameTime();
    }

    /** Drops the cached lists so the next read rebuilds them (an entity was added or removed through this world). */
    public void mcc$invalidateLists() {
        mcc$entityListKey = Long.MIN_VALUE;
        mcc$tileListKey = Long.MIN_VALUE;
        mcc$playerListKey = Long.MIN_VALUE;
    }

    public static List<EntityPlayer> mcc$get$playerEntities(World w) {
        if (w.level == null) return new ArrayList<>();
        long key = mcc$tickKey(w.level);
        if (w.mcc$playerList != null && w.mcc$playerListKey == key) return w.mcc$playerList;
        List<EntityPlayer> out = new ArrayList<>();
        for (var p : w.level.players()) {
            if (EntityBridge1122.wrap(p) instanceof EntityPlayer legacy) out.add(legacy);
        }
        w.mcc$playerList = out;
        w.mcc$playerListKey = key;
        return out;
    }

    /** Phantom: redirected to {@link #mcc$get$entitiesById} (entity ids to the world's entities; lookups answer from the live world). */
    @Deprecated
    public legacyconnector.v1_12_2.net.minecraft.util.IntHashMap<Entity> entitiesById;

    public static legacyconnector.v1_12_2.net.minecraft.util.IntHashMap<Entity> mcc$get$entitiesById(World w) {
        return new legacyconnector.v1_12_2.net.minecraft.util.IntHashMap<Entity>() {
            @Override
            public Entity lookup(int id) {
                return w.getEntityByID(id);
            }

            @Override
            public boolean containsItem(int id) {
                return w.getEntityByID(id) != null;
            }
        };
    }

    public static List<Entity> mcc$get$loadedEntityList(World w) {
        Level live = w.mcc$liveLevel();
        long key = mcc$tickKey(live);
        if (key != Long.MIN_VALUE && w.mcc$entityList != null && w.mcc$entityListKey == key) return w.mcc$entityList;
        List<Entity> out = new ArrayList<>();
        if (live instanceof ServerLevel s) {
            for (var e : s.getAllEntities()) out.add(EntityBridge1122.wrap(e));
        } else if (live != null && live.isClientSide()) {
            for (var e : org.kylepitcock.legacyconnector.v1_12_2.bridge.WorldClient1122.entities(live)) out.add(EntityBridge1122.wrap(e));
        } else {
            return out;
        }
        w.mcc$entityList = out;
        w.mcc$entityListKey = key;
        return out;
    }

    /** The legacy tile entities of the loaded chunks (a snapshot, built once per tick). */
    public static List<TileEntity> mcc$get$loadedTileEntityList(World w) {
        if (w.serverLevel() == null) return new ArrayList<>();
        long key = mcc$tickKey(w.serverLevel());
        if (w.mcc$tileList != null && w.mcc$tileListKey == key) return w.mcc$tileList;
        List<TileEntity> out = new ArrayList<>();
        for (var holder : w.serverLevel().getChunkSource().chunkMap.getChunks()) {
            var chunk = holder.getTickingChunk();
            if (chunk == null) continue;
            for (var be : chunk.getBlockEntities().values()) {
                if (be instanceof org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122BlockEntity l && l.legacy() != null) out.add(l.legacy());
            }
        }
        w.mcc$tileList = out;
        w.mcc$tileListKey = key;
        return out;
    }

    public static List<TileEntity> mcc$get$tickableTileEntities(World w) {
        List<TileEntity> out = new TickableList();
        for (TileEntity te : mcc$get$loadedTileEntityList(w)) {
            if (te instanceof legacyconnector.v1_12_2.net.minecraft.util.ITickable && !te.mcc$untickable) out.add(te);
        }
        return out;
    }

    /**
     * The ticked tile entities as a list: the hosts tick them, so taking one out (or putting it back) is what stops (or restarts) its
     * ticking. A client world's list is empty, and a removal there still counts.
     */
    private static final class TickableList extends ArrayList<TileEntity> {
        @Override
        public boolean add(TileEntity te) {
            if (te != null) te.mcc$untickable = false;
            return super.add(te);
        }

        @Override
        public boolean remove(Object o) {
            if (o instanceof TileEntity te) te.mcc$untickable = true;
            super.remove(o);
            return o instanceof TileEntity;
        }

        @Override
        public boolean removeAll(java.util.Collection<?> c) {
            if (c != null) for (Object o : c) if (o instanceof TileEntity te) te.mcc$untickable = true;
            return super.removeAll(c);
        }
    }

    public static legacyconnector.v1_12_2.net.minecraft.world.storage.WorldInfo mcc$get$worldInfo(World w) {
        if (w.level != null) return legacyconnector.v1_12_2.net.minecraft.world.storage.WorldInfo.mcc$of(w.level);
        if (w.mcc$ownInfo == null) w.mcc$ownInfo = legacyconnector.v1_12_2.net.minecraft.world.storage.WorldInfo.mcc$of(null);
        return w.mcc$ownInfo;
    }

    public static void mcc$set$worldInfo(World w, legacyconnector.v1_12_2.net.minecraft.world.storage.WorldInfo info) {
        if (w.level == null) w.mcc$ownInfo = info;
    }

    public static legacyconnector.v1_12_2.net.minecraft.world.storage.ISaveHandler mcc$get$saveHandler(World w) {
        return legacyconnector.v1_12_2.net.minecraft.world.storage.SaveHandler.mcc$of(w.level);
    }

    public static legacyconnector.v1_12_2.net.minecraft.world.chunk.IChunkProvider mcc$get$chunkProvider(World w) {
        return w.getChunkProvider();
    }

    public static legacyconnector.v1_12_2.net.minecraft.world.storage.MapStorage mcc$get$mapStorage(World w) {
        return w.getMapStorage();
    }

    public static float mcc$get$rainingStrength(World w) {
        return w.level == null ? 0.0F : w.level.getRainLevel(1.0F);
    }

    public static void mcc$set$rainingStrength(World w, float value) {
        w.setRainStrength(value);
    }

    public static float mcc$get$prevRainingStrength(World w) {
        return w.level == null ? 0.0F : w.level.getRainLevel(0.0F);
    }

    public static float mcc$get$thunderingStrength(World w) {
        return w.level == null ? 0.0F : w.level.getThunderLevel(1.0F);
    }

    public static void mcc$set$thunderingStrength(World w, float value) {
        w.setThunderStrength(value);
    }

    public static float mcc$get$prevThunderingStrength(World w) {
        return w.level == null ? 0.0F : w.level.getThunderLevel(0.0F);
    }

    // ------------------------------------------------------------------ blocks

    /**
     * A server level that has not loaded the chunk: 1.12 read such blocks as air, while the modern level would load the chunk and
     * wait for it (a deadlock when asked from another thread or while the chunk unloads).
     */
    private boolean unloaded(net.minecraft.core.BlockPos p) {
        return acc() instanceof ServerLevel sl && !sl.getChunkSource().hasChunk(p.getX() >> 4, p.getZ() >> 4);
    }

    /** A block read off the server thread: only a chunk that is fully loaded right now is read. Null on the server thread. */
    private BlockState offThreadState(net.minecraft.core.BlockPos p) {
        if (!(acc() instanceof ServerLevel sl) || sl.getServer().isSameThread()) return null;
        var holder = sl.getChunkSource().chunkMap.getVisibleChunkIfPresent(net.minecraft.world.level.ChunkPos.asLong(p.getX() >> 4, p.getZ() >> 4));
        var chunk = holder == null ? null : holder.getChunkIfPresent(net.minecraft.world.level.chunk.status.ChunkStatus.FULL);
        return chunk == null ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState() : chunk.getBlockState(p);
    }

    /**
     * Blocks a populator wrote past its generation region during this generation step (they are placed later, see {@link #deferOutsideRegion}),
     * so it reads back what it wrote: a flood fill that stops at the blocks it placed (The Betweenlands' Fungus.generate pushes every replaceable
     * neighbour and relies on its own shelf fungus no longer being replaceable) otherwise never ends. Per thread, dropped when the step is left.
     */
    private static final ThreadLocal<java.util.HashMap<Long, BlockState>> OUTSIDE_WRITES = new ThreadLocal<>();
    private static final int OUTSIDE_WRITES_MAX = 1 << 18;

    /** A legacy removal and harvest are separate calls; flattening cannot recover the original native variant after removal. */
    public record RemovedBlock(Block block, EntityPlayer player, BlockState state, net.minecraft.world.level.block.entity.BlockEntity tile) {}

    private final java.util.LinkedHashMap<Long, RemovedBlock> mcc$removedBlocks = new java.util.LinkedHashMap<>();
    private long mcc$removedBlocksTick = Long.MIN_VALUE;

    private boolean prepareRemovedBlocks() {
        if (!(mcc$liveLevel() instanceof ServerLevel sl) || !sl.getServer().isSameThread() || shifted()) return false;
        long tick = mcc$tickKey(sl);
        if (mcc$removedBlocksTick != tick) {
            mcc$removedBlocks.clear();
            mcc$removedBlocksTick = tick;
        }
        return true;
    }

    /** The modern state at a position as legacy code may read it (air where it is not available). */
    /** Reads the native state at a legacy coordinate, including any active generation shift. */
    public BlockState mcc$stateAtLegacy(BlockPos pos) {
        return mcc$state(modern(pos));
    }

    public BlockState mcc$state(net.minecraft.core.BlockPos p) {
        return mcc$stateInternal(p);
    }

    private BlockState mcc$stateInternal(net.minecraft.core.BlockPos p) {
        var outside = OUTSIDE_WRITES.get();
        if (outside != null) {
            BlockState written = outside.get(p.asLong());
            if (written != null && acc() instanceof net.minecraft.server.level.WorldGenRegion) return written;
        }
        if (acc() == null || unloaded(p)) return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        if (acc() instanceof net.minecraft.server.level.WorldGenRegion r && !r.hasChunk(p.getX() >> 4, p.getZ() >> 4)) {
            return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        }
        BlockState off = offThreadState(p);
        if (off != null) return off;
        if (acc() instanceof ServerLevel sl) {
            // never wait for a chunk here: a known chunk that is still being finished made Level.getBlockState block the server thread
            // for good (SRParasites' spawner reads blocks around players every tick)
            var chunk = sl.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4);
            return chunk == null ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState() : chunk.getBlockState(p);
        }
        return acc().getBlockState(p);
    }

    /** Saves the native state before a 1.12 block's {@code removedByPlayer} replaces it with air. */
    public boolean mcc$rememberRemovedBlock(BlockPos pos, Block block, EntityPlayer player) {
        if (pos == null || !prepareRemovedBlocks()) return false;
        mcc$removedBlocks.remove(pos.toLong());
        BlockState state = mcc$state(pos.mcc$modern());
        if (state.isAir() || StatesBridge1122.legacyBlock(state) != block) return false;
        // Bound abandoned removals, even if a mod removes many blocks without ever harvesting them.
        if (mcc$removedBlocks.size() >= 256) mcc$removedBlocks.pollFirstEntry();
        var tile = state.hasBlockEntity() ? mcc$liveLevel().getBlockEntity(pos.mcc$modern()) : null;
        mcc$removedBlocks.put(pos.toLong(), new RemovedBlock(block, player, state, tile));
        return true;
    }

    /** Only the same block and player may consume a removal, once and during the same server tick. */
    public RemovedBlock mcc$takeRemovedBlock(BlockPos pos, Block block, EntityPlayer player) {
        if (pos == null || !prepareRemovedBlocks()) return null;
        RemovedBlock removed = mcc$removedBlocks.remove(pos.toLong());
        return removed != null && removed.block() == block && removed.player() == player && mcc$state(pos.mcc$modern()).isAir() ? removed : null;
    }

    /** Legacy generators spill past the chunk being decorated; a generation region only accepts writes within one chunk of its centre. */
    private boolean outsideRegion(net.minecraft.core.BlockPos p) {
        if (acc() instanceof net.minecraft.server.level.WorldGenRegion r) {
            var c = r.getCenter();
            return Math.abs((p.getX() >> 4) - c.x) > 1 || Math.abs((p.getZ() >> 4) - c.z) > 1;
        }
        return acc() == null;
    }

    @Override
    public IBlockState getBlockState(BlockPos pos) {
        return mcc$readState(pos, false);
    }

    /** Internal chunk-view access; does not call mod overrides that can route back to the chunk. */
    public final IBlockState mcc$chunkReadState(BlockPos pos) {
        return mcc$readState(pos, true);
    }

    private IBlockState mcc$readState(BlockPos pos, boolean internal) {
        if (pos.getY() < 0 && !org.kylepitcock.legacyconnector.core.LegacyConfig.deepWorld1122()) return org.kylepitcock.legacyconnector.v1_12_2.bridge.Vanilla1122.airState();
        BlockState read = internal ? mcc$stateInternal(modern(pos)) : mcc$state(modern(pos));
        if (read.is(net.minecraft.world.level.block.Blocks.DEEPSLATE) && shifted()) read = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        IBlockState state = StatesBridge1122.toLegacy(read);
        if (state == null) state = org.kylepitcock.legacyconnector.v1_12_2.bridge.Vanilla1122.airState();
        return state;
    }

    public boolean setBlockState(BlockPos pos, IBlockState state) {
        return setBlockState(pos, state, 3);
    }

    /** Set while a {@code ChunkEvent.Load} handler runs: block changes there send no neighbour updates (see WorldEvents1122). */
    public static final ThreadLocal<Boolean> mcc$inChunkLoad = new ThreadLocal<>();

    public boolean setBlockState(BlockPos pos, IBlockState state, int flags) {
        return mcc$writeState(pos, state, flags, false);
    }

    /** Internal chunk-view write, bypassing virtual legacy entry points. */
    public final boolean mcc$chunkWriteState(BlockPos pos, IBlockState state, int flags) {
        return mcc$writeState(pos, state, flags, true);
    }

    private boolean mcc$writeState(BlockPos pos, IBlockState state, int flags, boolean internal) {
        if (mcc$inChunkLoad.get() != null) flags = (flags & ~1) | 16; // no neighbour updates, no shape updates (both read the neighbouring chunks)
        var p = modern(pos);
        if (internal ? mcc$outsideBuildHeight(pos) : isOutsideBuildHeight(pos)) return false;
        if (outsideRegion(p)) {
            deferOutsideRegion(p, state);
            return false;
        }
        BlockState modernState = StatesBridge1122.toModern(state);
        if (refusedByOrePartition(p, modernState)) return false;
        modernState = deepslateVariant(p, modernState);
        modernState = joinChest(p, modernState, flags);
        if (!org.kylepitcock.legacyconnector.core.worldgen.InPlaceStructureGuard.allowWrite(acc(), p, modernState)) return false; // into a modern structure / observed as a build
        if (acc() instanceof net.minecraft.server.level.WorldGenRegion region) {
            boolean placed = region.setBlock(p, modernState, flags & ~1);
            if (placed) {
                region.getChunk(p).markPosForPostprocessing(p);
                ensureGeneratedBlockEntity(region, p, modernState);
            }
            return placed;
        }
        org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122BlockEntity.mcc$placing(state);
        try {
            return acc().setBlock(p, modernState, flags);
        } finally {
            org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122BlockEntity.mcc$placing(null);
        }
    }

    /**
     * 1.12 joined two chests standing side by side on its own (BlockChest checked its neighbours); a modern chest stores the pairing in its
     * state (type left/right), so a lone chest set next to another lone one of the same block is paired with it here, the neighbour turned
     * to the same facing as 1.12 did. Structures that place double chests block by block get one double chest, not two single ones.
     */
    private BlockState joinChest(net.minecraft.core.BlockPos p, BlockState state, int flags) {
        if (state == null || !(state.getBlock() instanceof net.minecraft.world.level.block.ChestBlock)
                || !state.hasProperty(net.minecraft.world.level.block.ChestBlock.TYPE)
                || state.getValue(net.minecraft.world.level.block.ChestBlock.TYPE) != net.minecraft.world.level.block.state.properties.ChestType.SINGLE) {
            return state;
        }
        var facing = state.getValue(net.minecraft.world.level.block.ChestBlock.FACING);
        for (var side : new net.minecraft.core.Direction[] {facing.getClockWise(), facing.getCounterClockWise()}) {
            var np = p.relative(side);
            if (outsideRegion(np)) continue;
            BlockState n = acc().getBlockState(np);
            if (n.getBlock() != state.getBlock() || !n.hasProperty(net.minecraft.world.level.block.ChestBlock.TYPE)
                    || n.getValue(net.minecraft.world.level.block.ChestBlock.TYPE) != net.minecraft.world.level.block.state.properties.ChestType.SINGLE
                    || n.getValue(net.minecraft.world.level.block.ChestBlock.FACING).getAxis() == side.getAxis()) {
                continue;
            }
            // LEFT: the partner is at facing's clockwise side (ChestBlock.getConnectedDirection)
            var mine = side == facing.getClockWise() ? net.minecraft.world.level.block.state.properties.ChestType.LEFT
                    : net.minecraft.world.level.block.state.properties.ChestType.RIGHT;
            BlockState partner = n.setValue(net.minecraft.world.level.block.ChestBlock.FACING, facing)
                    .setValue(net.minecraft.world.level.block.ChestBlock.TYPE, mine.getOpposite());
            if (acc() instanceof net.minecraft.server.level.WorldGenRegion region) region.setBlock(np, partner, 2);
            else acc().setBlock(np, partner, flags & ~1);
            return state.setValue(net.minecraft.world.level.block.ChestBlock.TYPE, mine);
        }
        return state;
    }

    /**
     * A write of a populator past its generation region is placed once that chunk is loaded: 1.12 generated the chunk on the spot
     * (Aether's bronze dungeon spans several chunks; overworld generators place templates of cities and ruins wider than the three
     * chunks a region holds, #339). Never applied with neighbour updates, so it cannot wait on another chunk. The shifted deep-layer
     * pass defers nothing: it reruns the whole generator lower down and keeps only its ore writes, which cannot be judged here.
     */
    private void deferOutsideRegion(net.minecraft.core.BlockPos p, IBlockState state) {
        if (state == null) return;
        deferOutsideRegion(p, StatesBridge1122.toModern(state));
    }

    private void deferOutsideRegion(net.minecraft.core.BlockPos p, BlockState modernState) {
        if (!(acc() instanceof net.minecraft.server.level.WorldGenRegion r) || shifted()) return;
        if (modernState != null) {
            var outside = OUTSIDE_WRITES.get();
            if (outside == null) OUTSIDE_WRITES.set(outside = new java.util.HashMap<>());
            if (outside.size() < OUTSIDE_WRITES_MAX) outside.put(p.asLong(), modernState);
        }
        if (modernState != null && !modernState.isAir()) org.kylepitcock.legacyconnector.v1_7_10.bridge.DeferredGenWrites.block(r.getLevel(), p, modernState);
    }

    /** Places a modern state (vanilla template blocks keep their properties this way), with the same rules as {@link #setBlockState}. */
    public boolean mcc$setModernState(BlockPos pos, BlockState modernState, int flags) {
        var p = modern(pos);
        if (isOutsideBuildHeight(pos)) return false;
        if (outsideRegion(p)) {
            deferOutsideRegion(p, modernState); // vanilla blocks of a template spill past the region like mod blocks
            return false;
        }
        if (refusedByOrePartition(p, modernState)) return false;
        if (!org.kylepitcock.legacyconnector.core.worldgen.InPlaceStructureGuard.allowWrite(acc(), p, modernState)) return false;
        if (acc() instanceof net.minecraft.server.level.WorldGenRegion region) {
            boolean placed = region.setBlock(p, modernState, flags & ~1);
            if (placed) {
                region.getChunk(p).markPosForPostprocessing(p);
                ensureGeneratedBlockEntity(region, p, modernState);
            }
            return placed;
        }
        return acc().setBlock(p, modernState, flags);
    }

    /** Generation only records a stub for a placed block entity, but legacy generators fill theirs right away (chest loot, spawners). */
    private static void ensureGeneratedBlockEntity(net.minecraft.server.level.WorldGenRegion region, net.minecraft.core.BlockPos p, BlockState state) {
        var chunk = region.getChunk(p);
        // A proto chunk keeps the block entity of the block that stood here before (a structure block of a template that a generator turns into a
        // chest or spawner, Twilight Forest's data markers): it must go, or getTileEntity answers a structure block's view for the new block.
        var stale = chunk.getBlockEntity(p);
        if (stale != null && !stale.getType().isValid(state)) {
            chunk.removeBlockEntity(p);
        }
        if (!state.hasBlockEntity() || !(state.getBlock() instanceof net.minecraft.world.level.block.EntityBlock entityBlock)) return;
        if (chunk.getBlockEntity(p) != null) return;
        var be = entityBlock.newBlockEntity(p, state);
        if (be != null) chunk.setBlockEntity(be);
    }

    public boolean setBlockToAir(BlockPos pos) {
        return setBlockState(pos, org.kylepitcock.legacyconnector.v1_12_2.bridge.Vanilla1122.airState(), 3);
    }

    public boolean destroyBlock(BlockPos pos, boolean dropBlock) {
        var p = modern(pos);
        if (outsideRegion(p)) return false;
        return acc().destroyBlock(p, dropBlock);
    }

    @Override
    public boolean isAirBlock(BlockPos pos) {
        return mcc$state(modern(pos)).isAir();
    }

    public boolean isBlockLoaded(BlockPos pos) {
        return isBlockLoaded(pos, true);
    }

    public boolean isBlockLoaded(BlockPos pos, boolean allowEmpty) {
        if (acc() == null || isOutsideBuildHeight(pos)) return false;
        if (acc() instanceof ServerLevel sl) return sl.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
        return acc().hasChunk(pos.getX() >> 4, pos.getZ() >> 4);
    }

    public boolean isAreaLoaded(BlockPos center, int radius) {
        return isAreaLoaded(center, radius, true);
    }

    public boolean isAreaLoaded(BlockPos center, int radius, boolean allowEmpty) {
        return isAreaLoaded(center.getX() - radius, center.getY() - radius, center.getZ() - radius, center.getX() + radius, center.getY() + radius,
                center.getZ() + radius, allowEmpty);
    }

    public boolean isAreaLoaded(BlockPos from, BlockPos to) {
        return isAreaLoaded(from, to, true);
    }

    public boolean isAreaLoaded(BlockPos from, BlockPos to, boolean allowEmpty) {
        return isAreaLoaded(from.getX(), from.getY(), from.getZ(), to.getX(), to.getY(), to.getZ(), allowEmpty);
    }

    public boolean isAreaLoaded(legacyconnector.v1_12_2.net.minecraft.world.gen.structure.StructureBoundingBox box) {
        return isAreaLoaded(box, true);
    }

    public boolean isAreaLoaded(legacyconnector.v1_12_2.net.minecraft.world.gen.structure.StructureBoundingBox box, boolean allowEmpty) {
        return isAreaLoaded(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, allowEmpty);
    }

    public boolean isAreaLoaded(int x1, int y1, int z1, int x2, int y2, int z2, boolean allowEmpty) {
        if (acc() == null || y2 < acc().getMinBuildHeight() || y1 >= acc().getMaxBuildHeight()) return false;
        for (int cx = x1 >> 4; cx <= x2 >> 4; cx++) {
            for (int cz = z1 >> 4; cz <= z2 >> 4; cz++) {
                boolean has = acc() instanceof ServerLevel sl ? sl.getChunkSource().getChunkNow(cx, cz) != null : acc().hasChunk(cx, cz);
                if (!has) return false;
            }
        }
        return true;
    }

    public boolean isOutsideBuildHeight(BlockPos pos) {
        return mcc$outsideBuildHeight(pos);
    }

    /** Bound a legacy feature's directional air scan without changing normal out-of-world reads. */
    public static boolean mcc$boundedAirScan(boolean air, World world, BlockPos pos, int direction) {
        if (!air || world == null || pos == null) return air;
        LevelAccessor view = world.acc();
        if (view == null) return true;
        long y = (long) pos.getY() + SHIFT.get()[0];
        return direction < 0 ? y >= view.getMinBuildHeight() : y < view.getMaxBuildHeight();
    }

    private boolean mcc$outsideBuildHeight(BlockPos pos) {
        // 1.12's world started at y=0: the modern overworld goes down to -64, but mods index chunk section arrays with y>>4 (AbyssalCraft's explosions threw on -2)
        // (legacy.deepWorld1122, on by default: machines such as quarries reach the deepslate layers; off keeps 1.12's floor at y=0)
        return (pos.getY() < 0 && !org.kylepitcock.legacyconnector.core.LegacyConfig.deepWorld1122()) || (acc() == null ? pos.getY() >= 256 : acc().isOutsideBuildHeight(pos.getY() + SHIFT.get()[0]));
    }

    public boolean isValid(BlockPos pos) {
        return !isOutsideBuildHeight(pos) && pos.getX() >= -30000000 && pos.getZ() >= -30000000 && pos.getX() < 30000000 && pos.getZ() < 30000000;
    }

    public boolean isBlockNormalCube(BlockPos pos, boolean _default) {
        var p = modern(pos);
        if (acc() == null || !isBlockLoaded(pos)) return _default;
        return mcc$state(p).isRedstoneConductor(acc(), p);
    }

    public boolean isBlockFullCube(BlockPos pos) {
        var p = modern(pos);
        return acc() != null && mcc$state(p).isCollisionShapeFullBlock(acc(), p);
    }

    public boolean isSideSolid(BlockPos pos, EnumFacing side) {
        return isSideSolid(pos, side, false);
    }

    @Override
    public boolean isSideSolid(BlockPos pos, EnumFacing side, boolean _default) {
        var p = modern(pos);
        if (acc() == null || !isBlockLoaded(pos)) return _default;
        return mcc$state(p).isFaceSturdy(acc(), p, side.mcc$modern());
    }

    public boolean isBlockModifiable(EntityPlayer player, BlockPos pos) {
        return mcc$get$provider(this).canMineBlock(player, pos);
    }

    /** Vanilla's check: spawn protection and the world border. */
    public boolean canMineBlockBody(EntityPlayer player, BlockPos pos) {
        ServerLevel sl = serverLevel();
        var modernPlayer = player == null ? null : player.mcc$player();
        if (sl == null || modernPlayer == null) return true;
        return !sl.getServer().isUnderSpawnProtection(sl, modern(pos), modernPlayer) && sl.getWorldBorder().isWithinBounds(modern(pos));
    }

    /**
     * Height of the first block that stops motion or holds fluid, scanning down. In a generation region only the generation
     * heightmaps exist, so the surface is found from the blocks themselves.
     */
    private int surface(int x, int z, Heightmap.Types type) {
        int y = surfaceModern(x, z, type);
        return y - SHIFT.get()[0];
    }

    private int surfaceModern(int x, int z, Heightmap.Types type) {
        if (acc() == null) return 0;
        if (acc() instanceof net.minecraft.server.level.WorldGenRegion region) {
            if (!region.hasChunk(x >> 4, z >> 4)) return region.getSeaLevel();
            net.minecraft.core.BlockPos.MutableBlockPos p = new net.minecraft.core.BlockPos.MutableBlockPos();
            boolean noLeaves = type == Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
            boolean noFluid = type == Heightmap.Types.OCEAN_FLOOR || type == Heightmap.Types.OCEAN_FLOOR_WG;
            for (int y = region.getMaxBuildHeight() - 1; y >= region.getMinBuildHeight(); y--) {
                var state = region.getBlockState(p.set(x, y, z));
                if (state.isAir()) continue;
                if (noLeaves && state.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock) continue;
                if (type == Heightmap.Types.WORLD_SURFACE || state.blocksMotion() || !noFluid && !state.getFluidState().isEmpty()) return y + 1;
            }
            return region.getMinBuildHeight();
        }
        if (unloaded(new net.minecraft.core.BlockPos(x, 0, z))) return 0;
        return acc().getHeight(type, x, z);
    }

    public BlockPos getHeight(BlockPos pos) {
        return new BlockPos(pos.getX(), getHeight(pos.getX(), pos.getZ()), pos.getZ());
    }

    public int getHeight(int x, int z) {
        if (x < -30000000 || z < -30000000 || x >= 30000000 || z >= 30000000) return seaLevel + 1;
        return surface(x, z, Heightmap.Types.WORLD_SURFACE);
    }

    public int getChunksLowestHorizon(int x, int z) {
        Chunk c = getChunk(x >> 4, z >> 4);
        return c == null ? 0 : c.getLowestHeight();
    }

    public BlockPos getTopSolidOrLiquidBlock(BlockPos pos) {
        // 1.12 loaded (or generated) the chunk it asked: a teleporter placing a player in another dimension reads the surface of a chunk nobody has loaded yet
        if (REGIONS.get() == 0 && access instanceof ServerLevel sl && sl.getServer().isSameThread()) sl.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
        // 1.12 went down to the first block that blocks movement and is no leaves: through water and lava, so under the sea the answer is
        // the water just above the floor (mods test that for liquid to keep structures off the sea, Techguns among them)
        int x = pos.getX(), z = pos.getZ();
        int y = surfaceModern(x, z, Heightmap.Types.OCEAN_FLOOR);
        boolean readable = acc() instanceof net.minecraft.server.level.WorldGenRegion region ? region.hasChunk(x >> 4, z >> 4)
                : acc() != null && !unloaded(new net.minecraft.core.BlockPos(x, 0, z));
        if (readable) {
            int min = acc().getMinBuildHeight();
            net.minecraft.core.BlockPos.MutableBlockPos p = new net.minecraft.core.BlockPos.MutableBlockPos();
            while (y > min) {
                var below = acc().getBlockState(p.set(x, y - 1, z));
                if (below.blocksMotion() && !(below.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock)) break;
                y--;
            }
        }
        return new BlockPos(x, y - SHIFT.get()[0], z);
    }

    public BlockPos getPrecipitationHeight(BlockPos pos) {
        return new BlockPos(pos.getX(), surface(pos.getX(), pos.getZ(), Heightmap.Types.MOTION_BLOCKING), pos.getZ());
    }

    public IBlockState getGroundAboveSeaLevel(BlockPos pos) {
        BlockPos p = new BlockPos(pos.getX(), getSeaLevel(), pos.getZ());
        while (!isAirBlock(p.up()) && p.getY() < 320) p = p.up();
        return getBlockState(p);
    }

    public boolean canSeeSky(BlockPos pos) {
        if (acc() == null) return false;
        var p = modern(pos);
        // a chunk being generated has no light yet and canSeeSky reads the sky light: the heightmap answers, as 1.12's did (#326)
        if (acc() instanceof net.minecraft.server.level.WorldGenRegion) return p.getY() >= acc().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ());
        return !unloaded(p) && acc().canSeeSky(p);
    }

    public boolean canBlockSeeSky(BlockPos pos) {
        return canSeeSky(pos);
    }

    public boolean containsAnyLiquid(AxisAlignedBB bb) {
        return acc() != null && acc().containsAnyLiquid(bb.mcc$modern());
    }

    public boolean isMaterialInBB(AxisAlignedBB bb, Material material) {
        if (acc() == null) return false;
        var box = bb.mcc$modern();
        var p = new net.minecraft.core.BlockPos.MutableBlockPos();
        for (int x = (int) Math.floor(box.minX); x < Math.ceil(box.maxX); x++) {
            for (int y = (int) Math.floor(box.minY); y < Math.ceil(box.maxY); y++) {
                for (int z = (int) Math.floor(box.minZ); z < Math.ceil(box.maxZ); z++) {
                    p.set(x, y, z);
                    IBlockState s = StatesBridge1122.toLegacy(mcc$state(p));
                    if (s != null && s.getMaterial() == material) return true;
                }
            }
        }
        return false;
    }

    public boolean isFlammableWithin(AxisAlignedBB bb) {
        if (acc() == null) return false;
        var box = bb.mcc$modern();
        var p = new net.minecraft.core.BlockPos.MutableBlockPos();
        for (int x = (int) Math.floor(box.minX); x < Math.ceil(box.maxX); x++) {
            for (int y = (int) Math.floor(box.minY); y < Math.ceil(box.maxY); y++) {
                for (int z = (int) Math.floor(box.minZ); z < Math.ceil(box.maxZ); z++) {
                    var s = mcc$state(p.set(x, y, z));
                    if (s.is(net.minecraft.tags.BlockTags.FIRE) || s.is(net.minecraft.world.level.block.Blocks.LAVA)) return true;
                }
            }
        }
        return false;
    }

    /** Whether the box touches a block of the material (1.12 also pushed the entity along the flow; the modern entity does that itself). */
    public boolean handleMaterialAcceleration(AxisAlignedBB bb, Material material, Entity entity) {
        return isMaterialInBB(bb, material);
    }

    public boolean collidesWithAnyBlock(AxisAlignedBB bb) {
        return acc() != null && acc().getBlockCollisions(null, bb.mcc$modern()).iterator().hasNext();
    }

    public boolean checkBlockCollision(AxisAlignedBB bb) {
        if (acc() == null) return false;
        var box = bb.mcc$modern();
        var p = new net.minecraft.core.BlockPos.MutableBlockPos();
        for (int x = (int) Math.floor(box.minX); x < Math.ceil(box.maxX); x++) {
            for (int y = (int) Math.floor(box.minY); y < Math.ceil(box.maxY); y++) {
                for (int z = (int) Math.floor(box.minZ); z < Math.ceil(box.maxZ); z++) {
                    if (!mcc$state(p.set(x, y, z)).isAir()) return true;
                }
            }
        }
        return false;
    }

    /** Boxes of the blocks colliding with {@code bb} (and the world border, as 1.12 added it). */
    public List<AxisAlignedBB> getCollisionBoxes(Entity entity, AxisAlignedBB bb) {
        List<AxisAlignedBB> out = new ArrayList<>();
        if (acc() == null) return out;
        var box = bb.mcc$modern();
        // a NaN or absurdly large box (a projectile with a broken velocity) would make the block iterator run effectively forever and hang the tick
        if (!(box.getXsize() < 512.0D && box.getYsize() < 512.0D && box.getZsize() < 512.0D)
                || Double.isNaN(box.minX) || Double.isNaN(box.minY) || Double.isNaN(box.minZ)) return out;
        var modernEntity = entity == null ? null : entity.mcc$modern();
        for (var shape : acc().getBlockCollisions(modernEntity, box)) {
            for (var part : shape.toAabbs()) out.add(AxisAlignedBB.mcc$of(part));
        }
        var bus = legacyconnector.v1_12_2.net.minecraftforge.common.MinecraftForge.EVENT_BUS;
        if (bus.mcc$hasListeners(legacyconnector.v1_12_2.net.minecraftforge.event.world.GetCollisionBoxesEvent.class)) {
            try {
                bus.post(new legacyconnector.v1_12_2.net.minecraftforge.event.world.GetCollisionBoxesEvent(this, entity, bb, out));
            } catch (RuntimeException | LinkageError e) {
                // the boxes as they are
            }
        }
        return out;
    }

    /** Whether the block may be placed (replaceable target, no entity in the way unless skipped). */
    public boolean mayPlace(Block block, BlockPos pos, boolean skipCollisionCheck, EnumFacing sidePlacedOn, Entity placer) {
        if (acc() == null) return false;
        var p = modern(pos);
        BlockState here = mcc$state(p);
        BlockState placing = modernBlock(block).defaultBlockState();
        if (!skipCollisionCheck) {
            var shape = placing.getCollisionShape(acc(), p);
            if (!shape.isEmpty() && !acc().isUnobstructed(placer == null ? null : placer.mcc$modern(), shape.move(p.getX(), p.getY(), p.getZ()))) return false;
        }
        IBlockState legacyHere = StatesBridge1122.toLegacy(here);
        if (legacyHere != null && legacyHere.getMaterial() != null && legacyHere.getMaterial().isReplaceable()) return true;
        return here.canBeReplaced();
    }

    public boolean extinguishFire(EntityPlayer player, BlockPos pos, EnumFacing side) {
        BlockPos fire = pos.offset(side);
        var p = modern(fire);
        if (acc() != null && mcc$state(p).is(net.minecraft.tags.BlockTags.FIRE)) {
            playEvent(player, 1009, fire, 0);
            setBlockToAir(fire);
            return true;
        }
        return false;
    }

    public float getBlockDensity(Vec3d vec, AxisAlignedBB bb) {
        if (acc() == null) return 0.0F;
        double dx = 1.0D / ((bb.maxX - bb.minX) * 2.0D + 1.0D);
        double dy = 1.0D / ((bb.maxY - bb.minY) * 2.0D + 1.0D);
        double dz = 1.0D / ((bb.maxZ - bb.minZ) * 2.0D + 1.0D);
        double ox = (1.0D - Math.floor(1.0D / dx) * dx) / 2.0D;
        double oz = (1.0D - Math.floor(1.0D / dz) * dz) / 2.0D;
        if (dx < 0.0D || dy < 0.0D || dz < 0.0D) return 0.0F;
        int clear = 0;
        int total = 0;
        var to = vec.mcc$modern();
        for (float fx = 0.0F; fx <= 1.0F; fx = (float) (fx + dx)) {
            for (float fy = 0.0F; fy <= 1.0F; fy = (float) (fy + dy)) {
                for (float fz = 0.0F; fz <= 1.0F; fz = (float) (fz + dz)) {
                    var from = new net.minecraft.world.phys.Vec3(bb.minX + (bb.maxX - bb.minX) * fx + ox, bb.minY + (bb.maxY - bb.minY) * fy,
                            bb.minZ + (bb.maxZ - bb.minZ) * fz + oz);
                    var hit = acc().clip(new net.minecraft.world.level.ClipContext(from, to, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                            net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
                    if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS) clear++;
                    total++;
                }
            }
        }
        return total == 0 ? 0.0F : (float) clear / total;
    }

    // ------------------------------------------------------------------ IBlockAccess

    @Override
    public int getCombinedLight(BlockPos pos, int lightValue) {
        if (level == null || acc() instanceof net.minecraft.server.level.WorldGenRegion) return 15 << 20 | lightValue << 4;
        var p = modern(pos);
        int sky = level.getBrightness(net.minecraft.world.level.LightLayer.SKY, p);
        int block = Math.max(lightValue, level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, p));
        return sky << 20 | block << 4;
    }

    @Override
    public Biome getBiome(BlockPos pos) {
        if (acc() == null) return legacyconnector.v1_12_2.net.minecraft.init.Biomes.PLAINS;
        var p = modern(pos);
        boolean loaded = acc() instanceof net.minecraft.server.level.WorldGenRegion r ? r.getCenter().x == p.getX() >> 4 && r.getCenter().z == p.getZ() >> 4
                : acc() instanceof ServerLevel sl ? sl.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4) != null : acc().hasChunk(p.getX() >> 4, p.getZ() >> 4);
        if (!loaded || acc() instanceof ServerLevel sl2 && !sl2.getServer().isSameThread()) {
            Biome generated = mcc$generatorBiome(pos.getX(), pos.getY(), pos.getZ());
            if (generated != null) return generated;
        }
        try {
            if (acc() instanceof net.minecraft.server.level.WorldGenRegion) {
                return org.kylepitcock.legacyconnector.v1_12_2.bridge.BiomeBridge1122.legacy(acc().getNoiseBiome(p.getX() >> 2, p.getY() >> 2, p.getZ() >> 2));
            }
            return org.kylepitcock.legacyconnector.v1_12_2.bridge.BiomeBridge1122.legacy(acc().getBiome(p));
        } catch (RuntimeException e) {
            Biome generated = mcc$generatorBiome(pos.getX(), pos.getY(), pos.getZ());
            return generated != null ? generated : legacyconnector.v1_12_2.net.minecraft.init.Biomes.PLAINS;
        }
    }

    private static final class BiomeCells {
        Object level;
        final java.util.HashMap<Long, Biome> map = new java.util.HashMap<>();
    }

    private static final ThreadLocal<BiomeCells> GENERATOR_BIOMES = ThreadLocal.withInitial(BiomeCells::new);

    /** The biome the dimension's generator places at a position (any coordinate, no chunk needed), or null. */
    public Biome mcc$generatorBiome(int x, int y, int z) {
        try {
            if (level instanceof ServerLevel sl) {
                // the generator's multi-noise sampler is costly and legacy generators ask per block or per vein point (CustomOreGen was a third
                // of its generation time here): the answer is per 4x4x4 cell, kept per thread and level
                var cells = GENERATOR_BIOMES.get();
                if (cells.level != sl) {
                    cells.level = sl;
                    cells.map.clear();
                }
                long key = ((long) (x >> 2) & 0x3FFFFFFL) << 38 | ((long) (z >> 2) & 0x3FFFFFFL) << 12 | ((y >> 2) & 0xFFFL);
                Biome known = cells.map.get(key);
                if (known != null) return known;
                var cache = sl.getChunkSource();
                Biome biome = org.kylepitcock.legacyconnector.v1_12_2.bridge.BiomeBridge1122.legacy(
                        cache.getGenerator().getBiomeSource().getNoiseBiome(x >> 2, y >> 2, z >> 2, cache.randomState().sampler()));
                if (biome != null) {
                    if (cells.map.size() > 32768) cells.map.clear();
                    cells.map.put(key, biome);
                }
                return biome;
            }
            if (level != null && level.hasChunk(x >> 4, z >> 4)) {
                return org.kylepitcock.legacyconnector.v1_12_2.bridge.BiomeBridge1122.legacy(level.getBiome(new net.minecraft.core.BlockPos(x, y, z)));
            }
        } catch (RuntimeException e) {
            // no biome
        }
        return null;
    }

    public Biome getBiomeForCoordsBody(BlockPos pos) {
        return getBiome(pos);
    }

    @Override
    public int getStrongPower(BlockPos pos, EnumFacing direction) {
        if (acc() == null) return 0;
        var p = modern(pos);
        return mcc$state(p).getDirectSignal(acc(), p, direction.mcc$modern());
    }

    public int getStrongPower(BlockPos pos) {
        return acc() instanceof SignalGetter s ? s.getDirectSignalTo(modern(pos)) : 0;
    }

    @Override
    public WorldType getWorldType() {
        return WorldType.mcc$of(acc());
    }

    // ------------------------------------------------------------------ light

    /** 1.12's {@code getLight(pos)} is {@code getLightSubtracted(pos, 0)}: no night darkening (plants test it, #326); the neighbour form is darkened. */
    public int getLight(BlockPos pos) {
        return level == null || acc() instanceof net.minecraft.server.level.WorldGenRegion ? 15 : level.getRawBrightness(modern(pos), 0);
    }

    public int getLight(BlockPos pos, boolean checkNeighbors) {
        if (!checkNeighbors) return getLight(pos);
        return getLightFromNeighbors(pos);
    }

    /** The highest light of the block and (for slabs, stairs, farmland: blocks that use neighbour brightness) its neighbours. */
    public int getLightFromNeighbors(BlockPos pos) {
        if (level == null || acc() instanceof net.minecraft.server.level.WorldGenRegion) return 15;
        var p = modern(pos);
        int best = level.getMaxLocalRawBrightness(p);
        if (mcc$state(p).useShapeForLightOcclusion()) {
            for (Direction d : Direction.values()) best = Math.max(best, level.getMaxLocalRawBrightness(p.relative(d)));
        }
        return best;
    }

    public int getLightFor(EnumSkyBlock type, BlockPos pos) {
        if (level == null || acc() instanceof net.minecraft.server.level.WorldGenRegion) return type.defaultLightValue;
        return level.getBrightness(type.mcc$modern(), modern(pos));
    }

    public int getLightFromNeighborsFor(EnumSkyBlock type, BlockPos pos) {
        if (level == null || acc() instanceof net.minecraft.server.level.WorldGenRegion) return type.defaultLightValue;
        var p = modern(pos);
        int best = level.getBrightness(type.mcc$modern(), p);
        if (mcc$state(p).useShapeForLightOcclusion()) {
            for (Direction d : Direction.values()) best = Math.max(best, level.getBrightness(type.mcc$modern(), p.relative(d)));
        }
        return best;
    }

    /** The modern light engine keeps light; legacy writes to it are dropped. */
    public void setLightFor(EnumSkyBlock type, BlockPos pos, int lightValue) {
    }

    public void notifyLightSet(BlockPos pos) {
    }

    public boolean checkLight(BlockPos pos) {
        return true;
    }

    public boolean checkLightFor(EnumSkyBlock type, BlockPos pos) {
        return true;
    }

    public float getLightBrightness(BlockPos pos) {
        return level == null ? 1.0F : level.getLightLevelDependentMagicValue(modern(pos));
    }

    public int getBlockLightOpacity(BlockPos pos) {
        if (acc() == null) return 0;
        var p = modern(pos);
        return mcc$state(p).getLightBlock(acc(), p);
    }

    /** Phantom: how much the sky is darkened (0 by day, up to 11 at night); the modern level owns it. */
    @Deprecated
    public int skylightSubtracted;

    public static int mcc$get$skylightSubtracted(World w) {
        return w.getSkylightSubtracted();
    }

    public static void mcc$set$skylightSubtracted(World w, int value) {
        w.setSkylightSubtracted(value);
    }

    public int getSkylightSubtracted() {
        return level == null ? 0 : level.getSkyDarken();
    }

    public void setSkylightSubtracted(int value) {
    }

    public int calculateSkylightSubtracted(float partialTicks) {
        return getSkylightSubtracted();
    }

    public void calculateInitialSkylight() {
    }

    // ------------------------------------------------------------------ updates and redstone

    public void notifyBlockUpdate(BlockPos pos, IBlockState oldState, IBlockState newState, int flags) {
        for (IWorldEventListener l : mcc$listeners()) l.notifyBlockUpdate(this, pos, oldState, newState, flags);
        Level live = mcc$liveLevel();
        if (live == null) return;
        if (live instanceof ServerLevel sl && !sl.getServer().isSameThread()) return;
        live.sendBlockUpdated(modern(pos), StatesBridge1122.toModern(oldState), StatesBridge1122.toModern(newState), flags);
    }

    public void markAndNotifyBlock(BlockPos pos, Chunk chunk, IBlockState oldState, IBlockState newState, int flags) {
        Level live = mcc$liveLevel();
        if (live == null) return;
        var p = modern(pos);
        live.markAndNotifyBlock(p, live.getChunkAt(p), StatesBridge1122.toModern(oldState), StatesBridge1122.toModern(newState), flags, 512);
    }

    public void markBlockRangeForRenderUpdate(BlockPos from, BlockPos to) {
        markBlockRangeForRenderUpdate(from.getX(), from.getY(), from.getZ(), to.getX(), to.getY(), to.getZ());
    }

    /** Client: the sections in the range are rebuilt. The server has nothing to redraw. */
    public void markBlockRangeForRenderUpdate(int x1, int y1, int z1, int x2, int y2, int z2) {
        if (!isRemote || level == null) return;
        org.kylepitcock.legacyconnector.v1_12_2.bridge.WorldClient1122.markRenderRange( x1, y1, z1, x2, y2, z2);
    }

    public void markBlocksDirtyVertical(int x, int z, int y1, int y2) {
        markBlockRangeForRenderUpdate(x, Math.min(y1, y2), z, x, Math.max(y1, y2), z);
    }

    public void markChunkDirty(BlockPos pos, TileEntity te) {
        Level live = mcc$liveLevel();
        if (live != null) live.blockEntityChanged(modern(pos));
    }

    public void notifyNeighborsOfStateChange(BlockPos pos, Block blockType, boolean updateObservers) {
        Level live = mcc$liveLevel();
        if (live != null) live.updateNeighborsAt(modern(pos), modernBlock(blockType));
    }

    public void notifyNeighborsRespectDebug(BlockPos pos, Block blockType, boolean updateObservers) {
        notifyNeighborsOfStateChange(pos, blockType, updateObservers);
    }

    public void notifyNeighborsOfStateExcept(BlockPos pos, Block blockType, EnumFacing skipSide) {
        Level live = mcc$liveLevel();
        if (live != null) live.updateNeighborsAtExceptFromFacing(modern(pos), modernBlock(blockType), skipSide == null ? null : skipSide.mcc$modern());
    }

    public void neighborChanged(BlockPos pos, Block blockIn, BlockPos fromPos) {
        Level live = mcc$liveLevel();
        if (live != null) live.neighborChanged(modern(pos), modernBlock(blockIn), modern(fromPos));
    }

    public void observedNeighborChanged(BlockPos pos, Block changedBlock, BlockPos changedBlockPos) {
        neighborChanged(pos, changedBlock, changedBlockPos);
    }

    public void updateObservingBlocksAt(BlockPos pos, Block blockType) {
        Level live = mcc$liveLevel();
        if (live == null) return;
        var p = modern(pos);
        for (Direction d : Direction.values()) {
            var other = p.relative(d);
            var state = live.getBlockState(other);
            if (state.getBlock() instanceof net.minecraft.world.level.block.ObserverBlock) live.neighborChanged(other, modernBlock(blockType), p);
        }
    }

    public void updateComparatorOutputLevel(BlockPos pos, Block blockIn) {
        Level live = mcc$liveLevel();
        if (live != null) live.updateNeighbourForOutputSignal(modern(pos), modernBlock(blockIn));
    }

    public void scheduleUpdate(BlockPos pos, Block blockIn, int delay) {
        if (acc() == null) return;
        if (scheduledUpdatesAreImmediate) {
            scheduleBlockUpdate(pos, blockIn, delay, 0);
            return;
        }
        acc().scheduleTick(modern(pos), modernBlock(blockIn), delay);
    }

    public void scheduleBlockUpdate(BlockPos pos, Block blockIn, int delay, int priority) {
        if (acc() == null) return;
        if (scheduledUpdatesAreImmediate) {
            IBlockState state = getBlockState(pos);
            if (state != null && state.getBlock() != null && state.getBlock() == blockIn && state.getMaterial() != legacyconnector.v1_12_2.net.minecraft.block.material.Material.AIR) {
                immediateBlockTick(pos, state, new Random());
            }
            return;
        }
        acc().scheduleTick(modern(pos), modernBlock(blockIn), delay, net.minecraft.world.ticks.TickPriority.byValue(Math.max(-3, Math.min(3, priority))));
    }

    public void updateBlockTick(BlockPos pos, Block blockIn, int delay, int priority) {
        scheduleBlockUpdate(pos, blockIn, delay, priority);
    }

    public boolean isUpdateScheduled(BlockPos pos, Block blockType) {
        return acc() != null && acc().getBlockTicks().hasScheduledTick(modern(pos), modernBlock(blockType));
    }

    public boolean isBlockTickPending(BlockPos pos, Block blockType) {
        return acc() != null && acc().getBlockTicks().willTickThisTick(modern(pos), modernBlock(blockType));
    }

    /** Runs the block's tick now (1.12's scheduledUpdatesAreImmediate path): the modern block's scheduled tick. */
    public void immediateBlockTick(BlockPos pos, IBlockState state, Random random) {
        if (!(acc() instanceof ServerLevel sl)) return;
        var p = modern(pos);
        BlockState s = StatesBridge1122.toModern(state);
        s.tick(sl, p, sl.getRandom());
    }

    public void addBlockEvent(BlockPos pos, Block blockIn, int eventID, int eventParam) {
        Level live = mcc$liveLevel();
        if (live != null) live.blockEvent(modern(pos), modernBlock(blockIn), eventID, eventParam);
    }

    public void sendBlockBreakProgress(int breakerId, BlockPos pos, int progress) {
        Level live = mcc$liveLevel();
        if (live != null) live.destroyBlockProgress(breakerId, modern(pos), progress);
    }

    public boolean isBlockPowered(BlockPos pos) {
        return acc() instanceof SignalGetter s && s.hasNeighborSignal(modern(pos));
    }

    public int isBlockIndirectlyGettingPowered(BlockPos pos) {
        return acc() instanceof SignalGetter s ? s.getBestNeighborSignal(modern(pos)) : 0;
    }

    public int getRedstonePowerFromNeighbors(BlockPos pos) {
        return isBlockIndirectlyGettingPowered(pos);
    }

    public int getRedstonePower(BlockPos pos, EnumFacing facing) {
        return acc() instanceof SignalGetter s ? s.getSignal(modern(pos), facing.mcc$modern()) : 0;
    }

    public boolean isSidePowered(BlockPos pos, EnumFacing side) {
        return getRedstonePower(pos, side) > 0;
    }

    // ------------------------------------------------------------------ tile entities

    @Override
    public TileEntity getTileEntity(BlockPos pos) {
        var p = modern(pos);
        if (acc() != null && outsideRegion(p)) return deferredTile(p, pos);
        if (acc() == null || unloaded(p)) return null;
        if (acc() instanceof ServerLevel sl && !sl.getServer().isSameThread()) {
            var holder = sl.getChunkSource().chunkMap.getVisibleChunkIfPresent(net.minecraft.world.level.ChunkPos.asLong(p.getX() >> 4, p.getZ() >> 4));
            var chunk = holder == null ? null : holder.getTickingChunk();
            var be = chunk == null ? null : chunk.getBlockEntity(p);
            return be instanceof org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122BlockEntity l ? l.legacy() : null;
        }
        var be = acc().getBlockEntity(p);
        if (be instanceof org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122BlockEntity l) {
            // in a generation region the block entity has no level yet: the generator's world makes the tile entity it fills
            return acc() instanceof net.minecraft.server.level.WorldGenRegion ? l.mcc$legacyForGeneration(this) : l.legacy();
        }
        return org.kylepitcock.legacyconnector.v1_12_2.bridge.TileViews1122.view(this, be); // the game's own block entities
    }

    /**
     * A populator that placed a block past its generation region (deferred, see {@link #deferOutsideRegion}) and
     * then fills its tile entity (Aether's bronze dungeon chests) gets a stand-in made by the block; when the block is placed, the
     * stand-in's data is loaded into the real tile entity.
     */
    private TileEntity deferredTile(net.minecraft.core.BlockPos p, BlockPos pos) {
        if (!(acc() instanceof net.minecraft.server.level.WorldGenRegion r) || shifted()) return null;
        Object tile = org.kylepitcock.legacyconnector.v1_7_10.bridge.DeferredGenWrites.tile(r.getLevel(), p, modernState -> {
            try {
                IBlockState state = StatesBridge1122.toLegacy(modernState);
                var block = StatesBridge1122.legacyBlock(modernState);
                if (state == null || block == null || !block.hasTileEntity(state)) return null;
                TileEntity te = block.createTileEntity(this, state);
                if (te != null) {
                    te.setWorld(this);
                    te.setPos(pos);
                }
                return te;
            } catch (RuntimeException | LinkageError e) {
                return null;
            }
        }, be -> {
            // the stand-in is looked up again: the populator may have replaced it by setTileEntity
            Object stand = org.kylepitcock.legacyconnector.v1_7_10.bridge.DeferredGenWrites.standIn(r.getLevel(), p);
            if (stand instanceof TileEntity te) attachStandIn(be, te);
        });
        return tile instanceof TileEntity te ? te : null;
    }

    private static void attachStandIn(net.minecraft.world.level.block.entity.BlockEntity be, TileEntity stand) {
        if (be instanceof org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122BlockEntity host) {
            host.mcc$loadFrom(stand);
        } else if (stand instanceof legacyconnector.v1_12_2.net.minecraft.tileentity.TileEntityLockableLoot loot) {
            // a game container (the vanilla chest of Aether's dungeons): the loot table or the items the populator stored
            var view = org.kylepitcock.legacyconnector.v1_12_2.bridge.TileViews1122.view(org.kylepitcock.legacyconnector.v1_12_2.bridge.WorldBridge1122.wrap(be.getLevel()), be);
            if (view instanceof legacyconnector.v1_12_2.net.minecraft.tileentity.TileEntityLockableLoot target) {
                if (loot.getLootTable() != null) {
                    long seed = loot.writeToNBT(new legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound()).getLong("LootTableSeed");
                    target.setLootTable(loot.getLootTable(), seed);
                } else {
                    int n = Math.min(loot.getSizeInventory(), target.getSizeInventory());
                    for (int i = 0; i < n; i++) {
                        var stack = loot.getStackInSlot(i);
                        if (stack != null && !stack.isEmpty()) target.setInventorySlotContents(i, stack);
                    }
                }
            }
        } else {
            return;
        }
        org.slf4j.LoggerFactory.getLogger("LegacyConnector/WorldGen").info("Deferred tile entity {} attached to the block entity at {}", stand.getClass().getName(), be.getBlockPos());
    }

    /** Puts a legacy tile entity at a position whose block hosts legacy tile entities (others have their own modern block entity). */
    public void setTileEntity(BlockPos pos, TileEntity tileEntity) {
        var p = modern(pos);
        if (acc() == null || tileEntity == null) return;
        if (outsideRegion(p)) {
            if (acc() instanceof net.minecraft.server.level.WorldGenRegion r) {
                if (org.kylepitcock.legacyconnector.v1_7_10.bridge.DeferredGenWrites.replaceStandIn(r.getLevel(), p, tileEntity)) {
                    tileEntity.setWorld(this);
                    tileEntity.setPos(pos);
                } else if (org.kylepitcock.legacyconnector.v1_7_10.bridge.DeferredGenWrites.pendingState(r.getLevel(), p) != null) {
                    deferredTile(p, pos); // makes the stand-in, then replaces it
                    org.kylepitcock.legacyconnector.v1_7_10.bridge.DeferredGenWrites.replaceStandIn(r.getLevel(), p, tileEntity);
                    tileEntity.setWorld(this);
                    tileEntity.setPos(pos);
                }
            }
            return;
        }
        var be = acc().getBlockEntity(p);
        if (be instanceof org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122BlockEntity host) {
            tileEntity.setPos(pos);
            host.mcc$setLegacy(tileEntity);
        }
    }

    public boolean addTileEntity(TileEntity tile) {
        if (tile == null || tile.getPos() == null) return false;
        setTileEntity(tile.getPos(), tile);
        mcc$tileListKey = Long.MIN_VALUE;
        return true;
    }

    public void addTileEntities(java.util.Collection<TileEntity> tiles) {
        for (TileEntity te : tiles) addTileEntity(te);
    }

    public void removeTileEntity(BlockPos pos) {
        var p = modern(pos);
        if (acc() == null || outsideRegion(p)) return;
        mcc$tileListKey = Long.MIN_VALUE;
        Level live = mcc$liveLevel();
        if (live != null) live.removeBlockEntity(p);
        else acc().getChunk(p).removeBlockEntity(p);
    }

    public void markTileEntityForRemoval(TileEntity tile) {
        if (tile != null && tile.getPos() != null) removeTileEntity(tile.getPos());
    }

    // ------------------------------------------------------------------ entities

    private static net.minecraft.world.entity.Entity modernOf(Entity e) {
        return e == null ? null : e.mcc$modern();
    }

    private static int spawnFailures;

    /**
     * Adds the entity to the world. A legacy entity is added through its modern counterpart; one the layer cannot host yet is not
     * added (logged, throttled).
     */
    public boolean spawnEntity(Entity entity) {
        if (entity == null || acc() == null) return false;
        var modern = modernOf(entity);
        if (modern == null) {
            modern = org.kylepitcock.legacyconnector.v1_12_2.bridge.WorldBridge1122.hostEntity(this, entity);
            if (modern == null) {
                if (spawnFailures++ < 5 || spawnFailures % 500 == 0) {
                    org.slf4j.LoggerFactory.getLogger("LegacyConnector/1.12.2").warn("Cannot spawn legacy entity {} yet ({} so far)", entity.getClass().getName(), spawnFailures);
                }
                return false;
            }
        }
        if (modern.isAddedToLevel() || modern.level() != level && modern.level() != null && modern.isAlive() && level != null && modern.level().getEntity(modern.getId()) == modern) {
            return false;
        }
        if (legacyconnector.v1_12_2.net.minecraft.entity.Entity.mcc$get$world(entity) == null) legacyconnector.v1_12_2.net.minecraft.entity.Entity.mcc$set$world(entity, this);
        mcc$entityListKey = Long.MIN_VALUE;
        // a client level refuses addFreshEntity (the server sends entities), but 1.12's WorldClient.spawnEntity added client-side entities
        // (Techguns' flying gibs of its gore death effect)
        if (acc() instanceof Level l && l.isClientSide()) return org.kylepitcock.legacyconnector.v1_12_2.bridge.WorldClient1122.spawnClientEntity(l, modern);
        boolean added = acc().addFreshEntity(modern);
        if (added && acc() instanceof net.minecraft.server.level.WorldGenRegion) rememberGenerated(modern);
        return added;
    }

    /**
     * Entities a legacy generator spawned into its generation region: the region keeps them as saved data of the proto chunk, but 1.12 generators
     * asked the world for entities in a box afterwards (Twilight Forest's tower wings test a new painting against the ones placed before it).
     * Per generator thread, the most recent ones.
     */
    private static final ThreadLocal<java.util.ArrayDeque<net.minecraft.world.entity.Entity>> GENERATED = ThreadLocal.withInitial(java.util.ArrayDeque::new);

    private static void rememberGenerated(net.minecraft.world.entity.Entity e) {
        var list = GENERATED.get();
        list.addLast(e);
        while (list.size() > 512) list.removeFirst();
    }

    public boolean addWeatherEffect(Entity entity) {
        boolean added = spawnEntity(entity);
        if (added) weatherEffects.add(entity);
        return added;
    }

    public void joinEntityInSurroundings(Entity entity) {
        spawnEntity(entity);
    }

    public void loadEntities(java.util.Collection<Entity> entities) {
        for (Entity e : entities) spawnEntity(e);
    }

    public void unloadEntities(java.util.Collection<Entity> entities) {
        for (Entity e : entities) removeEntityDangerously(e);
    }

    public void removeEntity(Entity entity) {
        var modern = modernOf(entity);
        // a player is never discarded: legacy code removes it from one world to put it into another (Galacticraft planet travel), see mcc$moveToWorld
        if (modern instanceof net.minecraft.server.level.ServerPlayer) return;
        if (modern != null) modern.discard();
        mcc$entityListKey = Long.MIN_VALUE;
        if (entity != null) legacyconnector.v1_12_2.net.minecraft.entity.Entity.mcc$set$isDead(entity, true);
    }

    public void removeEntityDangerously(Entity entity) {
        var modern = modernOf(entity);
        if (modern instanceof net.minecraft.server.level.ServerPlayer) return;
        if (modern != null) modern.discard();
        mcc$entityListKey = Long.MIN_VALUE;
        if (entity != null) legacyconnector.v1_12_2.net.minecraft.entity.Entity.mcc$set$isDead(entity, true);
    }

    public void onEntityAdded(Entity entity) {
    }

    public void onEntityRemoved(Entity entity) {
    }

    /** Modern entities tick themselves; legacy code asking for an update gets nothing extra. */
    public void updateEntity(Entity entity) {
    }

    public void updateEntityWithOptionalForce(Entity entity, boolean forceUpdate) {
    }

    public void updateEntities() {
    }

    public void setEntityState(Entity entity, byte state) {
        Level live = mcc$liveLevel();
        var modern = modernOf(entity);
        if (live == null || modern == null) return;
        // 1.12's hurt bytes (2 hurt, 33 thorns, 36 drowned, 37 burnt) made the client flash the entity red (hurtTime) and swing its limbs; 1.19.4
        // replaced them with the damage event packet, so a modern entity ignores them. Mods that deal damage their own way (Techguns' damage system
        // after cancelling LivingAttackEvent) send the byte themselves: it goes out as the damage event, unless a hosted legacy entity handles the
        // byte in its own handleStatusUpdate (it then reaches EntityLivingBase.handleStatusUpdate through super).
        if (modern instanceof net.minecraft.world.entity.LivingEntity living && legacyconnector.v1_12_2.net.minecraft.entity.EntityLivingBase.mcc$hurtSource(living, state) != null && !mcc$ownStatusHandler(modern)) {
            live.broadcastDamageEvent(modern, legacyconnector.v1_12_2.net.minecraft.entity.EntityLivingBase.mcc$hurtSource(living, state));
            return;
        }
        live.broadcastEntityEvent(modern, state);
    }

    private static boolean mcc$ownStatusHandler(net.minecraft.world.entity.Entity modern) {
        return modern instanceof org.kylepitcock.legacyconnector.v1_12_2.entity.Host1122 h && h.mcc$legacy() != null
                && org.kylepitcock.legacyconnector.v1_12_2.entity.Hosts1122.overrides(h.mcc$legacy().getClass(), "handleStatusUpdate", byte.class);
    }

    public Entity getEntityByID(int id) {
        Level live = mcc$liveLevel();
        if (live == null) return null;
        var e = live.getEntity(id);
        return e == null ? null : EntityBridge1122.wrap(e);
    }

    private List<net.minecraft.world.entity.Entity> modernEntities(net.minecraft.world.entity.Entity except, AxisAlignedBB bb) {
        if (bb != null && acc() instanceof net.minecraft.server.level.WorldGenRegion) {
            var box = bb.mcc$modern();
            List<net.minecraft.world.entity.Entity> found = new ArrayList<>();
            for (var e : GENERATED.get()) if (e != except && e.getBoundingBox().intersects(box) && visibleToLegacy(e)) found.add(e);
            return found;
        }
        Level live = mcc$liveLevel();
        if (live == null || bb == null) return List.of();
        if (live instanceof ServerLevel sl && !sl.getServer().isSameThread()) return List.of();
        return live.getEntities(except, bb.mcc$modern(), World::visibleToLegacy);
    }

    /** Item entities whose stack is empty (merged, removed next tick) are not reported: 1.12 never had empty item entities. */
    private static boolean visibleToLegacy(net.minecraft.world.entity.Entity e) {
        return !(e instanceof net.minecraft.world.entity.item.ItemEntity item) || !item.getItem().isEmpty();
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private List collectLegacyEntities(Class type, Entity except, net.minecraft.world.entity.Entity modernExcept, AxisAlignedBB bb,
            com.google.common.base.Predicate filter) {
        List<Object> out = new ArrayList<>();
        Level live = mcc$liveLevel();
        if (live == null || bb == null) return out;
        if (live instanceof ServerLevel sl && !sl.getServer().isSameThread()) return out;

        // Keep a snapshot in the result list, but leave Level's own filtered result empty.
        live.getEntities(modernExcept, bb.mcc$modern(), e -> {
            if (visibleToLegacy(e)) out.add(e);
            return false;
        });

        int write = 0;
        for (int read = 0; read < out.size(); read++) {
            Entity legacy = EntityBridge1122.wrap((net.minecraft.world.entity.Entity) out.get(read));
            if (legacy != null && legacy != except && type.isInstance(legacy) && (filter == null || filter.apply(legacy))) {
                out.set(write++, legacy);
            }
        }
        while (out.size() > write) out.remove(out.size() - 1);
        return out;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public List getEntitiesWithinAABB(Class type, AxisAlignedBB bb) {
        return getEntitiesWithinAABB(type, bb, null);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public List getEntitiesWithinAABB(Class type, AxisAlignedBB bb, com.google.common.base.Predicate filter) {
        return collectLegacyEntities(type, null, null, bb, filter);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public List getEntitiesWithinAABBExcludingEntity(Entity except, AxisAlignedBB bb) {
        return getEntitiesInAABBexcluding(except, bb, null);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public List getEntitiesInAABBexcluding(Entity except, AxisAlignedBB bb, com.google.common.base.Predicate filter) {
        return collectLegacyEntities(Entity.class, except, modernOf(except), bb, filter);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public List getEntities(Class type, com.google.common.base.Predicate filter) {
        List out = new ArrayList<>();
        for (Entity e : mcc$get$loadedEntityList(this)) {
            if (e != null && type.isInstance(e) && (filter == null || filter.apply(e))) out.add(e);
        }
        return out;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public List getPlayers(Class type, com.google.common.base.Predicate filter) {
        List out = new ArrayList<>();
        for (EntityPlayer p : mcc$get$playerEntities(this)) {
            if (type.isInstance(p) && (filter == null || filter.apply(p))) out.add(p);
        }
        return out;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public Entity findNearestEntityWithinAABB(Class type, AxisAlignedBB bb, Entity closestTo) {
        Entity best = null;
        double bestDist = Double.MAX_VALUE;
        var center = modernOf(closestTo);
        for (Object o : getEntitiesWithinAABB(type, bb)) {
            Entity e = (Entity) o;
            if (e == closestTo) continue;
            var m = modernOf(e);
            double d = center == null || m == null ? 0.0D : m.distanceToSqr(center);
            if (d <= bestDist) {
                best = e;
                bestDist = d;
            }
        }
        return best;
    }

    public int countEntities(Class<?> type) {
        int n = 0;
        for (Entity e : mcc$get$loadedEntityList(this)) if (type.isInstance(e)) n++;
        return n;
    }

    public int countEntities(legacyconnector.v1_12_2.net.minecraft.entity.EnumCreatureType type, boolean forSpawnCount) {
        if (!(mcc$liveLevel() instanceof ServerLevel sl)) return 0;
        var category = switch (type.name()) {
            case "MONSTER" -> net.minecraft.world.entity.MobCategory.MONSTER;
            case "CREATURE" -> net.minecraft.world.entity.MobCategory.CREATURE;
            case "AMBIENT" -> net.minecraft.world.entity.MobCategory.AMBIENT;
            case "WATER_CREATURE" -> net.minecraft.world.entity.MobCategory.WATER_CREATURE;
            default -> null; // a type a mod added with EnumHelper.addCreatureType: Forge counts by its creature class
        };
        if (category == null) {
            Class<?> creatureClass = type.getCreatureClass();
            int n = 0;
            if (creatureClass != null) for (Entity e : mcc$get$loadedEntityList(this)) if (creatureClass.isInstance(e)) n++;
            return n;
        }
        int n = 0;
        for (var e : sl.getAllEntities()) if (e.getType().getCategory() == category) n++;
        return n;
    }

    public boolean checkNoEntityCollision(AxisAlignedBB bb) {
        return checkNoEntityCollision(bb, null);
    }

    public boolean checkNoEntityCollision(AxisAlignedBB bb, Entity except) {
        Level live = mcc$liveLevel();
        if (live == null) return true;
        return live.isUnobstructed(modernOf(except), net.minecraft.world.phys.shapes.Shapes.create(bb.mcc$modern()));
    }

    private EntityPlayer legacyPlayer(net.minecraft.world.entity.player.Player p) {
        return p != null && EntityBridge1122.wrap(p) instanceof EntityPlayer legacy ? legacy : null;
    }

    public EntityPlayer getClosestPlayer(double x, double y, double z, double distance, boolean spectator) {
        if (acc() == null) return null;
        return legacyPlayer(acc().getNearestPlayer(x, y, z, distance, spectator));
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public EntityPlayer getClosestPlayer(double x, double y, double z, double distance, com.google.common.base.Predicate predicate) {
        EntityPlayer best = null;
        double bestDist = -1.0D;
        for (EntityPlayer p : mcc$get$playerEntities(this)) {
            if (predicate != null && !predicate.apply(p)) continue;
            var m = p.mcc$player();
            double d = m.distanceToSqr(x, y, z);
            if ((distance < 0.0D || d < distance * distance) && (bestDist == -1.0D || d < bestDist)) {
                bestDist = d;
                best = p;
            }
        }
        return best;
    }

    public EntityPlayer getClosestPlayerToEntity(Entity entity, double distance) {
        var m = modernOf(entity);
        return m == null ? null : getClosestPlayer(m.getX(), m.getY(), m.getZ(), distance, false);
    }

    public EntityPlayer getNearestPlayerNotCreative(Entity entity, double distance) {
        var m = modernOf(entity);
        return m == null ? null : getClosestPlayer(m.getX(), m.getY(), m.getZ(), distance, true);
    }

    public boolean isAnyPlayerWithinRangeAt(double x, double y, double z, double range) {
        return acc() != null && acc().hasNearbyAlivePlayer(x, y, z, range);
    }

    public EntityPlayer getNearestAttackablePlayer(Entity entity, double maxXZDistance, double maxYDistance) {
        var m = modernOf(entity);
        return m == null ? null : getNearestAttackablePlayer(m.getX(), m.getY(), m.getZ(), maxXZDistance, maxYDistance, null, null);
    }

    public EntityPlayer getNearestAttackablePlayer(BlockPos pos, double maxXZDistance, double maxYDistance) {
        return getNearestAttackablePlayer(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, maxXZDistance, maxYDistance, null, null);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public EntityPlayer getNearestAttackablePlayer(double x, double y, double z, double maxXZDistance, double maxYDistance,
            com.google.common.base.Function playerToDouble, com.google.common.base.Predicate predicate) {
        EntityPlayer best = null;
        double bestDist = -1.0D;
        for (EntityPlayer p : mcc$get$playerEntities(this)) {
            var m = p.mcc$player();
            if (m.getAbilities().invulnerable || !m.isAlive() || m.isSpectator()) continue;
            if (predicate != null && !predicate.apply(p)) continue;
            double d = m.distanceToSqr(x, m.getY(), z);
            double range = maxXZDistance;
            if (m.isShiftKeyDown()) range *= 0.8D;
            if (playerToDouble != null) {
                Object factor = playerToDouble.apply(p);
                if (factor instanceof Number n) range *= n.doubleValue();
            }
            if ((maxYDistance < 0.0D || Math.abs(m.getY() - y) < maxYDistance * maxYDistance) && (maxXZDistance < 0.0D || d < range * range)
                    && (bestDist == -1.0D || d < bestDist)) {
                bestDist = d;
                best = p;
            }
        }
        return best;
    }

    public EntityPlayer getPlayerEntityByName(String name) {
        if (level == null) return null;
        for (var p : level.players()) {
            if (p.getGameProfile().getName().equals(name)) return legacyPlayer(p);
        }
        return null;
    }

    public EntityPlayer getPlayerEntityByUUID(java.util.UUID uuid) {
        return level == null || uuid == null ? null : legacyPlayer(level.getPlayerByUUID(uuid));
    }

    public boolean isInsideWorldBorder(Entity entity) {
        var m = modernOf(entity);
        return level == null || m == null || level.getWorldBorder().isWithinBounds(m.getBoundingBox());
    }

    // ------------------------------------------------------------------ sounds and effects

    /** The modern sound of a legacy one: a vanilla event, or a mod sound by its name (the client resolves it from sounds.json). */
    private static net.minecraft.sounds.SoundEvent modernSound(SoundEvent sound) {
        if (sound == null) return null;
        if (sound.mcc$modern != null) return sound.mcc$modern;
        var name = sound.getSoundName() != null ? sound.getSoundName() : sound.getRegistryName();
        if (name == null) return null;
        sound.mcc$modern = net.minecraft.sounds.SoundEvent.createVariableRangeEvent(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                name.getNamespace(), name.getPath()));
        return sound.mcc$modern;
    }

    private static net.minecraft.sounds.SoundSource source(SoundCategory category) {
        if (category == null) return net.minecraft.sounds.SoundSource.MASTER;
        return switch (category) {
            case MASTER -> net.minecraft.sounds.SoundSource.MASTER;
            case MUSIC -> net.minecraft.sounds.SoundSource.MUSIC;
            case RECORDS -> net.minecraft.sounds.SoundSource.RECORDS;
            case WEATHER -> net.minecraft.sounds.SoundSource.WEATHER;
            case BLOCKS -> net.minecraft.sounds.SoundSource.BLOCKS;
            case HOSTILE -> net.minecraft.sounds.SoundSource.HOSTILE;
            case NEUTRAL -> net.minecraft.sounds.SoundSource.NEUTRAL;
            case PLAYERS -> net.minecraft.sounds.SoundSource.PLAYERS;
            case AMBIENT -> net.minecraft.sounds.SoundSource.AMBIENT;
            case VOICE -> net.minecraft.sounds.SoundSource.VOICE;
        };
    }

    public void playSound(EntityPlayer player, BlockPos pos, SoundEvent sound, SoundCategory category, float volume, float pitch) {
        playSound(player, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, sound, category, volume, pitch);
    }

    public void playSound(EntityPlayer player, double x, double y, double z, SoundEvent sound, SoundCategory category, float volume, float pitch) {
        Level live = mcc$liveLevel();
        var s = modernSound(sound);
        if (live == null || s == null) return;
        net.minecraft.world.entity.player.Player except = player == null ? null : player.mcc$player();
        live.playSound(except, x, y, z, s, source(category), volume, pitch);
    }

    /** Client only: plays the sound locally. */
    public void playSound(double x, double y, double z, SoundEvent sound, SoundCategory category, float volume, float pitch, boolean distanceDelay) {
        Level live = mcc$liveLevel();
        var s = modernSound(sound);
        if (live == null || s == null) return;
        live.playLocalSound(x, y, z, s, source(category), volume, pitch, distanceDelay);
    }

    public void playRecord(BlockPos pos, SoundEvent sound) {
    }

    /** Level event ids are the same as 1.12's; the block-break event's data is a block state id, translated. */
    private static int eventData(int type, int data) {
        if (type == 2001) {
            try {
                IBlockState state = Block.getStateById(data);
                return net.minecraft.world.level.block.Block.getId(StatesBridge1122.toModern(state));
            } catch (RuntimeException | LinkageError e) {
                return 0;
            }
        }
        return data;
    }

    public void playEvent(int type, BlockPos pos, int data) {
        playEvent(null, type, pos, data);
    }

    public void playEvent(EntityPlayer player, int type, BlockPos pos, int data) {
        for (IWorldEventListener l : mcc$listeners()) l.playEvent(player, type, pos, data);
        Level live = mcc$liveLevel();
        if (live == null) return;
        net.minecraft.world.entity.player.Player except = player == null ? null : player.mcc$player();
        if (type == 1010) {
            // 1.12's record event carried the disc's item id (0 stops); the modern one carries the jukebox song's registry id and stops with 1011.
            // Passed through, the item id named an unrelated song (id 0, the first song, is "11").
            if (data == 0) {
                live.levelEvent(except, 1011, modern(pos), 0);
                return;
            }
            int song = org.kylepitcock.legacyconnector.v1_12_2.bridge.Records1122.songId(live, data);
            if (song >= 0) live.levelEvent(except, 1010, modern(pos), song);
            return;
        }
        // 1.12 played door, trapdoor and gate sounds as level events; modern dropped them (and reuses 1011 to stop a record)
        net.minecraft.sounds.SoundEvent door = mcc$doorSound(type);
        if (door != null) {
            live.playSound(except, modern(pos), door, net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, live.random.nextFloat() * 0.1F + 0.9F);
            return;
        }
        live.levelEvent(except, type, modern(pos), eventData(type, data));
    }

    private static net.minecraft.sounds.SoundEvent mcc$doorSound(int type) {
        return switch (type) {
            case 1005 -> net.minecraft.sounds.SoundEvents.IRON_DOOR_OPEN;
            case 1011 -> net.minecraft.sounds.SoundEvents.IRON_DOOR_CLOSE;
            case 1006 -> net.minecraft.sounds.SoundEvents.WOODEN_DOOR_OPEN;
            case 1012 -> net.minecraft.sounds.SoundEvents.WOODEN_DOOR_CLOSE;
            case 1007 -> net.minecraft.sounds.SoundEvents.WOODEN_TRAPDOOR_OPEN;
            case 1013 -> net.minecraft.sounds.SoundEvents.WOODEN_TRAPDOOR_CLOSE;
            case 1008 -> net.minecraft.sounds.SoundEvents.FENCE_GATE_OPEN;
            case 1014 -> net.minecraft.sounds.SoundEvents.FENCE_GATE_CLOSE;
            case 1036 -> net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_CLOSE;
            case 1037 -> net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_OPEN;
            default -> null;
        };
    }

    public void playBroadcastSound(int id, BlockPos pos, int data) {
        Level live = mcc$liveLevel();
        if (live != null) live.globalLevelEvent(id, modern(pos), data);
    }

    public Explosion createExplosion(Entity entity, double x, double y, double z, float strength, boolean damagesTerrain) {
        return newExplosion(entity, x, y, z, strength, false, damagesTerrain);
    }

    public Explosion newExplosion(Entity entity, double x, double y, double z, float strength, boolean causesFire, boolean damagesTerrain) {
        Level live = mcc$liveLevel();
        if (live == null) return new Explosion(this, entity, x, y, z, strength, causesFire, damagesTerrain);
        var modern = live.explode(modernOf(entity), x, y, z, strength, causesFire,
                damagesTerrain ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE);
        return Explosion.mcc$of(this, entity, modern);
    }

    public void makeFireworks(double x, double y, double z, double motionX, double motionY, double motionZ,
            legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound compound) {
        // 1.12's WorldClient starts the burst (World itself does nothing); mods call it for their own firework effects, e.g. attack visuals
        if (!isRemote || compound == null) return;
        legacyconnector.v1_12_2.net.minecraft.client.Minecraft mc = legacyconnector.v1_12_2.net.minecraft.client.Minecraft.getMinecraft();
        new legacyconnector.v1_12_2.net.minecraft.client.particle.ParticleFirework.Starter(this, x, y, z, motionX, motionY, motionZ,
                mc == null ? null : mc.effectRenderer, compound);
    }

    // ------------------------------------------------------------------ time and weather

    public long getSeed() {
        if (acc() instanceof WorldGenLevel g) return g.getSeed();
        return level instanceof ServerLevel sl ? sl.getSeed() : mcc$get$worldInfo(this).getSeed();
    }

    public long getTotalWorldTime() {
        return level == null ? 0L : level.getGameTime();
    }

    public long getWorldTime() {
        return level == null ? 0L : level.getDayTime();
    }

    public void setWorldTime(long time) {
        if (level instanceof ServerLevel sl) sl.setDayTime(time);
    }

    public void setTotalWorldTime(long time) {
        mcc$get$worldInfo(this).setWorldTotalTime(time);
    }

    public boolean isDaytime() {
        return level != null && level.isDay();
    }

    public boolean isDaytimeNow() {
        return isDaytime();
    }

    public float getCelestialAngle(float partialTicks) {
        return level == null ? 0.0F : level.getTimeOfDay(partialTicks);
    }

    public float getCelestialAngleRadians(float partialTicks) {
        return getCelestialAngle(partialTicks) * (float) (Math.PI * 2D);
    }

    public int getMoonPhase() {
        return level == null ? 0 : level.getMoonPhase();
    }

    public float getCurrentMoonPhaseFactor() {
        return mcc$get$provider(this).getCurrentMoonPhaseFactor();
    }

    public float getCurrentMoonPhaseFactorBody() {
        return WorldProvider.MOON_PHASE_FACTORS[getMoonPhase()];
    }

    public float getSunBrightnessFactor(float partialTicks) {
        float f = getCelestialAngle(partialTicks);
        float f1 = 1.0F - ((float) Math.cos(f * (Math.PI * 2D)) * 2.0F + 0.5F);
        f1 = Math.max(0.0F, Math.min(1.0F, f1));
        f1 = 1.0F - f1;
        f1 = (float) (f1 * (1.0D - getRainStrength(partialTicks) * 5.0F / 16.0D));
        f1 = (float) (f1 * (1.0D - getThunderStrength(partialTicks) * 5.0F / 16.0D));
        return f1;
    }

    public float getSunBrightness(float partialTicks) {
        return mcc$get$provider(this).getSunBrightness(partialTicks);
    }

    public float getSunBrightnessBody(float partialTicks) {
        return getSunBrightnessFactor(partialTicks) * 0.8F + 0.2F;
    }

    public float getStarBrightness(float partialTicks) {
        return mcc$get$provider(this).getStarBrightness(partialTicks);
    }

    public float getStarBrightnessBody(float partialTicks) {
        float f = getCelestialAngle(partialTicks);
        float f1 = 1.0F - ((float) Math.cos(f * (Math.PI * 2D)) * 2.0F + 0.25F);
        f1 = Math.max(0.0F, Math.min(1.0F, f1));
        return f1 * f1 * 0.5F;
    }

    public Vec3d getSkyColor(Entity camera, float partialTicks) {
        return mcc$get$provider(this).getSkyColor(camera, partialTicks);
    }

    public Vec3d getSkyColorBody(Entity camera, float partialTicks) {
        if (level != null && level.isClientSide()) {
            var m = modernOf(camera);
            var at = m != null ? m.position() : net.minecraft.world.phys.Vec3.ZERO;
            return Vec3d.mcc$of(org.kylepitcock.legacyconnector.v1_12_2.bridge.WorldClient1122.skyColor(level, at, partialTicks));
        }
        return new Vec3d(0.47D, 0.65D, 1.0D);
    }

    public Vec3d getCloudColour(float partialTicks) {
        return mcc$get$provider(this).getCloudColor(partialTicks);
    }

    public Vec3d getCloudColorBody(float partialTicks) {
        if (level != null && level.isClientSide()) return Vec3d.mcc$of(org.kylepitcock.legacyconnector.v1_12_2.bridge.WorldClient1122.cloudColor(level, partialTicks));
        return new Vec3d(1.0D, 1.0D, 1.0D);
    }

    public Vec3d getFogColor(float partialTicks) {
        return mcc$get$provider(this).getFogColor(getCelestialAngle(partialTicks), partialTicks);
    }

    public double getHorizon() {
        return mcc$get$provider(this).getHorizon();
    }

    public boolean isRaining() {
        return level != null && level.isRaining();
    }

    public boolean isThundering() {
        return level != null && level.isThundering();
    }

    public boolean isRainingAt(BlockPos pos) {
        return level != null && !(acc() instanceof net.minecraft.server.level.WorldGenRegion) && level.isRainingAt(modern(pos));
    }

    public float getRainStrength(float delta) {
        return level == null ? 0.0F : level.getRainLevel(delta);
    }

    public void setRainStrength(float strength) {
        if (level != null) level.setRainLevel(strength);
    }

    public float getThunderStrength(float delta) {
        return level == null ? 0.0F : level.getThunderLevel(delta);
    }

    public void setThunderStrength(float strength) {
        if (level != null) level.setThunderLevel(strength);
    }

    public boolean isBlockinHighHumidity(BlockPos pos) {
        return mcc$get$provider(this).isBlockHighHumidity(pos);
    }

    public boolean canBlockFreezeWater(BlockPos pos) {
        return canBlockFreeze(pos, false);
    }

    public boolean canBlockFreezeNoWater(BlockPos pos) {
        return canBlockFreeze(pos, true);
    }

    public boolean canBlockFreeze(BlockPos pos, boolean noWaterAdj) {
        return mcc$get$provider(this).canBlockFreeze(pos, noWaterAdj);
    }

    public boolean canBlockFreezeBody(BlockPos pos, boolean noWaterAdj) {
        if (level == null) return false;
        var p = modern(pos);
        return acc().getBiome(p).value().shouldFreeze(acc(), p, !noWaterAdj);
    }

    public boolean canSnowAt(BlockPos pos, boolean checkLight) {
        return mcc$get$provider(this).canSnowAt(pos, checkLight);
    }

    public boolean canSnowAtBody(BlockPos pos, boolean checkLight) {
        if (level == null) return false;
        var p = modern(pos);
        return org.kylepitcock.legacyconnector.v1_12_2.bridge.CoremodSites1122.worldAnswer(
                org.kylepitcock.legacyconnector.v1_12_2.bridge.CoremodSites1122.SNOW_AT, this, pos, acc().getBiome(p).value().shouldSnow(acc(), p));
    }

    public void updateWeatherBody() {
    }

    public void calculateInitialWeatherBody() {
    }

    public int getLastLightningBolt() {
        return lastLightningBolt;
    }

    public void setLastLightningBolt(int ticks) {
        lastLightningBolt = ticks;
    }

    public java.util.Calendar getCurrentDate() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        if (getTotalWorldTime() % 600L == 0L) c.setTimeInMillis(System.currentTimeMillis());
        return c;
    }

    // ------------------------------------------------------------------ world properties

    public int getDifficultyId() {
        return level == null ? 2 : level.getDifficulty().getId();
    }

    public EnumDifficulty getDifficulty() {
        return level == null ? EnumDifficulty.NORMAL : EnumDifficulty.mcc$of(level.getDifficulty());
    }

    public DifficultyInstance getDifficultyForLocation(BlockPos pos) {
        if (acc() == null) return new DifficultyInstance(EnumDifficulty.NORMAL, 0L, 0L, 0.0F);
        return DifficultyInstance.mcc$of(acc().getCurrentDifficultyAt(modern(pos)));
    }

    public GameRules getGameRules() {
        return level == null ? new GameRules() : GameRules.mcc$of(level.getGameRules(), level.getServer());
    }

    public legacyconnector.v1_12_2.net.minecraft.world.storage.WorldInfo getWorldInfo() {
        return mcc$get$worldInfo(this);
    }

    public WorldProvider getProvider() {
        return mcc$get$provider(this);
    }

    public String getProviderName() {
        return getChunkProvider().makeString();
    }

    public legacyconnector.v1_12_2.net.minecraft.server.MinecraftServer getMinecraftServer() {
        return level != null && level.getServer() != null ? legacyconnector.v1_12_2.net.minecraft.server.MinecraftServer.mcc$instance() : null;
    }

    public legacyconnector.v1_12_2.net.minecraft.world.storage.ISaveHandler getSaveHandler() {
        return mcc$get$saveHandler(this);
    }

    public legacyconnector.v1_12_2.net.minecraft.world.border.WorldBorder getWorldBorder() {
        return legacyconnector.v1_12_2.net.minecraft.world.border.WorldBorder.mcc$of(level == null ? null : level.getWorldBorder());
    }

    public int getSeaLevel() {
        return seaLevel;
    }

    public void setSeaLevel(int seaLevel) {
        this.seaLevel = seaLevel;
    }

    public int getHeight() {
        // the shifted pass sees the column moved down by its shift (legacy y 0 = modern -64): its top is the modern top minus the shift
        // (384, not 320: veins stopped at modern 256, CustomOreGen #295)
        return acc() == null ? 256 : acc().getMaxBuildHeight() - SHIFT.get()[0];
    }

    /** Whether this thread runs a shifted pass (the provider reports the shifted height only then). */
    public static boolean mcc$inShiftedPass() {
        return shifted();
    }

    public int getActualHeight() {
        return mcc$get$provider(this).isNether() ? 128 : getHeight();
    }

    public BlockPos getSpawnPoint() {
        if (level == null) return new BlockPos(0, 64, 0);
        return BlockPos.mcc$of(level.getSharedSpawnPos());
    }

    public void setSpawnPoint(BlockPos pos) {
        if (level instanceof ServerLevel sl) sl.setDefaultSpawnPos(modern(pos), 0.0F);
    }

    public boolean isSpawnChunk(int x, int z) {
        BlockPos spawn = getSpawnPoint();
        int dx = x * 16 + 8 - spawn.getX();
        int dz = z * 16 + 8 - spawn.getZ();
        return dx >= -128 && dx <= 128 && dz >= -128 && dz <= 128;
    }

    public java.util.Random setRandomSeed(int seedX, int seedY, int seedZ) {
        long seed = seedX * 341873128712L + seedY * 132897987541L + getSeed() + seedZ;
        rand.setSeed(seed);
        return rand;
    }

    public legacyconnector.v1_12_2.net.minecraft.world.biome.BiomeProvider getBiomeProvider() {
        var provided = mcc$get$provider(this).getBiomeProvider();
        return provided != null ? provided : legacyconnector.v1_12_2.net.minecraft.world.biome.BiomeProvider.mcc$of(this);
    }

    // ------------------------------------------------------------------ chunks and storage

    public Chunk getChunk(BlockPos pos) {
        return getChunk(pos.getX() >> 4, pos.getZ() >> 4);
    }

    /** A view of the chunk, loaded if needed on the server thread; elsewhere only an available chunk (an empty one otherwise). */
    public Chunk getChunk(int chunkX, int chunkZ) {
        return getChunkProvider().provideChunk(chunkX, chunkZ);
    }

    public legacyconnector.v1_12_2.net.minecraft.world.chunk.IChunkProvider getChunkProvider() {
        return mcc$serverChunkProvider();
    }

    /** One provider per world, as in 1.12 (mods keep it and read its fields). */
    public legacyconnector.v1_12_2.net.minecraft.world.gen.ChunkProviderServer mcc$serverChunkProvider() {
        var provider = mcc$chunkProvider;
        if (provider == null) mcc$chunkProvider = provider = new legacyconnector.v1_12_2.net.minecraft.world.gen.ChunkProviderServer(this);
        return provider;
    }

    public boolean isChunkGeneratedAt(int x, int z) {
        return mcc$serverChunkProvider().isChunkGeneratedAt(x, z);
    }

    public legacyconnector.v1_12_2.net.minecraft.world.storage.MapStorage getMapStorage() {
        return legacyconnector.v1_12_2.net.minecraft.world.storage.MapStorage.mcc$of(level instanceof ServerLevel s ? s.getServer().overworld() : null);
    }

    public legacyconnector.v1_12_2.net.minecraft.world.storage.MapStorage getPerWorldStorage() {
        return legacyconnector.v1_12_2.net.minecraft.world.storage.MapStorage.mcc$of(level instanceof ServerLevel s ? s : null);
    }

    public void setData(String dataID, legacyconnector.v1_12_2.net.minecraft.world.storage.WorldSavedData worldSavedDataIn) {
        getMapStorage().setData(dataID, worldSavedDataIn);
    }

    public legacyconnector.v1_12_2.net.minecraft.world.storage.WorldSavedData loadData(Class<? extends legacyconnector.v1_12_2.net.minecraft.world.storage.WorldSavedData> clazz,
            String dataID) {
        return getMapStorage().getOrLoadData(clazz, dataID);
    }

    public int getUniqueDataId(String key) {
        return getMapStorage().getUniqueDataId(key);
    }

    public com.google.common.collect.ImmutableSetMultimap<legacyconnector.v1_12_2.net.minecraft.util.math.ChunkPos, legacyconnector.v1_12_2.net.minecraftforge.common.ForgeChunkManager.Ticket> getPersistentChunks() {
        return legacyconnector.v1_12_2.net.minecraftforge.common.ForgeChunkManager.getPersistentChunksFor(this);
    }

    public java.util.Iterator<Chunk> getPersistentChunkIterable(java.util.Iterator<Chunk> chunkIterator) {
        return chunkIterator;
    }

    /** The nearest structure of a 1.12 name (Stronghold, Village, Mansion...), found by the modern game; null when none. */
    public BlockPos findNearestStructure(String structureName, BlockPos position, boolean findUnexplored) {
        if (!(mcc$liveLevel() instanceof ServerLevel sl) || !sl.getServer().isSameThread()) return null;
        var tag = org.kylepitcock.legacyconnector.v1_12_2.bridge.WorldBridge1122.structureTag(structureName);
        if (tag == null) return null;
        var found = sl.findNearestMapStructure(tag, modern(position), 100, findUnexplored);
        return found == null ? null : BlockPos.mcc$of(found);
    }

    private volatile java.util.Map<legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation,
            legacyconnector.v1_12_2.net.minecraftforge.common.capabilities.ICapabilityProvider> mcc$worldCaps;

    /** The view that owns the capabilities of this world: the level's own view (a generation region's view shares it). */
    private World mcc$capsOwner() {
        if (level == null) return this;
        World w = org.kylepitcock.legacyconnector.v1_12_2.bridge.WorldBridge1122.wrap(level);
        return w == null ? this : w;
    }

    /** Forge: AttachCapabilitiesEvent for the world (mods keep per-world data in capabilities, e.g. The Midnight's biome layers), posted on first use. */
    private java.util.Map<legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation,
            legacyconnector.v1_12_2.net.minecraftforge.common.capabilities.ICapabilityProvider> mcc$worldCaps() {
        var caps = mcc$worldCaps;
        if (caps != null) return caps;
        synchronized (this) {
            caps = mcc$worldCaps;
            if (caps != null) return caps;
            caps = new java.util.LinkedHashMap<>();
            mcc$worldCaps = caps; // set first: a handler asking for a capability of its own world must not recurse
            var bus = legacyconnector.v1_12_2.net.minecraftforge.common.MinecraftForge.EVENT_BUS;
            if (!bus.mcc$hasListeners(legacyconnector.v1_12_2.net.minecraftforge.event.AttachCapabilitiesEvent.class)) return caps;
            try {
                var event = new legacyconnector.v1_12_2.net.minecraftforge.event.AttachCapabilitiesEvent<World>(World.class, this);
                bus.post(event);
                caps.putAll(event.getCapabilities());
            } catch (RuntimeException | LinkageError e) {
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/Worlds1122").warn("Attaching capabilities to the world failed: {}", e.toString());
            }
            return caps;
        }
    }

    public boolean hasCapability(legacyconnector.v1_12_2.net.minecraftforge.common.capabilities.Capability<?> capability, EnumFacing facing) {
        if (capability == null) return false;
        World owner = mcc$capsOwner();
        if (owner != this) return owner.hasCapability(capability, facing);
        for (var p : mcc$worldCaps().values()) {
            if (p.hasCapability(capability, facing)) return true;
        }
        return false;
    }

    public <T> T getCapability(legacyconnector.v1_12_2.net.minecraftforge.common.capabilities.Capability<T> capability, EnumFacing facing) {
        if (capability == null) return null;
        World owner = mcc$capsOwner();
        if (owner != this) return owner.getCapability(capability, facing);
        for (var p : mcc$worldCaps().values()) {
            T t = p.getCapability(capability, facing);
            if (t != null) return t;
        }
        return null;
    }

    // ------------------------------------------------------------------ the server loop (run by the modern game)

    public World init() {
        return this;
    }

    public void initialize(WorldSettings settings) {
    }

    public void tick() {
    }

    public boolean tickUpdates(boolean runAllPending) {
        return false;
    }

    public void checkSessionLock() {
    }

    public void sendQuittingDisconnectingPacket() {
    }

    public void setInitialSpawnLocation() {
    }

    public void setAllowedSpawnTypes(boolean hostile, boolean peaceful) {
    }

    public void updateAllPlayersSleepingFlag() {
    }

    public String getDebugLoadedEntities() {
        return "All: " + mcc$get$loadedEntityList(this).size();
    }

    public List<Entity> getLoadedEntityList() {
        return mcc$get$loadedEntityList(this);
    }

    public legacyconnector.v1_12_2.net.minecraft.crash.CrashReportCategory addWorldInfoToCrashReport(legacyconnector.v1_12_2.net.minecraft.crash.CrashReport report) {
        return report.makeCategoryDepth("Affected level", 1);
    }

    // ------------------------------------------------------------------ area W: listeners, particles, ray traces

    /** The registered {@link IWorldEventListener}s (a snapshot: listeners may remove themselves while called). */
    public List<IWorldEventListener> mcc$listeners() {
        if (eventListeners.isEmpty()) return java.util.Collections.emptyList();
        List<IWorldEventListener> out = new ArrayList<>();
        synchronized (eventListeners) {
            for (Object o : eventListeners) if (o instanceof IWorldEventListener l) out.add(l);
        }
        return out;
    }

    public void addEventListener(IWorldEventListener listener) {
        if (listener == null) return;
        synchronized (eventListeners) {
            eventListeners.add(listener);
        }
    }

    public void removeEventListener(IWorldEventListener listener) {
        synchronized (eventListeners) {
            eventListeners.remove(listener);
        }
    }

    /**
     * A particle effect. As in 1.12 it is only drawn by a client world (a server world's call reaches its listeners and nothing
     * else; servers send particles with {@code WorldServer.spawnParticle(type, x, y, z, count, ...)}).
     */
    public void spawnParticle(legacyconnector.v1_12_2.net.minecraft.util.EnumParticleTypes type, double x, double y, double z, double xSpeed, double ySpeed,
            double zSpeed, int... parameters) {
        mcc$particle(type, type != null && type.getShouldIgnoreRange(), false, x, y, z, xSpeed, ySpeed, zSpeed, parameters);
    }

    public void spawnParticle(legacyconnector.v1_12_2.net.minecraft.util.EnumParticleTypes type, boolean ignoreRange, double x, double y, double z, double xSpeed,
            double ySpeed, double zSpeed, int... parameters) {
        mcc$particle(type, type != null && type.getShouldIgnoreRange() || ignoreRange, false, x, y, z, xSpeed, ySpeed, zSpeed, parameters);
    }

    public void spawnAlwaysVisibleParticle(int id, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed, int... parameters) {
        mcc$particle(legacyconnector.v1_12_2.net.minecraft.util.EnumParticleTypes.getParticleFromId(id), false, true, x, y, z, xSpeed, ySpeed, zSpeed,
                parameters);
    }

    private void mcc$particle(legacyconnector.v1_12_2.net.minecraft.util.EnumParticleTypes type, boolean ignoreRange, boolean always, double x, double y,
            double z, double xSpeed, double ySpeed, double zSpeed, int... parameters) {
        if (type == null) return;
        // renderers that spawn particles while they draw run a second time in Iris's shadow pass (client only: the flag is global)
        if (isRemote && org.kylepitcock.legacyconnector.compat.IrisState.compatShadowPass()) return;
        for (IWorldEventListener l : mcc$listeners()) {
            if (always) l.spawnParticle(type.getParticleID(), ignoreRange, true, x, y, z, xSpeed, ySpeed, zSpeed, parameters);
            else l.spawnParticle(type.getParticleID(), ignoreRange, x, y, z, xSpeed, ySpeed, zSpeed, parameters);
        }
        Level live = mcc$liveLevel();
        if (live == null || !live.isClientSide()) return;
        try {
            var options = type.mcc$modern(xSpeed, ySpeed, zSpeed, parameters == null ? new int[0] : parameters);
            if (options == null) return;
            boolean color = type.mcc$speedIsColor();
            double vx = color ? 0 : xSpeed, vy = color ? 0 : ySpeed, vz = color ? 0 : zSpeed;
            if (always) live.addAlwaysVisibleParticle(options, ignoreRange, x, y, z, vx, vy, vz);
            else live.addParticle(options, ignoreRange, x, y, z, vx, vy, vz);
        } catch (RuntimeException | LinkageError e) {
            // a particle the modern game cannot build (unknown block state): nothing is drawn
        }
    }

    public legacyconnector.v1_12_2.net.minecraft.util.math.RayTraceResult rayTraceBlocks(Vec3d start, Vec3d end) {
        return rayTraceBlocks(start, end, false, false, false);
    }

    public legacyconnector.v1_12_2.net.minecraft.util.math.RayTraceResult rayTraceBlocks(Vec3d start, Vec3d end, boolean stopOnLiquid) {
        return rayTraceBlocks(start, end, stopOnLiquid, false, false);
    }

    /**
     * The first block a line hits. {@code stopOnLiquid} also hits still liquid (1.12 stopped on source blocks only);
     * {@code ignoreBlockWithoutBoundingBox} skips blocks without a collision box (else their selection outline counts). With
     * {@code returnLastUncollidableBlock} a miss reports the end of the line as a MISS result, else a miss is null.
     */
    public legacyconnector.v1_12_2.net.minecraft.util.math.RayTraceResult rayTraceBlocks(Vec3d start, Vec3d end, boolean stopOnLiquid,
            boolean ignoreBlockWithoutBoundingBox, boolean returnLastUncollidableBlock) {
        if (start == null || end == null || acc() == null) return null;
        if (Double.isNaN(start.x) || Double.isNaN(start.y) || Double.isNaN(start.z) || Double.isNaN(end.x) || Double.isNaN(end.y) || Double.isNaN(end.z)) {
            return null;
        }
        var context = new net.minecraft.world.level.ClipContext(start.mcc$modern(), end.mcc$modern(),
                ignoreBlockWithoutBoundingBox ? net.minecraft.world.level.ClipContext.Block.COLLIDER : net.minecraft.world.level.ClipContext.Block.OUTLINE,
                stopOnLiquid ? net.minecraft.world.level.ClipContext.Fluid.SOURCE_ONLY : net.minecraft.world.level.ClipContext.Fluid.NONE,
                net.minecraft.world.phys.shapes.CollisionContext.empty());
        net.minecraft.world.phys.BlockHitResult hit;
        try {
            hit = acc().clip(context);
        } catch (RuntimeException e) {
            return null;
        }
        Vec3d at = new Vec3d(hit.getLocation().x, hit.getLocation().y, hit.getLocation().z);
        EnumFacing side = EnumFacing.byIndex(hit.getDirection().get3DDataValue());
        BlockPos pos = new BlockPos(hit.getBlockPos().getX(), hit.getBlockPos().getY(), hit.getBlockPos().getZ());
        if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS) {
            return returnLastUncollidableBlock
                    ? new legacyconnector.v1_12_2.net.minecraft.util.math.RayTraceResult(legacyconnector.v1_12_2.net.minecraft.util.math.RayTraceResult.Type.MISS, at, side, pos)
                    : null;
        }
        // 1.12 asked each block's collisionRayTrace: a block with a ray tracer of its own (Thermal Dynamics' ducts pick their arms, servos and covers
        // through it) hands back its own hit with the sub-hit index its code reads afterwards
        if (!OWN_RAY_TRACE.get()) {
            try {
                IBlockState hitState = StatesBridge1122.toLegacy(mcc$state(hit.getBlockPos()));
                if (hitState != null && org.kylepitcock.legacyconnector.v1_12_2.adapter.Legacy1122Block.mcc$tracesOwnRays(hitState.getBlock())) {
                    OWN_RAY_TRACE.set(Boolean.TRUE);
                    try {
                        var own = hitState.getBlock().collisionRayTrace(hitState, this, pos, start, end);
                        if (own != null) return own;
                    } finally {
                        OWN_RAY_TRACE.set(Boolean.FALSE);
                    }
                }
            } catch (RuntimeException | LinkageError e) {
                // the modern hit stands
            }
        }
        return new legacyconnector.v1_12_2.net.minecraft.util.math.RayTraceResult(at, side, pos);
    }

    private static final ThreadLocal<Boolean> OWN_RAY_TRACE = ThreadLocal.withInitial(() -> Boolean.FALSE);

    /** The server's loot tables (one manager for all worlds, as in 1.12); null on a client or detached world. */
    public legacyconnector.v1_12_2.net.minecraft.world.storage.loot.LootTableManager getLootTableManager() {
        return level == null || level.getServer() == null ? null
                : legacyconnector.v1_12_2.net.minecraft.world.storage.loot.LootTableManager.mcc$of(level.getServer());
    }

    /** The world's scoreboard (area F; the server's on a server, the client's on a client). */
    public legacyconnector.v1_12_2.net.minecraft.scoreboard.Scoreboard getScoreboard() {
        var level = mcc$level();
        return level == null ? null : legacyconnector.v1_12_2.net.minecraft.scoreboard.Scoreboard.mcc$of(level.getScoreboard());
    }

    // ------------------------------------------------------------------ villages (area E, 1.12.2)

    @Deprecated
    public legacyconnector.v1_12_2.net.minecraft.village.VillageCollection villageCollection;
    private legacyconnector.v1_12_2.net.minecraft.village.VillageCollection mcc$villages;

    /** The world's villages (the modern villages found through their meeting points). */
    public legacyconnector.v1_12_2.net.minecraft.village.VillageCollection getVillageCollection() {
        if (mcc$villages == null) mcc$villages = new legacyconnector.v1_12_2.net.minecraft.village.VillageCollection(this);
        return mcc$villages;
    }

    public static legacyconnector.v1_12_2.net.minecraft.village.VillageCollection mcc$get$villageCollection(World w) {
        return w.getVillageCollection();
    }

    public static void mcc$set$villageCollection(World w, legacyconnector.v1_12_2.net.minecraft.village.VillageCollection v) {
        if (v != null) {
            v.setWorldsForAll(w);
            w.mcc$villages = v;
        }
    }

    /** Sends a packet to the server: only a client world does ({@code WorldClient}); a server world has nowhere to send it. */
    public void sendPacketToServer(legacyconnector.v1_12_2.net.minecraft.network.Packet<?> packet) {
    }

    public Chunk getChunkFromBlockCoords(BlockPos pos) {
        return getChunk(pos);
    }

    public Chunk getChunkFromChunkCoords(int chunkX, int chunkZ) {
        return getChunk(chunkX, chunkZ);
    }

    /** Whether the block at the position is water (Forge). */
    public boolean isWater(BlockPos pos) {
        return acc() != null && acc().getFluidState(new net.minecraft.core.BlockPos(pos.getX(), pos.getY(), pos.getZ())).is(net.minecraft.tags.FluidTags.WATER);
    }

    /** The scheduled block ticks of a chunk (removed from the schedule when {@code remove}), as legacy tick entries. */
    public List<NextTickListEntry> getPendingBlockUpdates(Chunk chunk, boolean remove) {
        if (chunk == null) return null;
        int x = chunk.x << 4, z = chunk.z << 4;
        return getPendingBlockUpdates(new legacyconnector.v1_12_2.net.minecraft.world.gen.structure.StructureBoundingBox(x, 0, z, x + 16, 256, z + 16), remove);
    }

    public List<NextTickListEntry> getPendingBlockUpdates(legacyconnector.v1_12_2.net.minecraft.world.gen.structure.StructureBoundingBox box, boolean remove) {
        if (!(mcc$liveLevel() instanceof ServerLevel s) || box == null) return null;
        var area = net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(new net.minecraft.core.Vec3i(box.minX, box.minY, box.minZ),
                new net.minecraft.core.Vec3i(box.maxX - 1, box.maxY - 1, box.maxZ - 1));
        List<NextTickListEntry> out = new ArrayList<>();
        long now = s.getGameTime();
        try {
            var field = net.minecraft.world.ticks.LevelTicks.class.getDeclaredField("allContainers");
            field.setAccessible(true);
            @SuppressWarnings("unchecked")
            var containers = (it.unimi.dsi.fastutil.longs.Long2ObjectMap<net.minecraft.world.ticks.LevelChunkTicks<net.minecraft.world.level.block.Block>>) field.get(s.getBlockTicks());
            for (var e : containers.long2ObjectEntrySet()) {
                var cp = new net.minecraft.world.level.ChunkPos(e.getLongKey());
                if (cp.getMaxBlockX() < box.minX || cp.getMinBlockX() >= box.maxX || cp.getMaxBlockZ() < box.minZ || cp.getMinBlockZ() >= box.maxZ) continue;
                var ticks = e.getValue();
                List<net.minecraft.world.ticks.ScheduledTick<net.minecraft.world.level.block.Block>> matched = new ArrayList<>();
                ticks.getAll().forEach(t -> {
                    if (area.isInside(t.pos())) matched.add(t);
                });
                for (var t : matched) {
                    var legacyBlock = StatesBridge1122.legacyBlock(t.type().defaultBlockState());
                    NextTickListEntry entry = new NextTickListEntry(BlockPos.mcc$of(t.pos()), legacyBlock);
                    entry.setScheduledTime(t.triggerTick());
                    entry.setPriority(t.priority().getValue());
                    out.add(entry);
                }
                if (remove && !matched.isEmpty()) ticks.removeIf(t -> area.isInside(t.pos()));
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            return out;
        }
        return out;
    }

    /** Scheduled block updates run at once instead of after their delay (world generation sets it). */
    public boolean scheduledUpdatesAreImmediate;

    // ---- gap batch: members mods reach that only linked to a placeholder (kept together at the end)

    /** 1.12 rolled the first weather of a new world here; the modern level keeps its stored weather, so this only runs the mod hook. */
    public void calculateInitialWeather() {
        calculateInitialWeatherBody();
    }

    /** Phantom: redirected to {@code mcc$get$unloadedEntityList}: entities a mod adds are taken out of the world. */
    @Deprecated
    public List<Entity> unloadedEntityList;

    public static List<Entity> mcc$get$unloadedEntityList(World w) {
        return new ArrayList<>() {
            @Override
            public boolean add(Entity entity) {
                if (entity != null) w.removeEntity(entity);
                return entity != null;
            }

            @Override
            public boolean addAll(java.util.Collection<? extends Entity> entities) {
                for (Entity e : entities) add(e);
                return !entities.isEmpty();
            }
        };
    }

    /** Phantom: redirected to {@link #mcc$get$tileEntitiesToBeRemoved}: tile entities a mod adds are removed from the world. */
    @Deprecated
    public List<TileEntity> tileEntitiesToBeRemoved;
    private List<TileEntity> mcc$removals;

    public static List<TileEntity> mcc$get$tileEntitiesToBeRemoved(World w) {
        if (w.mcc$removals == null) w.mcc$removals = new RemovalQueue(w);
        return w.mcc$removals;
    }

    /** 1.12's list of tile entities to remove after the tick: adding one removes it from the world at once (the modern game has no deferred list). */
    private static final class RemovalQueue extends ArrayList<TileEntity> {
        private final World world;

        RemovalQueue(World world) {
            this.world = world;
        }

        @Override
        public boolean add(TileEntity tile) {
            if (tile != null) world.markTileEntityForRemoval(tile);
            return tile != null;
        }

        @Override
        public boolean addAll(java.util.Collection<? extends TileEntity> tiles) {
            for (TileEntity t : tiles) add(t);
            return !tiles.isEmpty();
        }
    }
}
