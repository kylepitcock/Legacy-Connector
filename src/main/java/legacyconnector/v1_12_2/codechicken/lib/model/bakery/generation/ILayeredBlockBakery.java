package legacyconnector.v1_12_2.codechicken.lib.model.bakery.generation;

import java.util.List;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.BakedQuad;
import legacyconnector.v1_12_2.net.minecraft.util.BlockRenderLayer;
import legacyconnector.v1_12_2.net.minecraft.util.EnumFacing;
import legacyconnector.v1_12_2.net.minecraftforge.common.property.IExtendedBlockState;

public interface ILayeredBlockBakery extends IBlockBakery {
    List<BakedQuad> bakeLayerFace(EnumFacing face, BlockRenderLayer layer, IExtendedBlockState state);
}
