package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import legacyconnector.v1_12_2.net.minecraft.inventory.InventoryCrafting;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.item.crafting.IRecipe;
import legacyconnector.v1_12_2.net.minecraft.util.NonNullList;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import legacyconnector.v1_12_2.net.minecraftforge.registries.IForgeRegistryEntry;

/**
 * The game's own crafting recipes as the last entry of a walk over the recipe registry. 1.12 held vanilla's recipes there, and
 * autocrafters find the recipe for their grid by walking it and asking each {@code matches} (Botania's Crafty Crate): vanilla's and
 * modern mods' are data pack recipes now, so one entry stands for all of them. Only while a server runs.
 */
public final class ModernRecipes1122 extends IForgeRegistryEntry.Impl<IRecipe> implements IRecipe {
    private static ModernRecipes1122 instance;
    private World world;
    private ItemStack result = ItemStack.EMPTY;

    private ModernRecipes1122() {
        setRegistryName(new ResourceLocation("legacyconnector", "modern_recipes"));
    }

    static synchronized IRecipe iterated() {
        if (net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer() == null) return null;
        if (instance == null) instance = new ModernRecipes1122();
        return instance;
    }

    @Override
    public boolean matches(InventoryCrafting inv, World worldIn) {
        ItemStack found = Crafting1122.modernResult(inv, worldIn);
        if (found.isEmpty()) return false;
        world = worldIn;
        result = found;
        return true;
    }

    @Override
    public ItemStack getCraftingResult(InventoryCrafting inv) {
        return world == null ? ItemStack.EMPTY : Crafting1122.modernResult(inv, world);
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(InventoryCrafting inv) {
        var rest = world == null ? null : Crafting1122.modernRemaining(inv, world);
        return rest != null ? rest : IRecipe.super.getRemainingItems(inv);
    }

    @Override
    public boolean canFit(int width, int height) {
        return true;
    }

    /** The result of the grid matched last. */
    @Override
    public ItemStack getRecipeOutput() {
        return result.copy();
    }

    @Override
    public boolean isDynamic() {
        return true;
    }
}
