package org.kylepitcock.legacyconnector.v1_7_10.bridge;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter;

/**
 * Modern trees put dirt under their trunk ({@code TrunkPlacer.setDirtAt}). A legacy tree never replaced a mod block: the soil's own {@code onPlantGrow}
 * decided (vanilla grass and farmland turn to dirt). A modern tree grown on a legacy mod block (a sapling planted on a mod's soil) therefore keeps the
 * block, and the block hears {@code onPlantGrow}.
 */
public final class LegacyTreeGround1710 {
    private LegacyTreeGround1710() {}

    /** Whether the ground at the position is a legacy block the tree must leave alone (its {@code onPlantGrow} has been called). */
    public static boolean keeps(LevelReader level, BlockPos pos) {
        if (!(level.getBlockState(pos).getBlock() instanceof LegacyBlockAdapter adapter)) return false;
        if (!(adapter.legacy() instanceof legacyconnector.v1_7_10.net.minecraft.block.Block block)) return false;
        if (level instanceof LevelAccessor access) {
            try {
                block.onPlantGrow(legacyconnector.v1_7_10.net.minecraft.world.World.mcc$wrap(access), pos.getX(), pos.getY(), pos.getZ(), pos.getX(), pos.getY() + 1, pos.getZ());
            } catch (RuntimeException e) {
                // the soil's hook failing must not break the tree
            }
        }
        return true;
    }
}
