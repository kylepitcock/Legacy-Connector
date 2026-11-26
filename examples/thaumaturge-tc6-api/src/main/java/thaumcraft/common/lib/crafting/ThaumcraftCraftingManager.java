package thaumcraft.common.lib.crafting;

import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import thaumcraft.api.ThaumcraftApi;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.internal.IInternalMethodHandler;

/**
 * Compatibility entry point for addons that query the legacy object-aspect index.
 * Thaumaturge owns the modern index; the provider exposes it through the TC6 API handler.
 */
public final class ThaumcraftCraftingManager {
    private ThaumcraftCraftingManager() {}

    public static AspectList getObjectTags(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        IInternalMethodHandler methods = ThaumcraftApi.internalMethods;
        if (methods == null) return null;
        AspectList aspects = methods.getObjectAspects(stack);
        return aspects == null || aspects.size() == 0 ? null : aspects;
    }
}
