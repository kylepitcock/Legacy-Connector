package legacyconnector.v1_7_10.minetweaker.api.minecraft;

import java.util.List;
import legacyconnector.v1_7_10.minetweaker.api.item.IIngredient;
import legacyconnector.v1_7_10.minetweaker.api.item.IItemStack;
import legacyconnector.v1_7_10.minetweaker.api.liquid.ILiquidStack;
import legacyconnector.v1_7_10.minetweaker.api.oredict.IOreDictEntry;
import legacyconnector.v1_7_10.minetweaker.mc1710.item.MCItemStack;
import legacyconnector.v1_7_10.minetweaker.mc1710.liquid.MCLiquidStack;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraftforge.fluids.FluidStack;
import legacyconnector.v1_7_10.net.minecraftforge.oredict.OreDictionary;

/** Stack conversion at the boundary between MineTweaker 3 add-ons and Minecraft (the subset that needs no NBT {@code IData}). */
public final class MineTweakerMC {
    private MineTweakerMC() {}

    public static ItemStack getItemStack(IItemStack value) {
        if (value == null) return null;
        Object internal = value.getInternal();
        if (internal instanceof ItemStack stack) return stack.copy();
        throw new IllegalArgumentException("Not a valid item stack: " + value);
    }

    public static ItemStack getItemStack(IIngredient value) {
        if (value == null) return null;
        List<IItemStack> alternatives = value.getItems();
        return alternatives.isEmpty() ? null : getItemStack(alternatives.get(0));
    }

    public static IItemStack getIItemStack(ItemStack stack) {
        return stack == null ? null : new MCItemStack(stack.copy());
    }

    public static IItemStack getIItemStackWildcardSize(ItemStack stack) {
        if (stack == null) return null;
        ItemStack copy = stack.copy();
        copy.mcc$setCount(1);
        return new MCItemStack(copy);
    }

    public static IItemStack getIItemStackWildcardSize(Item item, int meta) {
        return item == null ? null : new MCItemStack(new ItemStack(item, 1, meta));
    }

    public static IItemStack getIItemStackWildcard(Item item, int meta) {
        return getIItemStackWildcardSize(item, meta);
    }

    public static IItemStack getItemStack(Item item, int amount, int damage) {
        return item == null ? null : new MCItemStack(new ItemStack(item, amount, damage));
    }

    public static ItemStack[] getItemStacks(IItemStack... stacks) {
        if (stacks == null) return null;
        ItemStack[] out = new ItemStack[stacks.length];
        for (int i = 0; i < out.length; i++) out[i] = getItemStack(stacks[i]);
        return out;
    }

    public static ItemStack[] getItemStacks(List<IItemStack> stacks) {
        return stacks == null ? null : getItemStacks(stacks.toArray(new IItemStack[0]));
    }

    public static IItemStack[] getIItemStacks(ItemStack... stacks) {
        if (stacks == null) return null;
        IItemStack[] out = new IItemStack[stacks.length];
        for (int i = 0; i < out.length; i++) out[i] = getIItemStack(stacks[i]);
        return out;
    }

    public static IItemStack[] getIItemStacks(List<ItemStack> stacks) {
        return stacks == null ? null : getIItemStacks(stacks.toArray(new ItemStack[0]));
    }

    public static ItemStack[] getExamples(IIngredient ingredient) {
        return ingredient == null ? new ItemStack[0] : getItemStacks(ingredient.getItems());
    }

    public static IOreDictEntry getOreDict(String name) {
        return () -> name;
    }

    public static IIngredient getIIngredient(Object value) {
        if (value == null) return null;
        if (value instanceof IIngredient ingredient) return ingredient;
        if (value instanceof ItemStack stack) return getIItemStack(stack);
        if (value instanceof String name) return getOreDict(name);
        if (value instanceof FluidStack fluid) return new MCLiquidStack(fluid);
        throw new IllegalArgumentException("Not a valid ingredient: " + value);
    }

    public static FluidStack getLiquidStack(ILiquidStack value) {
        if (value == null) return null;
        Object internal = value.getInternal();
        if (internal instanceof FluidStack stack) return stack.copy();
        throw new IllegalArgumentException("Not a valid liquid stack: " + value);
    }

    public static FluidStack[] getLiquidStacks(ILiquidStack[] values) {
        if (values == null) return null;
        FluidStack[] out = new FluidStack[values.length];
        for (int i = 0; i < out.length; i++) out[i] = getLiquidStack(values[i]);
        return out;
    }

    /** The player as MineTweaker's {@code IPlayer}; null for a client-side player (commands only exist on the server). */
    public static legacyconnector.v1_7_10.minetweaker.api.player.IPlayer getIPlayer(legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player) {
        return player != null && player.mcc$player() instanceof net.minecraft.server.level.ServerPlayer sp
                ? org.kylepitcock.legacyconnector.compat.minetweaker.MineTweakerHost1710.player(sp.createCommandSourceStack()) : null;
    }

    /** A converted wildcard stack matches any damage. */
    public static boolean isWildcard(ItemStack stack) {
        return stack != null && stack.getItemDamage() == OreDictionary.WILDCARD_VALUE;
    }

    /** Supplies a Minecraft stack for native CraftTweaker's {@code IItemStack.of(stack)}. */
    public static net.minecraft.world.item.ItemStack toModern(IItemStack value) {
        ItemStack legacy = getItemStack(value);
        return legacy == null ? net.minecraft.world.item.ItemStack.EMPTY : ItemStack.mcc$toModern(legacy);
    }

    /** Accepts the stack exposed by native CraftTweaker's {@code IItemStack.getInternal()}. */
    public static IItemStack fromModern(net.minecraft.world.item.ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        return new MCItemStack(ItemStack.mcc$wrap(stack.copy()));
    }
}
