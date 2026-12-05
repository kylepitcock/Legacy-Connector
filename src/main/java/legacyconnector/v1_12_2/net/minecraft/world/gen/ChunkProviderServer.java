package legacyconnector.v1_12_2.net.minecraft.world.gen;

import java.util.Collection;
import java.util.List;
import legacyconnector.v1_12_2.net.minecraft.entity.EnumCreatureType;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import legacyconnector.v1_12_2.net.minecraft.world.chunk.Chunk;
import legacyconnector.v1_12_2.net.minecraft.world.chunk.IChunkProvider;

/**
 * The chunks of a world as 1.12.2's server chunk provider. Only chunks the modern game has loaded (or is generating here) are
 * provided without loading: legacy code asks for chunks from tile entity ticks and world generators, where loading would wait for
 * the server thread. {@link #chunkGenerator} is the dimension's legacy generator when it has one (null for modern dimensions).
 */
public class ChunkProviderServer implements IChunkProvider {
    private final World mcc$world;
    public IChunkGenerator chunkGenerator;

    public ChunkProviderServer(World world) {
        this.mcc$world = world;
        this.chunkLoader = mcc$chunkLoader(world);
    }

    /** 1.12's constructor: the chunk storage and generator a mod's own world brings (the loader is kept as given). */
    public ChunkProviderServer(legacyconnector.v1_12_2.net.minecraft.world.WorldServer world,
            legacyconnector.v1_12_2.net.minecraft.world.chunk.storage.IChunkLoader loader, IChunkGenerator generator) {
        this.mcc$world = world;
        this.chunkLoader = loader != null ? loader : mcc$chunkLoader(world);
        this.chunkGenerator = generator;
    }

    /** Phantom: redirected to {@link #mcc$get$world} (the server world of these chunks). */
    @Deprecated
    public legacyconnector.v1_12_2.net.minecraft.world.WorldServer world;
    /**
     * Phantom: redirected to {@link #mcc$get$droppedChunks}: the chunk keys ({@code ChunkPos.asLong}) queued for unloading. The modern
     * game unloads chunks itself, so the set is a fresh empty one; what a mod adds to it unloads nothing.
     */
    @Deprecated
    public java.util.Set<Long> droppedChunks;

    public static legacyconnector.v1_12_2.net.minecraft.world.WorldServer mcc$get$world(ChunkProviderServer p) {
        return p.mcc$world instanceof legacyconnector.v1_12_2.net.minecraft.world.WorldServer ws ? ws : null;
    }

    public static java.util.Set<Long> mcc$get$droppedChunks(ChunkProviderServer p) {
        return new java.util.HashSet<>();
    }

    /** The dimension's chunk storage (its region folder), read through the modern region files. */
    public final legacyconnector.v1_12_2.net.minecraft.world.chunk.storage.IChunkLoader chunkLoader;

    private static legacyconnector.v1_12_2.net.minecraft.world.chunk.storage.IChunkLoader mcc$chunkLoader(World world) {
        var level = world == null ? null : world.mcc$levelObject();
        java.io.File dir = new java.io.File(".");
        if (level instanceof net.minecraft.server.level.ServerLevel sl) {
            dir = net.minecraft.world.level.dimension.DimensionType.getStorageFolder(sl.dimension(),
                    sl.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)).toFile();
        }
        return new legacyconnector.v1_12_2.net.minecraft.world.chunk.storage.AnvilChunkLoader(dir, null);
    }

    private net.minecraft.world.level.LevelAccessor access() {
        return mcc$world.mcc$access();
    }

    @Override
    public Chunk getLoadedChunk(int x, int z) {
        var access = access();
        if (access == null) return null;
        if (access instanceof net.minecraft.server.level.ServerLevel sl) {
            var chunk = sl.getChunkSource().getChunkNow(x, z);
            return chunk == null ? null : Chunk.mcc$of(mcc$world, chunk);
        }
        // a generation region throws for a chunk outside of it even when told not to require it; mods (structure planners) probe far around
        if (access instanceof net.minecraft.server.level.WorldGenRegion region && !region.hasChunk(x, z)) return null;
        var chunk = access.getChunk(x, z, net.minecraft.world.level.chunk.status.ChunkStatus.EMPTY, false);
        return chunk == null ? null : Chunk.mcc$of(mcc$world, chunk);
    }

    /**
     * The chunk if it is loaded, else an empty chunk view. 1.12 loaded and generated any chunk here; a synchronous load from a legacy
     * tick handler never completed on the modern server (even for chunks it was already generating) and froze it for good
     * (SRParasites' spawner picks random chunks around players every tick).
     */
    @Override
    public Chunk provideChunk(int x, int z) {
        Chunk loaded = getLoadedChunk(x, z);
        if (loaded != null) return loaded;
        // A stand-in owns a 1.5 MB block buffer: a mod that probes the same unloaded chunks again and again (an explosion that walks a whole
        // radius asks per block) froze the server for a minute allocating them, so the most recent ones are kept.
        long key = legacyconnector.v1_12_2.net.minecraft.util.math.ChunkPos.asLong(x, z);
        synchronized (mcc$standIns) {
            Chunk stand = mcc$standIns.get(key);
            if (stand == null) {
                stand = new Chunk(mcc$world, x, z);
                mcc$standIns.put(key, stand);
                if (mcc$standIns.size() > 64) mcc$standIns.remove(mcc$standIns.firstLongKey());
            }
            return stand;
        }
    }

    private final it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap<Chunk> mcc$standIns = new it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap<>();

    public Chunk loadChunk(int x, int z) {
        return getLoadedChunk(x, z);
    }

    /** Phantom field: {@link #mcc$get$loadedChunks}. */
    @Deprecated
    public it.unimi.dsi.fastutil.longs.Long2ObjectMap<Chunk> loadedChunks;

    /** loadedChunks: the loaded chunks by packed position (a snapshot of the modern chunk map; changes to it are not loads or unloads). */
    public static it.unimi.dsi.fastutil.longs.Long2ObjectMap<Chunk> mcc$get$loadedChunks(ChunkProviderServer p) {
        it.unimi.dsi.fastutil.longs.Long2ObjectMap<Chunk> out = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
        for (Chunk c : p.getLoadedChunks()) out.put(legacyconnector.v1_12_2.net.minecraft.util.math.ChunkPos.asLong(c.x, c.z), c);
        return out;
    }

    public static void mcc$set$loadedChunks(ChunkProviderServer p, it.unimi.dsi.fastutil.longs.Long2ObjectMap<Chunk> v) {
        // the modern chunk map owns the loaded chunks
    }

    public Collection<Chunk> getLoadedChunks() {
        List<Chunk> out = new java.util.ArrayList<>();
        if (access() instanceof net.minecraft.server.level.ServerLevel sl) {
            for (var holder : sl.getChunkSource().chunkMap.getChunks()) {
                var chunk = holder.getTickingChunk();
                if (chunk != null) out.add(Chunk.mcc$of(mcc$world, chunk));
            }
        }
        return out;
    }

    public void queueUnload(Chunk chunk) {
    }

    public void queueUnloadAll() {
    }

    public boolean saveChunks(boolean all) {
        return true;
    }

    public void flushToDisk() {
        if (mcc$world.mcc$liveLevel() instanceof net.minecraft.server.level.ServerLevel level) {
            // Wait for pending chunk IO without scheduling a second full chunk save.
            level.getChunkSource().chunkMap.flushWorker();
        }
    }

    /** Writes a chunk to disk (mods call it by reflection after they replaced chunk data): the chunk is marked for the next save. */
    private void saveChunkData(Chunk chunk) {
        if (chunk != null) chunk.setModified(true);
    }

    /** The extra data of a chunk (empty in the anvil format): saved with the chunk. */
    private void saveChunkExtraData(Chunk chunk) {
    }

    @Override
    public boolean tick() {
        return false;
    }

    public boolean canSave() {
        return true;
    }

    @Override
    public String makeString() {
        return "ServerChunkCache: " + getLoadedChunkCount();
    }

    public List<legacyconnector.v1_12_2.net.minecraft.world.biome.Biome.SpawnListEntry> getPossibleCreatures(EnumCreatureType type, BlockPos pos) {
        if (chunkGenerator != null) return chunkGenerator.getPossibleCreatures(type, pos);
        var biome = mcc$world.getBiome(pos);
        return biome == null ? new java.util.ArrayList<>() : biome.getSpawnableList(type);
    }

    public BlockPos getNearestStructurePos(World w, String structureName, BlockPos position, boolean findUnexplored) {
        if (chunkGenerator != null) return chunkGenerator.getNearestStructurePos(w, structureName, position, findUnexplored);
        return null;
    }

    public boolean isInsideStructure(World w, String structureName, BlockPos pos) {
        return chunkGenerator != null && chunkGenerator.isInsideStructure(w, structureName, pos);
    }

    public int getLoadedChunkCount() {
        return access() instanceof net.minecraft.server.level.ServerLevel sl ? sl.getChunkSource().getLoadedChunksCount() : 0;
    }

    public boolean chunkExists(int x, int z) {
        var access = access();
        if (access instanceof net.minecraft.server.level.ServerLevel sl) return sl.getChunkSource().getChunkNow(x, z) != null;
        return access != null && access.hasChunk(x, z);
    }

    @Override
    public boolean isChunkGeneratedAt(int x, int z) {
        if (chunkExists(x, z)) return true;
        if (access() instanceof net.minecraft.server.level.ServerLevel sl) {
            try {
                var tag = sl.getChunkSource().chunkMap.read(new net.minecraft.world.level.ChunkPos(x, z)).getNow(java.util.Optional.empty());
                return tag.isPresent();
            } catch (RuntimeException e) {
                return false;
            }
        }
        return false;
    }
}
