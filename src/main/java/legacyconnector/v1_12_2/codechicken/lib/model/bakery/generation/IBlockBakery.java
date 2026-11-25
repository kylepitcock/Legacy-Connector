package legacyconnector.v1_12_2.codechicken.lib.model.bakery.generation;

import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.world.IBlockAccess;
import legacyconnector.v1_12_2.net.minecraftforge.common.property.IExtendedBlockState;

public interface IBlockBakery extends IItemBakery {
    IExtendedBlockState handleState(IExtendedBlockState state, IBlockAccess world, BlockPos pos);
}
