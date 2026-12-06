package legacyconnector.v1_7_10.minetweaker.api.item;

import java.util.ArrayList;
import java.util.List;

/** Either of two ingredients. */
public class IngredientOr implements IIngredient {
    private final IIngredient first, second;
    public IngredientOr(IIngredient first, IIngredient second) { this.first = first; this.second = second; }
    @Override public int getAmount() { return first.getAmount(); }
    @Override public List<IItemStack> getItems() {
        List<IItemStack> out = new ArrayList<>(first.getItems());
        out.addAll(second.getItems());
        return out;
    }
    @Override public IIngredient amount(int amount) { return new IngredientOr(first.amount(amount), second.amount(amount)); }
    @Override public Object getInternal() { return null; }
}
