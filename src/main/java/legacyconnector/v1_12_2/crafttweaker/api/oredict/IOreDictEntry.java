package legacyconnector.v1_12_2.crafttweaker.api.oredict;

import java.util.List;
import legacyconnector.v1_12_2.crafttweaker.api.item.IIngredient;
import legacyconnector.v1_12_2.crafttweaker.api.item.IItemStack;
import legacyconnector.v1_12_2.crafttweaker.api.item.IngredientStack;
import legacyconnector.v1_12_2.crafttweaker.api.minecraft.CraftTweakerMC;
import legacyconnector.v1_12_2.net.minecraftforge.oredict.OreDictionary;

public interface IOreDictEntry extends IIngredient {
    String getName();

    @Override default Object getInternal() { return getName(); }
    @Override default int getAmount() { return 1; }
    @Override default IIngredient amount(int count) { return new IngredientStack(this, count); }

    @Override
    default List<IItemStack> getItems() {
        return OreDictionary.getOres(getName()).stream().map(CraftTweakerMC::getIItemStack).toList();
    }

    default boolean isEmpty() { return OreDictionary.getOres(getName()).isEmpty(); }
    default IItemStack getFirstItem() {
        List<IItemStack> items = getItems();
        return items.isEmpty() ? null : items.getFirst();
    }
}
