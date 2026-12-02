package legacyconnector.v1_7_10.net.minecraft.inventory;

import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.entity.player.InventoryPlayer;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityBrewingStand;

/**
 * The 1.7.10 brewing stand container: potion slots 0-2, ingredient slot 3, then the player's inventory (4-30) and hotbar (31-39). Mods with
 * their own stands subclass it or replace it after calling the screen's constructor.
 */
public class ContainerBrewingStand extends Container {
    private final TileEntityBrewingStand tileBrewingStand;

    public ContainerBrewingStand(InventoryPlayer inventory, TileEntityBrewingStand stand) {
        this.tileBrewingStand = stand;
        addSlotToContainer(new Slot(stand, 0, 56, 46));
        addSlotToContainer(new Slot(stand, 1, 79, 53));
        addSlotToContainer(new Slot(stand, 2, 102, 46));
        addSlotToContainer(new Slot(stand, 3, 79, 17));
        for (int row = 0; row < 3; ++row) {
            for (int col = 0; col < 9; ++col) addSlotToContainer(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
        }
        for (int col = 0; col < 9; ++col) addSlotToContainer(new Slot(inventory, col, 8 + col * 18, 142));
    }

    @Override
    public boolean canInteractWith(EntityPlayer player) {
        return tileBrewingStand.isUseableByPlayer(player);
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer player, int index) {
        ItemStack copy = null;
        Slot slot = (Slot) inventorySlots.get(index);
        if (slot != null && slot.getHasStack()) {
            ItemStack stack = slot.getStack();
            copy = stack.copy();
            if (index < 4) {
                if (!mergeItemStack(stack, 4, 40, true)) return null;
            } else if (!mergeItemStack(stack, 0, 4, false)) {
                if (index < 31) {
                    if (!mergeItemStack(stack, 31, 40, false)) return null;
                } else if (!mergeItemStack(stack, 4, 31, false)) {
                    return null;
                }
            }
            if (stack.mcc$count() == 0) slot.putStack(null);
            else slot.onSlotChanged();
            if (stack.mcc$count() == copy.mcc$count()) return null;
            slot.onPickupFromSlot(player, stack);
        }
        return copy;
    }
}
