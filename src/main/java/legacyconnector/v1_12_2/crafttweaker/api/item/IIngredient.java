package legacyconnector.v1_12_2.crafttweaker.api.item;

import java.util.List;

/** The item alternatives exposed by a 1.12 CraftTweaker ingredient. */
public interface IIngredient {
    Object getInternal();
    int getAmount();
    IIngredient amount(int amount);
    List<IItemStack> getItems();

    /** CraftTweaker 4 ingredients may also describe liquid alternatives. */
    default List<legacyconnector.v1_12_2.crafttweaker.api.liquid.ILiquidStack> getLiquids() {
        return List.of();
    }

    default IItemStack[] getItemArray() {
        return getItems().toArray(IItemStack[]::new);
    }
}
