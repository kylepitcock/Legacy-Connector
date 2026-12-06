package legacyconnector.v1_7_10.minetweaker.api.item;

import java.util.ArrayList;
import java.util.List;

/** A quantity applied to an ingredient. */
public class IngredientStack implements IIngredient {
    private final IIngredient ingredient;
    private final int amount;
    public IngredientStack(IIngredient ingredient, int amount) { this.ingredient = ingredient; this.amount = amount; }
    @Override public int getAmount() { return amount; }
    @Override public List<IItemStack> getItems() {
        List<IItemStack> out = new ArrayList<>();
        for (IItemStack item : ingredient.getItems()) out.add(item.withAmount(amount));
        return out;
    }
    @Override public IIngredient amount(int amount) { return new IngredientStack(ingredient, amount); }
    @Override public boolean matches(IItemStack item) { return ingredient.matches(item); }
    @Override public Object getInternal() { return ingredient.getInternal(); }
    @Override public String toString() { return ingredient + " * " + amount; }
}
