package org.kylepitcock.legacyconnector.compat.acintegration;

import com.blamejared.crafttweaker.api.ingredient.IIngredient;
import com.blamejared.crafttweaker.api.item.IItemStack;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import legacyconnector.v1_12_2.crafttweaker.api.minecraft.CraftTweakerMC;

/** Converts CT 21 values and invokes ACI's original CT 4 methods, preserving its deferred actions. */
final class ACIIntegrationBridge {
    private static final String ORIGINAL_PREFIX = "com.shinoow.acintegration.integrations.minetweaker.";
    private static final String SIDE_BY_SIDE_PREFIX = "legacyconnector_relocated.sbs_1_12_2." + ORIGINAL_PREFIX;
    private static final Class<?> LEGACY_ITEM_STACK = legacyconnector.v1_12_2.crafttweaker.api.item.IItemStack.class;
    private static final Class<?> LEGACY_INGREDIENT = legacyconnector.v1_12_2.crafttweaker.api.item.IIngredient.class;
    private static final Class<?> LEGACY_INGREDIENT_ARRAY = java.lang.reflect.Array.newInstance(LEGACY_INGREDIENT, 0).getClass();
    private static final Class<?> LEGACY_ITEM_STACK_ARRAY = java.lang.reflect.Array.newInstance(LEGACY_ITEM_STACK, 0).getClass();

    private ACIIntegrationBridge() {}

    static void crystallizer(String method, Class<?>[] signature, Object... args) {
        invoke("Crystallizer", method, signature, args);
    }

    static void transmutator(String method, Class<?>[] signature, Object... args) {
        invoke("Transmutator", method, signature, args);
    }

    static void creationRitual(String method, Class<?>[] signature, Object... args) {
        invoke("CreationRitual", method, signature, args);
    }

    static void infusionRitual(String method, Class<?>[] signature, Object... args) {
        invoke("InfusionRitual", method, signature, args);
    }

    static void materializer(String method, Class<?>[] signature, Object... args) {
        invoke("Materializer", method, signature, args);
    }

    static void summonRitual(String method, Class<?>[] signature, Object... args) {
        invoke("SummonRitual", method, signature, args);
    }

    static void rituals(String method, Class<?>[] signature, Object... args) {
        invoke("Rituals", method, signature, args);
    }

    static legacyconnector.v1_12_2.crafttweaker.api.item.IItemStack item(IItemStack stack) {
        return stack == null ? null : CraftTweakerMC.fromModern(stack.getInternal());
    }

    /** ACI's own conversion supports a stack (or an old IngredientStack around one), which covers DJ2's scripts. */
    static legacyconnector.v1_12_2.crafttweaker.api.item.IIngredient ingredient(IIngredient ingredient) {
        if (ingredient == null) return null;
        if (ingredient instanceof IItemStack stack) return item(stack);
        throw new IllegalArgumentException("ACI's original integration cannot represent CT 21 ingredient "
                + ingredient.getClass().getName() + " without changing its matching semantics");
    }

    static legacyconnector.v1_12_2.crafttweaker.api.item.IIngredient[] ingredients(IIngredient[] ingredients) {
        if (ingredients == null) return null;
        legacyconnector.v1_12_2.crafttweaker.api.item.IIngredient[] converted = new legacyconnector.v1_12_2.crafttweaker.api.item.IIngredient[ingredients.length];
        for (int i = 0; i < ingredients.length; i++) converted[i] = ingredient(ingredients[i]);
        return converted;
    }

    static legacyconnector.v1_12_2.crafttweaker.api.item.IItemStack[] items(IItemStack[] items) {
        if (items == null) return null;
        legacyconnector.v1_12_2.crafttweaker.api.item.IItemStack[] converted = new legacyconnector.v1_12_2.crafttweaker.api.item.IItemStack[items.length];
        for (int i = 0; i < items.length; i++) converted[i] = item(items[i]);
        return converted;
    }

    private static void invoke(String api, String methodName, Class<?>[] signature, Object... args) {
        try {
            ClassLoader loader = Thread.currentThread().getContextClassLoader();
            Class<?> type = loadApi(api, loader);
            Method method = type.getMethod(methodName, signature);
            method.invoke(null, args);
        } catch (InvocationTargetException ex) {
            Throwable cause = ex.getCause();
            if (cause instanceof RuntimeException runtime) throw runtime;
            if (cause instanceof Error error) throw error;
            throw new IllegalStateException("ACI " + api + "." + methodName + " failed", cause);
        } catch (ReflectiveOperationException | LinkageError ex) {
            throw new IllegalStateException("Could not invoke original ACI " + api + "." + methodName, ex);
        }
    }

    static Class<?> loadApi(String api, ClassLoader loader) throws ClassNotFoundException {
        try {
            // ACI itself is loaded as a legacy mod in the current pack, so its own classes keep
            // their package. Side-by-side copies use the connector's relocation prefix.
            return Class.forName(ORIGINAL_PREFIX + api, true, loader);
        } catch (ClassNotFoundException originalMissing) {
            try {
                return Class.forName(SIDE_BY_SIDE_PREFIX + api, true, loader);
            } catch (ClassNotFoundException sideBySideMissing) {
                originalMissing.addSuppressed(sideBySideMissing);
                throw originalMissing;
            }
        }
    }

    static Class<?> legacyItemStackType() { return LEGACY_ITEM_STACK; }
    static Class<?> legacyIngredientType() { return LEGACY_INGREDIENT; }
    static Class<?> legacyIngredientArrayType() { return LEGACY_INGREDIENT_ARRAY; }
    static Class<?> legacyItemStackArrayType() { return LEGACY_ITEM_STACK_ARRAY; }
}
