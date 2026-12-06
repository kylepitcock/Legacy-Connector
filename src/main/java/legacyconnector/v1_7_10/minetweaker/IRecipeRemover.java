package legacyconnector.v1_7_10.minetweaker;

import java.util.List;
import legacyconnector.v1_7_10.minetweaker.api.item.IIngredient;

/** MineTweaker 3's recipe remover hook; the native CraftTweaker removes recipes by its own scripts, so registered removers are not queried. */
public interface IRecipeRemover {
    List<IUndoableAction> remove(IIngredient output);
}
