package legacyconnector.v1_7_10.minetweaker.api.item;

import java.util.List;
import legacyconnector.v1_7_10.minetweaker.api.liquid.ILiquidStack;
import legacyconnector.v1_7_10.minetweaker.api.player.IPlayer;

/**
 * A recipe input as MineTweaker 3 add-ons see it. Most methods have defaults so small ingredient types stay small; a stack, an ore
 * dictionary entry and {@link IngredientAny} override what matters.
 */
public interface IIngredient {
    default String getMark() { return null; }
    int getAmount();
    List<IItemStack> getItems();
    default List<ILiquidStack> getLiquids() { return List.of(); }
    IIngredient amount(int amount);
    default IIngredient or(IIngredient ingredient) { return new IngredientOr(this, ingredient); }
    default IIngredient transform(IItemTransformer transformer) { return this; }
    default IIngredient only(IItemCondition condition) { return this; }
    default IIngredient marked(String mark) { return this; }
    default boolean matches(IItemStack item) {
        for (IItemStack candidate : getItems()) if (candidate.matchesExact(item)) return true;
        return false;
    }
    default boolean matchesExact(IItemStack item) { return matches(item); }
    default boolean matches(ILiquidStack liquid) { return false; }
    default boolean contains(IIngredient ingredient) {
        for (IItemStack item : ingredient.getItems()) if (!matches(item)) return false;
        return true;
    }
    default IItemStack applyTransform(IItemStack item, IPlayer byPlayer) { return item; }
    default boolean hasTransformers() { return false; }
    Object getInternal();
}
