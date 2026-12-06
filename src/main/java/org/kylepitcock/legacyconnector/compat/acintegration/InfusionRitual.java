package org.kylepitcock.legacyconnector.compat.acintegration;

import com.blamejared.crafttweaker.api.annotation.ZenRegister;
import com.blamejared.crafttweaker.api.ingredient.IIngredient;
import com.blamejared.crafttweaker.api.item.IItemStack;
import org.openzen.zencode.java.ZenCodeType;

@ZenRegister(modDeps = "acintegration")
@ZenCodeType.Name("mods.abyssalcraft.InfusionRitual")
public final class InfusionRitual {
    private static final Class<?> STACK = ACIIntegrationBridge.legacyItemStackType();
    private static final Class<?> INGREDIENT = ACIIntegrationBridge.legacyIngredientType();
    private static final Class<?> INGREDIENTS = ACIIntegrationBridge.legacyIngredientArrayType();
    private InfusionRitual() {}

    @ZenCodeType.Method
    public static void addRitual(String name, int bookType, int dimension, float energy, boolean sacrificeRequired,
                                IItemStack output, IIngredient sacrifice, IIngredient[] offerings) {
        ACIIntegrationBridge.infusionRitual("addRitual",
                new Class<?>[]{String.class, int.class, int.class, float.class, boolean.class, STACK, INGREDIENT, INGREDIENTS},
                name, bookType, dimension, energy, sacrificeRequired, ACIIntegrationBridge.item(output),
                ACIIntegrationBridge.ingredient(sacrifice), ACIIntegrationBridge.ingredients(offerings));
    }

    @ZenCodeType.Method
    public static void addRitual(String name, int bookType, int dimension, float energy, boolean sacrificeRequired,
                                IItemStack output, IIngredient sacrifice, IIngredient[] offerings, boolean nbtSensitive) {
        ACIIntegrationBridge.infusionRitual("addRitual",
                new Class<?>[]{String.class, int.class, int.class, float.class, boolean.class, STACK, INGREDIENT, INGREDIENTS, boolean.class},
                name, bookType, dimension, energy, sacrificeRequired, ACIIntegrationBridge.item(output),
                ACIIntegrationBridge.ingredient(sacrifice), ACIIntegrationBridge.ingredients(offerings), nbtSensitive);
    }

    @ZenCodeType.Method
    public static void addRitual(String name, int bookType, int dimension, float energy, boolean sacrificeRequired,
                                IItemStack output, IIngredient sacrifice, IIngredient[] offerings, boolean nbtSensitive,
                                String[] additionalTypes) {
        ACIIntegrationBridge.infusionRitual("addRitual",
                new Class<?>[]{String.class, int.class, int.class, float.class, boolean.class, STACK, INGREDIENT, INGREDIENTS, boolean.class, String[].class},
                name, bookType, dimension, energy, sacrificeRequired, ACIIntegrationBridge.item(output),
                ACIIntegrationBridge.ingredient(sacrifice), ACIIntegrationBridge.ingredients(offerings), nbtSensitive, additionalTypes);
    }

    @ZenCodeType.Method
    public static void removeRitual(IItemStack output) {
        ACIIntegrationBridge.infusionRitual("removeRitual", new Class<?>[]{STACK}, ACIIntegrationBridge.item(output));
    }
}
