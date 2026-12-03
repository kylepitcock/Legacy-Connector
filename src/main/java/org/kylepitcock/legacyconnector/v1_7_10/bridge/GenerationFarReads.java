package org.kylepitcock.legacyconnector.v1_7_10.bridge;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * What a legacy populator reads past the chunks its generation region covers. 1.7.10 generated the chunk a read touched; a modern region
 * holds only half-made chunks out there, which read as air. Generators decide by what they read: Roguelike Dungeons places a room only when
 * its shell is solid and writes many walls only where there is no air, so far rooms and whole floors were left out (#124). In order: a block
 * the layer still has to place there, the block of a chunk that is fully loaded, else the terrain the chunk generator will produce there
 * (its base column: rock, water and air, without surface rules and carvers).
 */
public final class GenerationFarReads {
    private static final int COLUMNS = 1024;

    /** The columns this thread computed last, for one level at a time. */
    private static final class Cache {
        ServerLevel level;
        final Map<Long, NoiseColumn> columns = new LinkedHashMap<>(256, 0.75F, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Long, NoiseColumn> eldest) {
                return size() > COLUMNS;
            }
        };
    }

    private static final ThreadLocal<Cache> CACHE = ThreadLocal.withInitial(Cache::new);

    private GenerationFarReads() {
    }

    public static BlockState state(WorldGenRegion region, BlockPos pos) {
        ServerLevel level = region.getLevel();
        if (level.isOutsideBuildHeight(pos.getY())) return Blocks.AIR.defaultBlockState();
        BlockState pending = DeferredGenWrites.pendingState(level, pos);
        if (pending != null) return pending;
        try {
            var holder = level.getChunkSource().chunkMap.getVisibleChunkIfPresent(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4));
            var chunk = holder == null ? null : holder.getChunkIfPresent(ChunkStatus.FULL);
            if (chunk != null) return chunk.getBlockState(pos);
            Cache cache = CACHE.get();
            if (cache.level != level) {
                cache.columns.clear();
                cache.level = level;
            }
            long key = ((long) pos.getX() << 32) ^ (pos.getZ() & 0xFFFFFFFFL);
            NoiseColumn column = cache.columns.get(key);
            if (column == null) {
                column = level.getChunkSource().getGenerator().getBaseColumn(pos.getX(), pos.getZ(), level, level.getChunkSource().randomState());
                cache.columns.put(key, column);
            }
            BlockState state = column.getBlock(pos.getY());
            return state == null ? Blocks.AIR.defaultBlockState() : state;
        } catch (RuntimeException e) {
            // a chunk generator that cannot predict a column
            return Blocks.AIR.defaultBlockState();
        }
    }
}
