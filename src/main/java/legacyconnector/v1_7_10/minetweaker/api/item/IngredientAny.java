package legacyconnector.v1_7_10.minetweaker.api.item;

import java.util.List;

/** Matches any item. */
public class IngredientAny implements IIngredient {
    public static final IngredientAny INSTANCE = new IngredientAny();
    public static Object INTERNAL_ANY = new Object();
    @Override public int getAmount() { return 1; }
    @Override public List<IItemStack> getItems() { return List.of(); }
    @Override public IIngredient amount(int amount) { return this; }
    @Override public boolean matches(IItemStack item) { return true; }
    @Override public boolean contains(IIngredient ingredient) { return true; }
    @Override public Object getInternal() { return INTERNAL_ANY; }
    @Override public String toString() { return "<*>"; }
}
