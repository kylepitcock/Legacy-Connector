package legacyconnector.v1_12_2.morph.avaritia.recipe;

import java.util.ArrayList;
import committee.nova.mods.avaritia.api.common.crafting.ITierCraftingRecipe;
import committee.nova.mods.avaritia.api.common.crafting.TierInput;
import committee.nova.mods.avaritia.common.crafting.recipe.ShapedTableCraftingRecipe;
import legacyconnector.v1_12_2.morph.avaritia.recipe.extreme.IExtremeRecipe;
import legacyconnector.v1_12_2.net.minecraft.inventory.InventoryCrafting;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.item.crafting.Ingredient;
import legacyconnector.v1_12_2.net.minecraft.util.NonNullList;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import legacyconnector.v1_12_2.net.minecraftforge.registries.IForgeRegistryEntry;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122;

final class NativeExtremeRecipe extends IForgeRegistryEntry.Impl<IExtremeRecipe> implements IExtremeRecipe {
    private final ITierCraftingRecipe recipe;

    NativeExtremeRecipe(ResourceLocation name, ITierCraftingRecipe recipe) {
        this.recipe = recipe;
        setRegistryName(name);
    }

    private TierInput input(InventoryCrafting inventory) {
        var stacks = new ArrayList<net.minecraft.world.item.ItemStack>(inventory.getSizeInventory());
        for (int i = 0; i < inventory.getSizeInventory(); i++) stacks.add(Stacks1122.toModern(inventory.getStackInSlot(i)));
        return TierInput.of(inventory.getWidth(), inventory.getHeight(), stacks, 4);
    }

    @Override public boolean matches(InventoryCrafting inv, World world) {
        var level = world == null ? AvaritiaRecipeManager.currentLevel() : world.mcc$levelObject();
        return level != null && recipe.matches(input(inv), level);
    }

    @Override public ItemStack getCraftingResult(InventoryCrafting inventory) {
        var level = AvaritiaRecipeManager.currentLevel();
        return level == null ? ItemStack.EMPTY : Stacks1122.fromModern(recipe.assemble(input(inventory), level.registryAccess()));
    }

    @Override public ItemStack getRecipeOutput() {
        var level = AvaritiaRecipeManager.currentLevel();
        return level == null ? ItemStack.EMPTY : Stacks1122.fromModern(recipe.getResultItem(level.registryAccess()));
    }

    @Override public boolean canFit(int width, int height) { return recipe.canCraftInDimensions(width, height); }
    @Override public boolean isShapedRecipe() { return recipe instanceof ShapedTableCraftingRecipe; }
    @Override public int getWidth() {
        return recipe instanceof ShapedTableCraftingRecipe shaped ? shaped.getWidth() : IExtremeRecipe.super.getWidth();
    }
    @Override public int getHeight() {
        return recipe instanceof ShapedTableCraftingRecipe shaped ? shaped.getHeight() : IExtremeRecipe.super.getHeight();
    }

    @Override public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> ingredients = NonNullList.create();
        for (var ingredient : recipe.getIngredients()) {
            if (ingredient.isEmpty()) ingredients.add(Ingredient.EMPTY);
            else ingredients.add(new Ingredient(java.util.Arrays.stream(ingredient.getItems())
                    .map(Stacks1122::fromModern).toArray(ItemStack[]::new)) {
                @Override public boolean apply(ItemStack stack) { return ingredient.test(Stacks1122.toModern(stack)); }
            });
        }
        return ingredients;
    }
}
