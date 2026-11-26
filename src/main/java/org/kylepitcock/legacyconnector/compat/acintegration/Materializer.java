package org.kylepitcock.legacyconnector.compat.acintegration;

import com.blamejared.crafttweaker.api.annotation.ZenRegister;
import com.blamejared.crafttweaker.api.ingredient.IIngredient;
import com.blamejared.crafttweaker.api.item.IItemStack;
import org.openzen.zencode.java.ZenCodeType;

@ZenRegister(modDeps = "acintegration")
@ZenCodeType.Name("mods.abyssalcraft.Materializer")
public final class Materializer {
    private static final Class<?> INGREDIENT = ACIIntegrationBridge.legacyIngredientType();
    private static final Class<?> STACK = ACIIntegrationBridge.legacyItemStackType();
    private static final Class<?> STACKS = ACIIntegrationBridge.legacyItemStackArrayType();
    private Materializer() {}

    @ZenCodeType.Method
    public static void addMaterialization(IIngredient input, IItemStack[] outputs) {
        ACIIntegrationBridge.materializer("addMaterialization", new Class<?>[]{INGREDIENT, STACKS},
                ACIIntegrationBridge.ingredient(input), ACIIntegrationBridge.items(outputs));
    }

    @ZenCodeType.Method
    public static void removeMaterialization(IItemStack output) {
        ACIIntegrationBridge.materializer("removeMaterialization", new Class<?>[]{STACK}, ACIIntegrationBridge.item(output));
    }
}
