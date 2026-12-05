package legacyconnector.v1_12_2.net.minecraft.world;

import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_12_2.net.minecraft.entity.Entity;
import legacyconnector.v1_12_2.net.minecraft.entity.EnumCreatureType;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.world.biome.Biome;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;

/** A server world: a view over a {@link ServerLevel} (or a generation region of one while legacy generators run). */
public class WorldServer extends World implements legacyconnector.v1_12_2.net.minecraft.util.IThreadListener {
    /** Forge: teleporters mods add for this world. */
    public final List<Teleporter> customTeleporters = new ArrayList<>();
    /** 1.12's pending scheduled ticks (the game keeps its own tick queues, so these stay empty for a mod that reads them). */
    private final java.util.Set<legacyconnector.v1_12_2.net.minecraft.world.NextTickListEntry> pendingTickListEntriesHashSet = new java.util.HashSet<>();
    private final java.util.TreeSet<legacyconnector.v1_12_2.net.minecraft.world.NextTickListEntry> pendingTickListEntriesTreeSet = new java.util.TreeSet<>();
    private final Teleporter worldTeleporter;

    /**
     * 1.12's lightning aiming: a living entity near the column that can see the sky draws the strike (its position is returned);
     * with none, the highest position of the column (two blocks up when that is the void floor).
     */
    protected legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos adjustPosToNearbyEntity(legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos pos) {
        legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos top = new legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos(pos.getX(), getHeight(), pos.getZ());
        legacyconnector.v1_12_2.net.minecraft.util.math.AxisAlignedBB box = new legacyconnector.v1_12_2.net.minecraft.util.math.AxisAlignedBB(top,
                new legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos(pos.getX(), 0, pos.getZ())).grow(3.0D);
        java.util.List<?> found = getEntitiesWithinAABB(legacyconnector.v1_12_2.net.minecraft.entity.EntityLivingBase.class, box);
        java.util.List<legacyconnector.v1_12_2.net.minecraft.entity.EntityLivingBase> list = new ArrayList<>();
        for (Object o : found) {
            if (o instanceof legacyconnector.v1_12_2.net.minecraft.entity.EntityLivingBase l && l.isEntityAlive() && canSeeSky(l.getPosition())) list.add(l);
        }
        if (!list.isEmpty()) return list.get(rand.nextInt(list.size())).getPosition();
        return top.getY() == -1 ? top.up(2) : top;
    }
    /** 1.12 field the server world holds: the loot table manager (one for all worlds, answering from the server's data packs). */
    public final legacyconnector.v1_12_2.net.minecraft.world.storage.loot.LootTableManager lootTable = newLootTable();

    private static legacyconnector.v1_12_2.net.minecraft.world.storage.loot.LootTableManager newLootTable() {
        var m = legacyconnector.v1_12_2.net.minecraft.world.storage.loot.LootTableManager.mcc$of(
                net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer());
        return m != null ? m : new legacyconnector.v1_12_2.net.minecraft.world.storage.loot.LootTableManager(null);
    }

    public WorldServer(LevelAccessor access) {
        super(access);
        this.worldTeleporter = new Teleporter(this);
    }

    /**
     * A server world a mod builds itself (a dimension of its own, a simulation): it has no level behind it, so every query sees empty
     * space; the provider is the dimension's registered one. Worlds of the game are views made by the bridge.
     */
    public WorldServer(legacyconnector.v1_12_2.net.minecraft.server.MinecraftServer server, legacyconnector.v1_12_2.net.minecraft.world.storage.ISaveHandler saveHandler,
            legacyconnector.v1_12_2.net.minecraft.world.storage.WorldInfo info, int dimensionId, legacyconnector.v1_12_2.net.minecraft.profiler.Profiler profiler) {
        super(saveHandler, info, legacyconnector.v1_12_2.net.minecraftforge.common.DimensionManager.createProviderFor(dimensionId), profiler, false);
        this.worldTeleporter = new Teleporter(this);
    }

    /** The server's function manager (the 1.12 field mods read; {@link #getFunctionManager()} is the same object). */
    public legacyconnector.v1_12_2.net.minecraft.advancements.FunctionManager functionManager;

    public legacyconnector.v1_12_2.net.minecraft.advancements.FunctionManager getFunctionManager() {
        if (functionManager == null) {
            var s = legacyconnector.v1_12_2.net.minecraft.server.MinecraftServer.mcc$instance();
            functionManager = s != null ? s.getFunctionManager() : new legacyconnector.v1_12_2.net.minecraft.advancements.FunctionManager(null, null);
        }
        return functionManager;
    }

    private ServerLevel server() {
        return mcc$level() instanceof ServerLevel s ? s : null;
    }

    @Override
    public com.google.common.util.concurrent.ListenableFuture<Object> addScheduledTask(Runnable task) {
        com.google.common.util.concurrent.SettableFuture<Object> future = com.google.common.util.concurrent.SettableFuture.create();
        ServerLevel s = server();
        Runnable run = () -> {
            try {
                task.run();
                future.set(null);
            } catch (Throwable t) {
                future.setException(t);
            }
        };
        if (s == null) run.run();
        else if (s.getServer().isSameThread()) run.run();
        else s.getServer().execute(run);
        return future;
    }

    @Override
    public boolean isCallingFromMinecraftThread() {
        ServerLevel s = server();
        return s == null || s.getServer().isSameThread();
    }

    public Entity getEntityFromUuid(java.util.UUID uuid) {
        ServerLevel s = server();
        if (s == null || uuid == null || mcc$liveLevel() == null) return null;
        var e = s.getEntity(uuid);
        return e == null ? null : org.kylepitcock.legacyconnector.v1_12_2.bridge.EntityBridge1122.wrap(e);
    }

    @Override
    public legacyconnector.v1_12_2.net.minecraft.world.gen.ChunkProviderServer getChunkProvider() {
        return mcc$serverChunkProvider();
    }

    public Teleporter getDefaultTeleporter() {
        return worldTeleporter;
    }

    public void resetUpdateEntityTick() {
    }

    public BlockPos getSpawnCoordinate() {
        return mcc$get$provider(this).getSpawnCoordinate();
    }

    public java.io.File getChunkSaveLocation() {
        ServerLevel s = server();
        if (s == null) return new java.io.File(".");
        return net.minecraft.world.level.dimension.DimensionType.getStorageFolder(s.dimension(),
                s.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)).toFile();
    }

    public legacyconnector.v1_12_2.net.minecraft.world.gen.structure.template.TemplateManager getStructureTemplateManager() {
        return getSaveHandler().getStructureTemplateManager();
    }

    /** What may spawn here: the biome's list for the creature type (the modern game does the spawning). */
    public List<Biome.SpawnListEntry> mcc$possibleCreatures(EnumCreatureType type, BlockPos pos) {
        return mcc$serverChunkProvider().getPossibleCreatures(type, pos);
    }

    public Biome.SpawnListEntry getSpawnListEntryForTypeAt(EnumCreatureType type, BlockPos pos) {
        List<Biome.SpawnListEntry> list = mcc$possibleCreatures(type, pos);
        if (list == null || list.isEmpty()) return null;
        int total = 0;
        for (Biome.SpawnListEntry e : list) total += e.itemWeight;
        if (total <= 0) return null;
        int pick = rand.nextInt(total);
        for (Biome.SpawnListEntry e : list) {
            pick -= e.itemWeight;
            if (pick < 0) return e;
        }
        return null;
    }

    public boolean canCreatureTypeSpawnHere(EnumCreatureType type, Biome.SpawnListEntry entry, BlockPos pos) {
        List<Biome.SpawnListEntry> list = mcc$possibleCreatures(type, pos);
        return list != null && list.contains(entry);
    }

    public net.minecraft.server.level.ServerLevel mcc$serverLevel() {
        return server();
    }

    public void saveAllChunks(boolean all, legacyconnector.v1_12_2.net.minecraft.util.IProgressUpdate progress) {
        ServerLevel s = server();
        if (s != null && mcc$liveLevel() != null) s.save(null, true, false);
    }

    public void flushToDisk() {
        getChunkProvider().flushToDisk();
    }

    public void flush() {
    }

    public boolean areAllPlayersAsleep() {
        ServerLevel s = server();
        if (s == null || s.players().isEmpty()) return false;
        for (var p : s.players()) if (!p.isSpectator() && !p.isSleepingLongEnough()) return false;
        return true;
    }

    // ------------------------------------------------------------------ area W: particles to players, chunk map

    private legacyconnector.v1_12_2.net.minecraft.server.management.PlayerChunkMap mcc$playerChunkMap;

    public legacyconnector.v1_12_2.net.minecraft.server.management.PlayerChunkMap getPlayerChunkMap() {
        // the chunk map only lists the watchers of chunks (no block access), so a mod asking while its chunk generates (Actually Additions' tiles
        // calling sendUpdate from a village house) gets it without reaching the real level (RealLevelGuard)
        if (mcc$playerChunkMap == null) {
            net.minecraft.world.level.Level object = mcc$levelObject();
            mcc$playerChunkMap = new legacyconnector.v1_12_2.net.minecraft.server.management.PlayerChunkMap(object instanceof ServerLevel s ? s : null);
        }
        return mcc$playerChunkMap;
    }

    /** Sends a particle burst to the players near it (within 32 blocks, 512 for long-distance particles), as 1.12's server did. */
    public void spawnParticle(legacyconnector.v1_12_2.net.minecraft.util.EnumParticleTypes type, double x, double y, double z, int count, double xOffset,
            double yOffset, double zOffset, double speed, int... arguments) {
        spawnParticle(type, false, x, y, z, count, xOffset, yOffset, zOffset, speed, arguments);
    }

    public void spawnParticle(legacyconnector.v1_12_2.net.minecraft.util.EnumParticleTypes type, boolean longDistance, double x, double y, double z, int count,
            double xOffset, double yOffset, double zOffset, double speed, int... arguments) {
        ServerLevel s = server();
        if (s == null || type == null || mcc$liveLevel() == null) return;
        try {
            var options = type.mcc$modern(xOffset, yOffset, zOffset, arguments == null ? new int[0] : arguments);
            if (options == null) return;
            for (var player : s.players()) {
                s.sendParticles(player, options, longDistance || type.getShouldIgnoreRange(), x, y, z, count, xOffset, yOffset, zOffset, speed);
            }
        } catch (RuntimeException | LinkageError e) {
            // a particle the modern game cannot build: nothing is sent
        }
    }

    public void spawnParticle(legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayerMP player, legacyconnector.v1_12_2.net.minecraft.util.EnumParticleTypes type,
            boolean longDistance, double x, double y, double z, int count, double xOffset, double yOffset, double zOffset, double speed, int... arguments) {
        ServerLevel s = server();
        if (s == null || type == null || player == null || !(player.mcc$entity instanceof net.minecraft.server.level.ServerPlayer sp)) return;
        try {
            var options = type.mcc$modern(xOffset, yOffset, zOffset, arguments == null ? new int[0] : arguments);
            if (options != null) s.sendParticles(sp, options, longDistance, x, y, z, count, xOffset, yOffset, zOffset, speed);
        } catch (RuntimeException | LinkageError e) {
            // nothing is sent
        }
    }

    /** The server's advancements (one manager for all worlds). */
    public legacyconnector.v1_12_2.net.minecraft.advancements.AdvancementManager getAdvancementManager() {
        return legacyconnector.v1_12_2.net.minecraft.advancements.AdvancementManager.INSTANCE;
    }

    // ------------------------------------------------------------------ area W: legacy fields

    /** Phantom: redirected to {@link #mcc$get$disableLevelSaving} (the level's "save-off" switch). */
    @Deprecated
    public boolean disableLevelSaving;

    public static boolean mcc$get$disableLevelSaving(WorldServer w) {
        ServerLevel s = w.server();
        return s != null && s.noSave;
    }

    public static void mcc$set$disableLevelSaving(WorldServer w, boolean v) {
        ServerLevel s = w.server();
        if (s != null) s.noSave = v;
    }

    /** The zombie sieges of this world's villages (the modern overworld's siege spawner, see {@code VillageSiege}). */
    protected legacyconnector.v1_12_2.net.minecraft.village.VillageSiege villageSiege = new legacyconnector.v1_12_2.net.minecraft.village.VillageSiege(this);

    private legacyconnector.v1_12_2.net.minecraft.entity.EntityTracker mcc$tracker;

    /** The world's entity tracker (area E: who sees which entity, sending packets to them). */
    public legacyconnector.v1_12_2.net.minecraft.entity.EntityTracker getEntityTracker() {
        if (mcc$tracker == null) mcc$tracker = new legacyconnector.v1_12_2.net.minecraft.entity.EntityTracker(this);
        return mcc$tracker;
    }
}
