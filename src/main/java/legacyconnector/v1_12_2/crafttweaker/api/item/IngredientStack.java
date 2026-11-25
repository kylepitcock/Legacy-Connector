package legacyconnector.v1_12_2.crafttweaker.api.item;

import java.util.List;

/** A quantity applied to an ingredient. Legacy integrations reflect on the ingredient field. */
public class IngredientStack implements IIngredient {
    private final IIngredient ingredient;
    private final int amount;

    public IngredientStack(IIngredient ingredient, int amount) {
        this.ingredient = ingredient;
        this.amount = amount;
    }

    @Override public Object getInternal() { return ingredient; }
    @Override public int getAmount() { return amount; }
    @Override public List<IItemStack> getItems() { return ingredient.getItems(); }
    @Override public IIngredient amount(int amount) { return new IngredientStack(ingredient, amount); }

    @Override
    public IItemStack[] getItemArray() {
        IItemStack[] items = ingredient.getItemArray();
        for (int i = 0; i < items.length; i++) items[i] = items[i].withAmount(amount);
        return items;
    }
}
