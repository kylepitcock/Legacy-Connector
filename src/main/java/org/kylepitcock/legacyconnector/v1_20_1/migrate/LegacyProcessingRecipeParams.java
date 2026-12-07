package org.kylepitcock.legacyconnector.v1_20_1.migrate;

import com.simibubi.create.content.processing.recipe.ProcessingRecipeParams;
import net.minecraft.resources.ResourceLocation;

/**
 * Create 0.5/6.0 (1.20.1) {@code ProcessingRecipeBuilder.ProcessingRecipeParams}: its constructor took the recipe id. Create 6 (1.21.1) keeps no id in the
 * params; a translated addon class that extends the params class extends this one ({@code Mc1201Migration.swapProcessingRecipeSuper}) and the id is dropped.
 */
public class LegacyProcessingRecipeParams extends ProcessingRecipeParams {
    public boolean keepHeldItem;

    public LegacyProcessingRecipeParams(ResourceLocation id) {
        super();
    }
}
