package org.kylepitcock.legacyconnector.mixin;

import java.util.Map;
import net.minecraft.client.color.item.ItemColor;
import net.minecraft.client.color.item.ItemColors;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Access existing native item color handlers before a legacy wrapper replaces them. */
@Mixin(ItemColors.class)
public interface ItemColorsAccess {
    @Accessor("itemColors")
    Map<Item, ItemColor> legacyconnector$itemColors();
}
