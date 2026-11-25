package legacyconnector.v1_12_2.morph.avaritia.recipe.extreme;

import legacyconnector.v1_12_2.net.minecraft.inventory.InventoryCrafting;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.item.crafting.Ingredient;
import legacyconnector.v1_12_2.net.minecraft.util.NonNullList;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import legacyconnector.v1_12_2.net.minecraftforge.common.ForgeHooks;
import legacyconnector.v1_12_2.net.minecraftforge.registries.IForgeRegistryEntry;

public interface IExtremeRecipe extends IForgeRegistryEntry<IExtremeRecipe> {
    boolean matches(InventoryCrafting inv, World world);
    boolean canFit(int width, int height);
    ItemStack getRecipeOutput();
    default ItemStack getCraftingResult(InventoryCrafting inv) { return getRecipeOutput(); }
    default NonNullList<ItemStack> getRemainingItems(InventoryCrafting inv) { return ForgeHooks.defaultRecipeGetRemainingItems(inv); }
    default NonNullList<Ingredient> getIngredients() { return NonNullList.create(); }
    default boolean isShapedRecipe() { return false; }
    default int getWidth() { throw new UnsupportedOperationException(); }
    default int getHeight() { throw new UnsupportedOperationException(); }
}
