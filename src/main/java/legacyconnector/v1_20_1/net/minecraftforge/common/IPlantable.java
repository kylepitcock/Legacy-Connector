package legacyconnector.v1_20_1.net.minecraftforge.common;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Forge 1.20.1's plantable marker (crops, saplings, flowers); removed in NeoForge 1.21.1, kept so the classes that implement it load. */
public interface IPlantable {
    default PlantType getPlantType(BlockGetter level, BlockPos pos) {
        return PlantType.PLAINS;
    }

    /** Forge's {@code BushBlock} and its crops implemented this, so mod plants extending them do not: the block's own state at the position, else its default one. */
    default BlockState getPlant(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (this instanceof Block block && !state.is(block)) return block.defaultBlockState();
        return state;
    }
}
