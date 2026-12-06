package legacyconnector.v1_12_2.codechicken.lib.model.bakery.generation;

import java.util.List;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.BakedQuad;
import legacyconnector.v1_12_2.net.minecraft.util.EnumFacing;
import legacyconnector.v1_12_2.net.minecraftforge.common.property.IExtendedBlockState;

public interface ISimpleBlockBakery extends IBlockBakery {
    List<BakedQuad> bakeQuads(EnumFacing face, IExtendedBlockState state);
}
