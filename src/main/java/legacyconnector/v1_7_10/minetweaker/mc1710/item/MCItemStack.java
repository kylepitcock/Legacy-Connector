package legacyconnector.v1_7_10.minetweaker.mc1710.item;

import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_7_10.minetweaker.api.item.IIngredient;
import legacyconnector.v1_7_10.minetweaker.api.item.IItemDefinition;
import legacyconnector.v1_7_10.minetweaker.api.item.IItemStack;
import legacyconnector.v1_7_10.minetweaker.api.item.WeightedItemStack;
import legacyconnector.v1_7_10.minetweaker.api.liquid.ILiquidStack;
import legacyconnector.v1_7_10.minetweaker.api.oredict.IOreDictEntry;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraftforge.oredict.OreDictionary;

/**
 * A legacy item stack seen through MineTweaker 3's {@code IItemStack}. The legacy stack stays intact until a native consumer
 * asks for it (see {@code MineTweakerMC.toModern}); a damage of {@link OreDictionary#WILDCARD_VALUE} means "any damage".
 * Item-level setters (max stack size, durability, hardness) are accepted and ignored: they were ZenScript property writes
 * and have no native counterpart on a registered item.
 */
public class MCItemStack implements IItemStack {
    private final ItemStack stack;

    public MCItemStack(ItemStack stack) {
        this.stack = stack;
    }

    public ItemStack getStack() { return stack; }

    @Override public Object getInternal() { return stack; }
    @Override public int getAmount() { return stack.mcc$count(); }
    @Override public List<IItemStack> getItems() { return List.of(this); }

    @Override
    public IItemDefinition getDefinition() {
        Item item = stack.getItem();
        String id = Item.itemRegistry.getNameForObject(item);
        return new IItemDefinition() {
            @Override public String getId() { return id; }
            @Override public String getName() { return item.getUnlocalizedName(); }
            @Override public IItemStack makeStack(int meta) { return new MCItemStack(new ItemStack(item, 1, meta)); }
            @Override public List<IOreDictEntry> getOres() { return MCItemStack.this.getOres(); }
        };
    }

    @Override public String getName() { return Item.itemRegistry.getNameForObject(stack.getItem()); }
    @Override public String getDisplayName() { return stack.getDisplayName(); }
    @Override public void setDisplayName(String name) { stack.setStackDisplayName(name); }
    @Override public int getMaxStackSize() { return stack.getMaxStackSize(); }
    @Override public void setMaxStackSize(int size) { /* item property: no native counterpart */ }
    @Override public float getBlockHardness() { return 0F; }
    @Override public void setBlockHardness(float hardness) { /* block property: no native counterpart */ }
    @Override public int getDamage() { return stack.getItemDamage(); }
    @Override public int getMaxDamage() { return stack.getMaxDamage(); }
    @Override public void setMaxDamage(int damage) { /* item property: no native counterpart */ }
    @Override public ILiquidStack getLiquid() { return null; }

    @Override public IItemStack amount(int amount) { return withAmount(amount); }
    @Override public WeightedItemStack percent(float chance) { return new WeightedItemStack(this, chance / 100F); }
    @Override public WeightedItemStack weight(float chance) { return new WeightedItemStack(this, chance); }

    @Override
    public IIngredient anyDamage() {
        ItemStack copy = stack.copy();
        copy.setItemDamage(OreDictionary.WILDCARD_VALUE);
        return new MCItemStack(copy);
    }

    @Override
    public IItemStack withDamage(int damage) {
        ItemStack copy = stack.copy();
        copy.setItemDamage(damage);
        return new MCItemStack(copy);
    }

    @Override
    public IItemStack withAmount(int amount) {
        ItemStack copy = stack.copy();
        copy.mcc$setCount(amount);
        return new MCItemStack(copy);
    }

    @Override public IItemStack anyAmount() { return withAmount(-1); }

    @Override
    public List<IOreDictEntry> getOres() {
        List<IOreDictEntry> out = new ArrayList<>();
        for (int id : OreDictionary.getOreIDs(stack)) {
            String name = OreDictionary.getOreName(id);
            out.add(() -> name);
        }
        return out;
    }

    @Override public boolean matches(IItemStack other) { return matchesExact(other); }

    @Override
    public boolean matchesExact(IItemStack other) {
        if (!(other instanceof MCItemStack o)) return false;
        if (stack.getItem() != o.stack.getItem()) return false;
        int damage = stack.getItemDamage(), otherDamage = o.stack.getItemDamage();
        return damage == OreDictionary.WILDCARD_VALUE || otherDamage == OreDictionary.WILDCARD_VALUE || damage == otherDamage;
    }

    @Override public boolean equals(Object o) {
        return o instanceof MCItemStack m && stack.getItem() == m.stack.getItem() && stack.getItemDamage() == m.stack.getItemDamage()
                && stack.mcc$count() == m.stack.mcc$count();
    }

    @Override public int hashCode() { return java.util.Objects.hash(stack.getItem(), stack.getItemDamage(), stack.mcc$count()); }
    @Override public String toString() { return "<" + getName() + (stack.getItemDamage() == 0 ? "" : ":" + stack.getItemDamage()) + ">"
            + (stack.mcc$count() > 1 ? " * " + stack.mcc$count() : ""); }
}
