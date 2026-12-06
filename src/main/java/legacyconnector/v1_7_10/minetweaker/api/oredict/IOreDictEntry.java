package legacyconnector.v1_7_10.minetweaker.api.oredict;

import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_7_10.minetweaker.api.item.IIngredient;
import legacyconnector.v1_7_10.minetweaker.api.item.IItemStack;
import legacyconnector.v1_7_10.minetweaker.api.item.IngredientStack;
import legacyconnector.v1_7_10.minetweaker.api.minecraft.MineTweakerMC;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraftforge.oredict.OreDictionary;

/** An ore dictionary name used as an ingredient; contents are read live from the legacy ore dictionary. */
public interface IOreDictEntry extends IIngredient {
    String getName();

    @Override default Object getInternal() { return getName(); }
    @Override default int getAmount() { return 1; }
    @Override default IIngredient amount(int count) { return new IngredientStack(this, count); }

    @Override default List<IItemStack> getItems() {
        List<IItemStack> out = new ArrayList<>();
        for (ItemStack stack : OreDictionary.getOres(getName())) out.add(MineTweakerMC.getIItemStack(stack));
        return out;
    }
    default boolean isEmpty() { return OreDictionary.getOres(getName()).isEmpty(); }
    default IItemStack getFirstItem() {
        List<IItemStack> items = getItems();
        return items.isEmpty() ? null : items.get(0);
    }
    default void add(IItemStack item) {
        ItemStack stack = MineTweakerMC.getItemStack(item);
        if (stack != null) OreDictionary.registerOre(getName(), stack);
    }
    default void addItems(IItemStack[] items) { for (IItemStack item : items) add(item); }
    default void addAll(IOreDictEntry other) { for (IItemStack item : other.getItems()) add(item); }
    default boolean contains(IItemStack item) {
        for (IItemStack candidate : getItems()) if (candidate.matchesExact(item)) return true;
        return false;
    }
}
