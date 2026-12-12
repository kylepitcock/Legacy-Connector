package org.kylepitcock.legacyconnector.v1_12_2.adapter;

import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_12_2.net.minecraft.block.Block;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.HitResult;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.TwinOres1122;

/** The deepslate variant of a mod ore: the same legacy block, whose drops and pick-block of itself are the variant's item. */
public class TwinOreBlock1122 extends Legacy1122Block {
    public TwinOreBlock1122(Block legacy, Properties properties) {
        super(legacy, properties);
    }

    @Override
    public MutableComponent getName() {
        return Component.translatable("block.legacyconnector.deepslate_ore", super.getName());
    }

    /** Legacy mining code (area hammers, drills) drops the stone ore's item for this block: remembered so those drops become the variant's. */
    @Override
    public void onRemove(BlockState state, net.minecraft.world.level.Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && newState.getBlock() != this) TwinOres1122.removed(level, pos, this);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : super.getDrops(state, params)) out.add(own(s));
        return out;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return own(super.getCloneItemStack(level, pos, state));
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return own(super.getCloneItemStack(state, target, level, pos, player));
    }

    /** A stack of the stone ore's item as the variant's (the legacy code only knows the one ore). */
    private ItemStack own(ItemStack stack) {
        var twin = stack.isEmpty() ? null : TwinOres1122.twinItem(stack.getItem());
        // the variant's item places the variant of the original block; a split block's other variants are the same legacy block's
        return twin == null || !(twin instanceof net.minecraft.world.item.BlockItem b)
                || !(b.getBlock() == this || b.getBlock() instanceof TwinOreBlock1122 other && other.legacy() == legacy())
                ? stack : new ItemStack(twin.builtInRegistryHolder(), stack.getCount(), stack.getComponentsPatch());
    }
}
