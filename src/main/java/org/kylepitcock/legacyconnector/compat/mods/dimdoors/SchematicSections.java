package org.kylepitcock.legacyconnector.compat.mods.dimdoors;

import legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import legacyconnector.v1_12_2.net.minecraft.world.chunk.Chunk;
import legacyconnector.v1_12_2.net.minecraft.world.chunk.storage.ExtendedBlockStorage;

/** Live section views for Dimensional Doors' original schematic placement. */
public final class SchematicSections {
    private static final ThreadLocal<Boolean> ACTIVE = new ThreadLocal<>();

    private SchematicSections() {}

    /** Scope the compatibility views to the audited gateway generator, including nested callbacks. */
    public static boolean enter(Object generator) {
        boolean previous = Boolean.TRUE.equals(ACTIVE.get());
        if (DeepGatewayGeneration.permitsShiftedPass(generator)) ACTIVE.remove();
        else ACTIVE.set(Boolean.TRUE);
        return previous;
    }

    public static void leave(boolean previous) {
        if (previous) ACTIVE.set(Boolean.TRUE);
        else ACTIVE.remove();
    }

    /** Refuse unsupported footprints before the schematic has written any blocks. */
    public static void preflight(World world, int x, int y, int z, int width, int height, int length) {
        if (!Boolean.TRUE.equals(ACTIVE.get())) return;
        var access = world.mcc$access();
        long maxX = (long) x + width - 1, maxY = (long) y + height - 1, maxZ = (long) z + length - 1;
        if (access == null || width <= 0 || height <= 0 || length <= 0 || x < -30000000 || maxX >= 30000000
                || z < -30000000 || maxZ >= 30000000 || y < 0 || y < access.getMinBuildHeight()
                || maxY >= access.getMaxBuildHeight() || (y >> 4) + (height >> 4) + 1 >= 16) {
            throw new IllegalStateException("Dimensional Doors schematic outside supported world or legacy section bounds");
        }
        int minChunkX = x >> 4, maxChunkX = (int) (maxX >> 4), minChunkZ = z >> 4, maxChunkZ = (int) (maxZ >> 4);
        if (access instanceof net.minecraft.server.level.WorldGenRegion region) {
            var center = region.getCenter();
            int radius = region.generatingStep.blockStateWriteRadius();
            var centerChunk = region.getChunk(center.x, center.z);
            if (centerChunk.isUpgrading()) {
                var generationHeight = centerChunk.getHeightAccessorForGeneration();
                if (y < generationHeight.getMinBuildHeight() || maxY >= generationHeight.getMaxBuildHeight())
                    throw new IllegalStateException("Dimensional Doors schematic exceeds the generation height");
            }
            for (int cx = minChunkX; cx <= maxChunkX; cx++) for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                if (Math.abs(cx - center.x) > radius || Math.abs(cz - center.z) > radius || !region.hasChunk(cx, cz))
                    throw new IllegalStateException("Dimensional Doors schematic extends beyond the generation write radius");
            }
        } else {
            for (int cx = minChunkX; cx <= maxChunkX; cx++) for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                if (world.getChunkProvider().getLoadedChunk(cx, cz) == null)
                    throw new IllegalStateException("Dimensional Doors schematic touches an unloaded chunk");
            }
        }
    }

    public static ExtendedBlockStorage[] forChunk(Chunk chunk) {
        if (!Boolean.TRUE.equals(ACTIVE.get())) return chunk.getBlockStorageArray();
        World world = chunk.getWorld();
        if (world == null) return chunk.getBlockStorageArray();
        ExtendedBlockStorage[] initial = chunk.getBlockStorageArray();
        ExtendedBlockStorage[] sections = new ExtendedBlockStorage[16];
        for (int i = 0; i < sections.length; i++) sections[i] = new View(chunk, world, i << 4, initial[i] == null);
        return sections;
    }

    private static final class View extends ExtendedBlockStorage {
        private final Chunk chunk;
        private final World world;
        private final int yBase;
        private final boolean initiallyAbsent;

        View(Chunk chunk, World world, int yBase, boolean initiallyAbsent) {
            super(chunk, yBase);
            this.chunk = chunk;
            this.world = world;
            this.yBase = yBase;
            this.initiallyAbsent = initiallyAbsent;
        }

        private BlockPos pos(int x, int y, int z) {
            return new BlockPos((chunk.x << 4) + (x & 15), yBase + (y & 15), (chunk.z << 4) + (z & 15));
        }

        @Override
        public IBlockState get(int x, int y, int z) {
            return world.getBlockState(pos(x, y, z));
        }

        @Override
        public void set(int x, int y, int z, IBlockState state) {
            // The original loop skips schematic air in a section that was absent at the start.
            if (initiallyAbsent && state.getBlock() == legacyconnector.v1_12_2.net.minecraft.init.Blocks.AIR) return;
            // Go through the generation region so block entities are created and out-of-region writes are deferred.
            world.mcc$chunkWriteState(pos(x, y, z), state, 2);
        }
    }
}
