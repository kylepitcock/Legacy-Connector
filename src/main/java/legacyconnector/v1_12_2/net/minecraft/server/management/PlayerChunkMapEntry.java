package legacyconnector.v1_12_2.net.minecraft.server.management;

import java.util.List;
import legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayerMP;
import legacyconnector.v1_12_2.net.minecraft.util.math.ChunkPos;

/** One chunk's watchers: a view over the modern chunk map (its players are read live). */
public class PlayerChunkMapEntry {
    private final PlayerChunkMap playerChunkMap;
    private final ChunkPos pos;

    /** Phantom field: reads are redirected to {@code mcc$get$players} (the players watching the chunk now). */
    @Deprecated
    public List<EntityPlayerMP> players;

    public PlayerChunkMapEntry(PlayerChunkMap mapIn, int chunkX, int chunkZ) {
        this.playerChunkMap = mapIn;
        this.pos = new ChunkPos(chunkX, chunkZ);
    }

    public static List<EntityPlayerMP> mcc$get$players(PlayerChunkMapEntry e) {
        return e.mcc$base$getWatchingPlayers();
    }

    /** Phantom field: reads are redirected to {@code mcc$get$chunk} (the watched chunk, null when not loaded). */
    @Deprecated
    public legacyconnector.v1_12_2.net.minecraft.world.chunk.Chunk chunk;

    public static legacyconnector.v1_12_2.net.minecraft.world.chunk.Chunk mcc$get$chunk(PlayerChunkMapEntry e) {
        return e.getChunk();
    }

    /** The watched chunk, null while it is not loaded. */
    public legacyconnector.v1_12_2.net.minecraft.world.chunk.Chunk getChunk() {
        var level = playerChunkMap.mcc$level();
        if (level == null) return null;
        var world = org.kylepitcock.legacyconnector.v1_12_2.bridge.WorldBridge1122.wrap(level);
        return world == null ? null : world.getChunkProvider().getLoadedChunk(pos.x, pos.z);
    }

    public ChunkPos getPos() {
        return pos;
    }

    public List<EntityPlayerMP> getWatchingPlayers() {
        return mcc$base$getWatchingPlayers();
    }

    /** The value of {@link #getWatchingPlayers()}, for the phantom field accessor (mods override the getter to read the field). */
    private List<EntityPlayerMP> mcc$base$getWatchingPlayers() {
        return playerChunkMap.mcc$players(pos.x, pos.z);
    }


    public boolean containsPlayer(EntityPlayerMP player) {
        return playerChunkMap.isPlayerWatchingChunk(player, pos.x, pos.z);
    }

    public boolean hasPlayerMatching(com.google.common.base.Predicate<EntityPlayerMP> predicate) {
        for (EntityPlayerMP p : getWatchingPlayers()) if (predicate.apply(p)) return true;
        return false;
    }

    /** Whether a watcher matching the predicate stands within {@code range} blocks (horizontally) of the chunk's centre. */
    public boolean hasPlayerMatchingInRange(double range, com.google.common.base.Predicate<EntityPlayerMP> predicate) {
        double cx = (pos.x << 4) + 8.0D;
        double cz = (pos.z << 4) + 8.0D;
        for (EntityPlayerMP p : getWatchingPlayers()) {
            var m = p.mcc$player();
            if (m == null || !predicate.apply(p)) continue;
            double dx = cx - m.getX();
            double dz = cz - m.getZ();
            if (dx * dx + dz * dz < range * range) return true;
        }
        return false;
    }

    /** The chunk was sent to its watchers (here: it is loaded and someone watches it). */
    public boolean isSentToPlayers() {
        return playerChunkMap.contains(pos.x, pos.z) && !getWatchingPlayers().isEmpty();
    }

    public void sendPacket(legacyconnector.v1_12_2.net.minecraft.network.Packet<?> packetIn) {
        var modern = packetIn == null ? null : packetIn.mcc$modern();
        if (modern == null && packetIn instanceof legacyconnector.v1_12_2.net.minecraft.network.play.server.SPacketUpdateTileEntity te) {
            modern = te.mcc$modern(playerChunkMap.mcc$level());
        }
        if (modern == null) return;
        for (var sp : playerChunkMap.mcc$watchers(pos.x, pos.z)) sp.connection.send(modern);
    }

    public void blockChanged(int x, int y, int z) {
        playerChunkMap.markBlockForUpdate(new legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos((pos.x << 4) + x, y, (pos.z << 4) + z));
    }

    /** The modern chunk map tracks watchers itself. */
    public void addPlayer(EntityPlayerMP player) {
    }

    public void removePlayer(EntityPlayerMP player) {
    }

    public void update() {
    }
}
