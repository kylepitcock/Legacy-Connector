package org.kylepitcock.legacyconnector.v1_12_2.adapter;

import legacyconnector.v1_12_2.net.minecraft.item.Item;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** The item of a mod ore's deepslate variant: legacy code sees the ore's own item and metadata; placing it places the variant. */
public class TwinOreItem1122 extends Legacy1122BlockItem {
    public TwinOreItem1122(Item legacy, int meta, Block block, Properties properties) {
        super(legacy, meta, block, properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable("block.legacyconnector.deepslate_ore", super.getName(stack));
    }

    @Override
    protected BlockState getPlacementState(BlockPlaceContext context) {
        int blockMeta = legacy().getMetadata(meta()) & 15;
        BlockState state = org.kylepitcock.legacyconnector.v1_12_2.bridge.SubtypeBlocks1122.canonical(getBlock().defaultBlockState().setValue(Legacy1122Block.META, blockMeta));
        return canPlace(context, state) ? state : null;
    }
}
