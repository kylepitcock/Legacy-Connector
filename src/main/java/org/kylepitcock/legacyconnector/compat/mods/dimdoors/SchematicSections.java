package org.kylepitcock.legacyconnector.compat.mods.dimdoors;

import legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import legacyconnector.v1_12_2.net.minecraft.world.chunk.Chunk;
import legacyconnector.v1_12_2.net.minecraft.world.chunk.storage.ExtendedBlockStorage;

/** Live section views for Dimensional Doors' original schematic placement. */
public final class SchematicSections {
    private SchematicSections() {}

    public static ExtendedBlockStorage[] forChunk(Chunk chunk) {
        World world = chunk.getWorld();
        if (world == null) return chunk.getBlockStorageArray();
        ExtendedBlockStorage[] sections = new ExtendedBlockStorage[16];
        for (int i = 0; i < sections.length; i++) sections[i] = new View(chunk, world, i << 4);
        return sections;
    }

    private static final class View extends ExtendedBlockStorage {
        private final Chunk chunk;
        private final World world;
        private final int yBase;

        View(Chunk chunk, World world, int yBase) {
            super(chunk, yBase);
            this.chunk = chunk;
            this.world = world;
            this.yBase = yBase;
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
            // Go through the generation region so block entities are created and out-of-region writes are deferred.
            world.mcc$chunkWriteState(pos(x, y, z), state, 2);
        }
    }
}
