package org.kylepitcock.legacyconnector.mixin;

import java.util.Map;
import net.minecraft.client.color.block.BlockColor;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Access existing native block color handlers before a legacy wrapper replaces them. */
@Mixin(BlockColors.class)
public interface BlockColorsAccess {
    @Accessor("blockColors")
    Map<Block, BlockColor> legacyconnector$blockColors();
}
