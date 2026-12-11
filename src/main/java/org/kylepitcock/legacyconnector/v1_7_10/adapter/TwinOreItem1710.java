package org.kylepitcock.legacyconnector.v1_7_10.adapter;

import legacyconnector.v1_7_10.net.minecraft.item.Item;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;

/** The item of a mod ore's deepslate variant: legacy code sees the ore's own item and metadata; placing it places the variant. */
public class TwinOreItem1710 extends LegacyBlockItemAdapter {
    private final LegacyBlockAdapter base;
    private final LegacyBlockAdapter twin;

    public TwinOreItem1710(LegacyBlockAdapter base, LegacyBlockAdapter twin, Item legacy, int meta, Properties properties) {
        super(twin, legacy, meta, properties);
        this.base = base;
        this.twin = twin;
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable("block.legacyconnector.deepslate_ore", super.getName(stack));
    }

    /** The legacy ItemBlock places the ore itself, which is then turned into the variant (same metadata). */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        var level = context.getLevel();
        BlockPos pos = new BlockPlaceContext(context).getClickedPos();
        BlockState before = level.getBlockState(pos);
        InteractionResult result = super.useOn(context);
        BlockState placed = level.getBlockState(pos);
        // the ore placed is the block or, for a subtype, one of its subtype blocks
        if (!level.isClientSide && placed != before && LegacyBlockAdapter.sameFamily(placed.getBlock(), base)) {
            level.setBlock(pos, twin.stateForMeta(LegacyBlockAdapter.metaOf(placed)), 2 | 16);
        }
        return result;
    }
}
