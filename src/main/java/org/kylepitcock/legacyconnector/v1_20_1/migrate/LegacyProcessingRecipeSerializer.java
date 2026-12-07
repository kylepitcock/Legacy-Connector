package org.kylepitcock.legacyconnector.v1_20_1.migrate;

import com.google.gson.JsonObject;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/**
 * Create's {@code ProcessingRecipeSerializer} of 1.20.1 for an addon that subclasses it to read and write extra recipe data as JSON or buffers. Create 6 reads
 * recipes through codecs, so these hooks keep their signatures (the subclass links) but are not called: only the standard processing fields are loaded.
 */
public class LegacyProcessingRecipeSerializer<R extends StandardProcessingRecipe<?>> extends StandardProcessingRecipe.Serializer<R> {
    public LegacyProcessingRecipeSerializer(StandardProcessingRecipe.Factory<R> factory) {
        super(factory);
    }

    protected void writeToJson(JsonObject json, ProcessingRecipe<?, ?> recipe) {
    }

    protected ProcessingRecipe<?, ?> readFromJson(ResourceLocation id, JsonObject json) {
        throw new UnsupportedOperationException("1.20.1 JSON recipe reading is not used on Create 6");
    }

    protected void writeToBuffer(FriendlyByteBuf buffer, ProcessingRecipe<?, ?> recipe) {
    }

    protected ProcessingRecipe<?, ?> readFromBuffer(ResourceLocation id, FriendlyByteBuf buffer) {
        throw new UnsupportedOperationException("1.20.1 buffer recipe reading is not used on Create 6");
    }
}
