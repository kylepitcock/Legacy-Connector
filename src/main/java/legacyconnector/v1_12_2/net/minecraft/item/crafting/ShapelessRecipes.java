package legacyconnector.v1_12_2.net.minecraft.item.crafting;

import legacyconnector.v1_12_2.net.minecraft.inventory.InventoryCrafting;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.util.NonNullList;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import legacyconnector.v1_12_2.net.minecraftforge.registries.IForgeRegistryEntry;

public class ShapelessRecipes extends IForgeRegistryEntry.Impl<IRecipe> implements IRecipe {
    private final ItemStack recipeOutput;
    public final NonNullList<Ingredient> recipeItems;
    private final String group;
    /** Forge: no ingredient matches by more than the item (subclasses of mods read it by reflection: Placebo's fast recipes, #393). */
    private final boolean isSimple;

    public ShapelessRecipes(String group, ItemStack output, NonNullList<Ingredient> ingredients) {
        this.group = group;
        this.recipeOutput = output;
        this.recipeItems = ingredients;
        boolean simple = true;
        if (ingredients != null) for (Ingredient i : ingredients) simple &= i == null || i.isSimple();
        this.isSimple = simple;
    }

    @Override
    public String getGroup() {
        return group;
    }

    @Override
    public ItemStack getRecipeOutput() {
        return recipeOutput;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        return recipeItems;
    }

    @Override
    public boolean canFit(int width, int height) {
        return width * height >= recipeItems.size();
    }

    /** Whether the grid's stacks match the ingredients one to one, in any order. */
    @Override
    public boolean matches(InventoryCrafting inv, World worldIn) {
        java.util.List<ItemStack> inputs = new java.util.ArrayList<>();
        for (int i = 0; i < inv.getSizeInventory(); ++i) {
            ItemStack s = inv.getStackInSlot(i);
            if (!s.isEmpty()) inputs.add(s);
        }
        return inputs.size() == recipeItems.size() && legacyconnector.v1_12_2.net.minecraftforge.common.util.RecipeMatcher.findMatches(inputs, recipeItems) != null;
    }

    @Override
    public ItemStack getCraftingResult(InventoryCrafting inv) {
        return recipeOutput.copy();
    }
}
