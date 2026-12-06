package org.kylepitcock.legacyconnector.core.recipe;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Vanilla shaped-recipe data and behavior, matching the authored orientation only. */
public final class StrictShapedRecipe extends ShapedRecipe {
    public static final DeferredRegister<RecipeSerializer<?>> REGISTER = DeferredRegister.create(Registries.RECIPE_SERIALIZER, "legacyconnector");
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<StrictShapedRecipe>> SERIALIZER =
            REGISTER.register("strict_shaped", () -> new RecipeSerializer<>() {
                @Override public MapCodec<StrictShapedRecipe> codec() { return CODEC; }
                @Override public StreamCodec<RegistryFriendlyByteBuf, StrictShapedRecipe> streamCodec() { return STREAM; }
            });
    public static final MapCodec<StrictShapedRecipe> CODEC = RecipeSerializer.SHAPED_RECIPE.codec().xmap(StrictShapedRecipe::new, r -> r.delegate);
    public static final StreamCodec<RegistryFriendlyByteBuf, StrictShapedRecipe> STREAM =
            RecipeSerializer.SHAPED_RECIPE.streamCodec().map(StrictShapedRecipe::new, r -> r.delegate);

    private final ShapedRecipe delegate;

    public StrictShapedRecipe(ShapedRecipe delegate) {
        super(delegate.getGroup(), delegate.category(), delegate.pattern, delegate.getResultItem(null), delegate.showNotification());
        this.delegate = delegate;
    }

    @Override public boolean matches(CraftingInput input, Level level) {
        if (input.width() != pattern.width() || input.height() != pattern.height()) return false;
        for (int i = 0; i < pattern.ingredients().size(); i++) {
            if (!pattern.ingredients().get(i).test(input.getItem(i))) return false;
        }
        return true;
    }

    @Override public RecipeSerializer<?> getSerializer() { return SERIALIZER.get(); }
}
