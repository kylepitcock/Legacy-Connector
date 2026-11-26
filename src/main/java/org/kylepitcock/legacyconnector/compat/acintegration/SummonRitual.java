package org.kylepitcock.legacyconnector.compat.acintegration;

import com.blamejared.crafttweaker.api.annotation.ZenRegister;
import com.blamejared.crafttweaker.api.ingredient.IIngredient;
import org.openzen.zencode.java.ZenCodeType;

@ZenRegister(modDeps = "acintegration")
@ZenCodeType.Name("mods.abyssalcraft.SummonRitual")
public final class SummonRitual {
    private static final Class<?> INGREDIENTS = ACIIntegrationBridge.legacyIngredientArrayType();
    private SummonRitual() {}

    @ZenCodeType.Method
    public static void addRitual(String name, int bookType, int dimension, float energy, boolean sacrificeRequired,
                                String entityId, IIngredient[] offerings, boolean nbtSensitive) {
        ACIIntegrationBridge.summonRitual("addRitual",
                new Class<?>[]{String.class, int.class, int.class, float.class, boolean.class, String.class, INGREDIENTS, boolean.class},
                name, bookType, dimension, energy, sacrificeRequired, entityId,
                ACIIntegrationBridge.ingredients(offerings), nbtSensitive);
    }

    @ZenCodeType.Method
    public static void removeRitual(String entityId) {
        ACIIntegrationBridge.summonRitual("removeRitual", new Class<?>[]{String.class}, entityId);
    }
}
