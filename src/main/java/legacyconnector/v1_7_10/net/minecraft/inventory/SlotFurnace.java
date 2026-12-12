package legacyconnector.v1_7_10.net.minecraft.inventory;

import legacyconnector.v1_7_10.cpw.mods.fml.common.FMLCommonHandler;
import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.entity.item.EntityXPOrb;
import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.init.Items;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.item.crafting.FurnaceRecipes;
import legacyconnector.v1_7_10.net.minecraft.stats.AchievementList;
import legacyconnector.v1_7_10.net.minecraft.world.World;

/**
 * A furnace output slot: nothing can be put in, the result can be taken. Taking it pays out the smelting experience, fires FML's
 * {@code ItemSmeltedEvent} (mods grant their achievements and stats from it: IC2's "Better than Iron") and grants the vanilla
 * smelting achievements, as 1.7.10's slot did.
 */
public class SlotFurnace extends Slot {
    private final EntityPlayer thePlayer;
    private int field_75228_b;

    public SlotFurnace(EntityPlayer player, IInventory inventory, int index, int x, int y) {
        super(inventory, index, x, y);
        this.thePlayer = player;
    }

    @Override
    public boolean isItemValid(ItemStack stack) {
        return false;
    }

    @Override
    public ItemStack decrStackSize(int amount) {
        if (getHasStack()) field_75228_b += Math.min(amount, ItemStack.mcc$get$stackSize(getStack()));
        return super.decrStackSize(amount);
    }

    @Override
    public void onPickupFromSlot(EntityPlayer player, ItemStack stack) {
        onCrafting(stack);
        super.onPickupFromSlot(player, stack);
    }

    @Override
    protected void onCrafting(ItemStack stack, int amount) {
        field_75228_b += amount;
        onCrafting(stack);
    }

    @Override
    protected void onCrafting(ItemStack stack) {
        World world = Entity.mcc$get$worldObj(thePlayer);
        stack.onCrafting(world, thePlayer, field_75228_b);
        if (world != null && !world.isRemote) {
            int i = field_75228_b;
            float f = FurnaceRecipes.smelting().getSmeltingExperience(stack);
            if (f == 0.0F) {
                i = 0;
            } else if (f < 1.0F) {
                int j = (int) Math.floor(i * f);
                if (j < Math.ceil(i * f) && Math.random() < i * f - j) ++j;
                i = j;
            }
            while (i > 0) {
                int k = EntityXPOrb.getXPSplit(i);
                i -= k;
                world.spawnEntityInWorld(new EntityXPOrb(world, Entity.mcc$get$posX(thePlayer), Entity.mcc$get$posY(thePlayer) + 0.5D,
                        Entity.mcc$get$posZ(thePlayer) + 0.5D, k));
            }
        }
        field_75228_b = 0;
        FMLCommonHandler.instance().firePlayerSmeltedEvent(thePlayer, stack);
        if (stack.getItem() == Items.iron_ingot) thePlayer.triggerAchievement(AchievementList.acquireIron);
        if (stack.getItem() == Items.cooked_fished) thePlayer.triggerAchievement(AchievementList.cookFish);
    }
}
