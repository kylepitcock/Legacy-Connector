package legacyconnector.v1_12_2.crafttweaker.api.minecraft;

import java.util.Arrays;
import java.util.List;
import legacyconnector.v1_12_2.crafttweaker.api.item.IIngredient;
import legacyconnector.v1_12_2.crafttweaker.api.item.IItemStack;
import legacyconnector.v1_12_2.crafttweaker.api.oredict.IOreDictEntry;
import legacyconnector.v1_12_2.net.minecraft.item.Item;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122;

/** Stack conversion at the boundary between CraftTweaker add-ons and Minecraft. */
public final class CraftTweakerMC {
    private CraftTweakerMC() {}

    public static IOreDictEntry getOreDict(String name) {
        return () -> name;
    }

    public static ItemStack getItemStack(IItemStack value) {
        if (value == null) return ItemStack.EMPTY;
        Object internal = value.getInternal();
        if (internal instanceof ItemStack stack) return stack.copy();
        if (internal instanceof net.minecraft.world.item.ItemStack modern) return Stacks1122.fromModern(modern.copy());
        throw new IllegalArgumentException("Not a valid item stack: " + value);
    }

    public static ItemStack getItemStack(IIngredient value) {
        if (value == null) return ItemStack.EMPTY;
        List<IItemStack> alternatives = value.getItems();
        return alternatives.isEmpty() ? ItemStack.EMPTY : getItemStack(alternatives.getFirst());
    }

    public static IItemStack getIItemStack(ItemStack stack) {
        return stack == null || stack.isEmpty() ? null : new StackValue(stack.copy());
    }

    public static IItemStack getItemStack(Item item, int amount, int damage) {
        return getIItemStack(new ItemStack(item, amount, damage));
    }

    public static ItemStack[] getItemStacks(IItemStack... stacks) {
        return stacks == null ? null : getItemStacks(Arrays.asList(stacks));
    }

    public static ItemStack[] getItemStacks(List<IItemStack> stacks) {
        if (stacks == null) return null;
        ItemStack[] out = new ItemStack[stacks.size()];
        for (int i = 0; i < out.length; i++) {
            IItemStack value = stacks.get(i);
            if (value == null) out[i] = ItemStack.EMPTY;
            else if (value.getInternal() instanceof ItemStack stack && !stack.isEmpty()) out[i] = stack;
        }
        return out;
    }

    public static IItemStack[] getIItemStacks(ItemStack... stacks) {
        return stacks == null ? null : getIItemStacks(Arrays.asList(stacks));
    }

    public static IItemStack[] getIItemStacks(List<ItemStack> stacks) {
        return stacks == null ? null : stacks.stream().map(CraftTweakerMC::getIItemStack).toArray(IItemStack[]::new);
    }

    /** Accepts the stack exposed by CraftTweaker 21 IItemStack.getInternal(). */
    public static IItemStack fromModern(net.minecraft.world.item.ItemStack stack) {
        return stack == null || stack.isEmpty() ? null : getIItemStack(Stacks1122.fromModern(stack));
    }

    /** Supplies a Minecraft stack suitable for CraftTweaker 21 IItemStack.of(stack). */
    public static net.minecraft.world.item.ItemStack toModern(IItemStack stack) {
        return Stacks1122.toModern(getItemStack(stack));
    }

    // Early 1.12 registry callbacks can create stacks before the modern registry has their flattened item.
    // Keep the legacy stack intact until a native consumer actually asks for it.
    private record StackValue(ItemStack stack) implements IItemStack {
        @Override public Object getInternal() { return stack; }
        @Override public int getAmount() { return stack.getCount(); }
        @Override public String getName() { return stack.getTranslationKey(); }
        @Override public String getDisplayName() { return stack.getDisplayName(); }
        @Override public int getDamage() { return stack.getItemDamage(); }
        @Override public int getMetadata() { return stack.getMetadata(); }
        @Override public int getMaxStackSize() { return stack.getMaxStackSize(); }
        @Override public boolean isEmpty() { return stack.isEmpty(); }
        @Override public boolean hasTag() { return stack.hasTagCompound(); }

        @Override
        public IItemStack withDamage(int damage) {
            ItemStack copy = stack.copy();
            copy.setItemDamage(damage);
            return new StackValue(copy);
        }

        @Override
        public IItemStack withAmount(int amount) {
            ItemStack copy = stack.copy();
            copy.setCount(amount);
            return new StackValue(copy);
        }
    }
}
