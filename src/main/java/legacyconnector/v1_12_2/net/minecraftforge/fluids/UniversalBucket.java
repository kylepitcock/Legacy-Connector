package legacyconnector.v1_12_2.net.minecraftforge.fluids;

import legacyconnector.v1_12_2.net.minecraft.item.Item;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;

/**
 * Forge's bucket for any fluid. The modern game has no universal bucket item; mods that make their own subclass get the container
 * rules (capacity, empty container); filled buckets of vanilla fluids are the vanilla buckets.
 */
public class UniversalBucket extends Item {
    private final int capacity;
    private final ItemStack empty;
    private final boolean nbtSensitive;

    public UniversalBucket() {
        this(Fluid.BUCKET_VOLUME, new ItemStack(legacyconnector.v1_12_2.net.minecraft.init.Items.BUCKET), false);
    }

    public UniversalBucket(int capacity, ItemStack empty, boolean nbtSensitive) {
        this.capacity = capacity;
        this.empty = empty;
        this.nbtSensitive = nbtSensitive;
        setMaxStackSize(1);
        setCreativeTab(legacyconnector.v1_12_2.net.minecraft.creativetab.CreativeTabs.MISC);
        setHasSubtypes(true);
    }

    /**
     * A bucket filled with the fluid: Forge's universal bucket gives {@link FluidUtil#getFilledBucket} (vanilla's buckets for water and lava,
     * the fluid's modern bucket otherwise); a mod's own universal bucket keeps the fluid in its tag, as Forge did.
     */
    public static ItemStack getFilledBucket(UniversalBucket item, Fluid fluid) {
        if (item == null || item == legacyconnector.v1_12_2.net.minecraftforge.common.ForgeModContainer.mcc$get$universalBucket(null) || fluid == null
                || fluid == FluidRegistry.WATER || fluid == FluidRegistry.LAVA) {
            return FluidUtil.getFilledBucket(new FluidStack(fluid, item == null ? Fluid.BUCKET_VOLUME : item.getCapacity()));
        }
        ItemStack bucket = new ItemStack(item);
        var tag = new legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound();
        new FluidStack(fluid, item.getCapacity()).writeToNBT(tag);
        bucket.setTagCompound(tag);
        return bucket;
    }

    /** The fluid in the bucket's tag (Forge's format), or null. */
    public FluidStack getFluid(ItemStack container) {
        return container == null ? null : FluidStack.loadFluidStackFromNBT(container.getTagCompound());
    }

    @Override
    public legacyconnector.v1_12_2.net.minecraftforge.common.capabilities.ICapabilityProvider initCapabilities(ItemStack stack,
            legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound nbt) {
        return new legacyconnector.v1_12_2.net.minecraftforge.fluids.capability.wrappers.FluidBucketWrapper(stack);
    }

    public int getCapacity() {
        return capacity;
    }

    public ItemStack getEmpty() {
        return empty;
    }

    public boolean isNbtSensitive() {
        return nbtSensitive;
    }

    /**
     * Forge 1.12's placing of a filled bucket: ray trace the block looked at, put the fluid on the side clicked (when the player may edit there) and
     * hand back the emptied container; a mod's bucket that calls {@code super.onItemRightClick} (Betweenlands' Weedwood bucket) relies on it.
     */
    @Override
    public legacyconnector.v1_12_2.net.minecraft.util.ActionResult<ItemStack> onItemRightClick(legacyconnector.v1_12_2.net.minecraft.world.World world,
            legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer player, legacyconnector.v1_12_2.net.minecraft.util.EnumHand hand) {
        var result = legacyconnector.v1_12_2.net.minecraft.util.EnumActionResult.PASS;
        ItemStack stack = player.getHeldItem(hand);
        FluidStack fluidStack = getFluid(stack);
        // an empty bucket is filled by the pick-up handling, not here
        if (fluidStack == null) return new legacyconnector.v1_12_2.net.minecraft.util.ActionResult<>(result, stack);
        var hit = rayTrace(world, player, false);
        if (hit == null || hit.typeOfHit != legacyconnector.v1_12_2.net.minecraft.util.math.RayTraceResult.Type.BLOCK) {
            return new legacyconnector.v1_12_2.net.minecraft.util.ActionResult<>(result, stack);
        }
        var clickPos = hit.getBlockPos();
        if (world.isBlockModifiable(player, clickPos)) {
            var targetPos = clickPos.offset(hit.sideHit);
            if (player.canPlayerEdit(targetPos, hit.sideHit, stack)) {
                FluidActionResult placed = FluidUtil.tryPlaceFluid(player, world, targetPos, stack, fluidStack);
                if (placed.isSuccess()) {
                    boolean creative = player.mcc$player() != null && player.mcc$player().getAbilities().instabuild;
                    if (creative) return new legacyconnector.v1_12_2.net.minecraft.util.ActionResult<>(
                            legacyconnector.v1_12_2.net.minecraft.util.EnumActionResult.SUCCESS, stack);
                    stack.shrink(1);
                    ItemStack drained = placed.getResult();
                    ItemStack emptyStack = drained != null && !drained.isEmpty() ? drained.copy() : getEmpty().copy();
                    if (stack.isEmpty()) return new legacyconnector.v1_12_2.net.minecraft.util.ActionResult<>(
                            legacyconnector.v1_12_2.net.minecraft.util.EnumActionResult.SUCCESS, emptyStack);
                    legacyconnector.v1_12_2.net.minecraftforge.items.ItemHandlerHelper.giveItemToPlayer(player, emptyStack);
                    return new legacyconnector.v1_12_2.net.minecraft.util.ActionResult<>(
                            legacyconnector.v1_12_2.net.minecraft.util.EnumActionResult.SUCCESS, stack);
                }
            }
        }
        return new legacyconnector.v1_12_2.net.minecraft.util.ActionResult<>(legacyconnector.v1_12_2.net.minecraft.util.EnumActionResult.FAIL, stack);
    }
}
