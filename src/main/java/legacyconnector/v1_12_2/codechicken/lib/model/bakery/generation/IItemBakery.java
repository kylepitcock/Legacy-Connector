package legacyconnector.v1_12_2.codechicken.lib.model.bakery.generation;

import java.util.List;
import legacyconnector.v1_12_2.codechicken.lib.model.bakedmodels.ModelProperties.PerspectiveProperties;
import legacyconnector.v1_12_2.net.minecraft.client.renderer.block.model.BakedQuad;
import legacyconnector.v1_12_2.net.minecraft.item.ItemBlock;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.util.EnumFacing;

public interface IItemBakery extends IBakery {
    List<BakedQuad> bakeItemQuads(EnumFacing face, ItemStack stack);

    default PerspectiveProperties getModelProperties(ItemStack stack) {
        return stack.getItem() instanceof ItemBlock ? PerspectiveProperties.DEFAULT_BLOCK : PerspectiveProperties.DEFAULT_ITEM;
    }
}
