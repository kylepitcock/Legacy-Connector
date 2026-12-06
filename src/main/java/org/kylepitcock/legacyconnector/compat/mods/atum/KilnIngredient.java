package org.kylepitcock.legacyconnector.compat.mods.atum;

import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import legacyconnector.v1_12_2.net.minecraftforge.registries.IForgeRegistry;

/** The original kiln recipe supplies its own ingredient matcher through this interface. */
public interface KilnIngredient {
    boolean isValidInput(ItemStack stack);

    static ResourceLocation resolve(IForgeRegistry<?> registry, ResourceLocation id, ItemStack input, ItemStack output) {
        if (!(registry.getValue(id) instanceof KilnIngredient existing) || existing.isValidInput(input)) return id;
        return new ResourceLocation(id.getNamespace(), "kiln/" + key(input) + "/to/" + key(output));
    }

    private static String key(ItemStack stack) {
        ResourceLocation item = stack.getItem().getRegistryName();
        return item.getNamespace() + "/" + item.getPath() + "/" + stack.getMetadata();
    }
}
