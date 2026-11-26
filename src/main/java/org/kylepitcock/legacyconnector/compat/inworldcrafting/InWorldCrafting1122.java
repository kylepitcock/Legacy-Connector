package org.kylepitcock.legacyconnector.compat.inworldcrafting;

import com.blamejared.crafttweaker.api.annotation.ZenRegister;
import com.blamejared.crafttweaker.api.fluid.IFluidStack;
import com.blamejared.crafttweaker.api.ingredient.IIngredient;
import com.blamejared.crafttweaker.api.ingredient.IIngredientWithAmount;
import com.blamejared.crafttweaker.api.item.IItemStack;
import java.lang.reflect.Array;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_12_2.crafttweaker.api.item.IngredientStack;
import legacyconnector.v1_12_2.crafttweaker.api.liquid.ILiquidDefinition;
import legacyconnector.v1_12_2.crafttweaker.api.liquid.ILiquidStack;
import legacyconnector.v1_12_2.crafttweaker.api.minecraft.CraftTweakerMC;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.FluidBridge1122;
import net.minecraft.world.level.material.Fluid;
import org.openzen.zencode.java.ZenCodeType;

/** CraftTweaker 21 names that forward the pack's InWorldCrafting calls to its original 1.12 actions. */
public final class InWorldCrafting1122 {
    private static final String LEGACY_PREFIX = "legacyconnector_relocated.sbs_1_12_2.";
    private static final String CT_ITEM_STACK = "legacyconnector.v1_12_2.crafttweaker.api.item.IItemStack";
    private static final String CT_INGREDIENT = "legacyconnector.v1_12_2.crafttweaker.api.item.IIngredient";
    private static final String CT_LIQUID_STACK = "legacyconnector.v1_12_2.crafttweaker.api.liquid.ILiquidStack";

    private InWorldCrafting1122() {}

    @ZenRegister
    @ZenCodeType.Name("mods.inworldcrafting.FluidToItem")
    public static final class FluidToItem {
        private FluidToItem() {}

        @ZenCodeType.Method
        public static void transform(IItemStack output, IFluidStack fluid, IIngredient[] inputs) {
            transform(output, fluid, inputs, false);
        }

        @ZenCodeType.Method
        public static void transform(IItemStack output, IFluidStack fluid, IIngredientWithAmount[] inputs) {
            transform(output, fluid, inputs, false);
        }

        @ZenCodeType.Method
        public static void transform(IItemStack output, IFluidStack fluid, IIngredient[] inputs, boolean consume) {
            invoke("xt9.inworldcrafting.common.crafttweaker.FluidToItem", "transform",
                    new Class<?>[]{legacyClass(CT_ITEM_STACK), legacyClass(CT_LIQUID_STACK), arrayClass(CT_INGREDIENT), boolean.class},
                    new Object[]{legacyStack(output), legacyLiquid(fluid), legacyIngredients(inputs), consume});
        }

        @ZenCodeType.Method
        public static void transform(IItemStack output, IFluidStack fluid, IIngredientWithAmount[] inputs, boolean consume) {
            invoke("xt9.inworldcrafting.common.crafttweaker.FluidToItem", "transform",
                    new Class<?>[]{legacyClass(CT_ITEM_STACK), legacyClass(CT_LIQUID_STACK), arrayClass(CT_INGREDIENT), boolean.class},
                    new Object[]{legacyStack(output), legacyLiquid(fluid), legacyIngredients(inputs), consume});
        }
    }

    @ZenRegister
    @ZenCodeType.Name("mods.inworldcrafting.ExplosionCrafting")
    public static final class ExplosionCrafting {
        private ExplosionCrafting() {}

        @ZenCodeType.Method
        public static void explodeItemRecipe(IItemStack output, IIngredient input) {
            explodeItemRecipe(output, input, 100);
        }

        @ZenCodeType.Method
        public static void explodeItemRecipe(IItemStack output, IIngredient input, int surviveChance) {
            invoke("xt9.inworldcrafting.common.crafttweaker.ExplosionCrafting", "explodeItemRecipe",
                    new Class<?>[]{legacyClass(CT_ITEM_STACK), legacyClass(CT_INGREDIENT), int.class},
                    new Object[]{legacyStack(output), legacyIngredient(input), surviveChance});
        }

        @ZenCodeType.Method
        public static void explodeBlockRecipe(IItemStack output, IItemStack input) {
            explodeBlockRecipe(output, input, 100);
        }

        @ZenCodeType.Method
        public static void explodeBlockRecipe(IItemStack output, IItemStack input, int itemSpawnChance) {
            invoke("xt9.inworldcrafting.common.crafttweaker.ExplosionCrafting", "explodeBlockRecipe",
                    new Class<?>[]{legacyClass(CT_ITEM_STACK), legacyClass(CT_ITEM_STACK), int.class},
                    new Object[]{legacyStack(output), legacyStack(input), itemSpawnChance});
        }
    }

    static Object legacyStack(IItemStack stack) {
        return CraftTweakerMC.fromModern(stack == null ? null : stack.getInternal());
    }

    static Object legacyLiquid(IFluidStack stack) {
        if (stack == null || stack.isEmpty()) throw new IllegalArgumentException("InWorldCrafting needs a nonempty fluid");
        Fluid fluid = stack.getFluid();
        var legacy = FluidBridge1122.fromModern(new net.neoforged.neoforge.fluids.FluidStack(fluid, (int) Math.max(1L, stack.getAmount())));
        if (legacy == null || legacy.getFluid() == null) throw new IllegalArgumentException("Could not map InWorldCrafting fluid " + stack.getRegistryName());
        String name = legacy.getFluid().getName();
        ILiquidDefinition definition = () -> name;
        return (ILiquidStack) () -> definition;
    }

    static Object[] legacyIngredients(Object[] ingredients) {
        if (ingredients == null) return new Object[0];
        Class<?> component = legacyClass(CT_INGREDIENT);
        Object result = Array.newInstance(component, ingredients.length);
        for (int i = 0; i < ingredients.length; i++) {
            Object input = ingredients[i];
            Object converted;
            if (input instanceof IIngredientWithAmount withAmount) converted = legacyIngredient(withAmount);
            else if (input instanceof IIngredient ingredient) converted = legacyIngredient(ingredient);
            else throw new IllegalArgumentException("Unsupported InWorldCrafting ingredient value: " + input);
            Array.set(result, i, converted);
        }
        return (Object[]) result;
    }

    static Object legacyIngredient(IIngredient ingredient) {
        if (ingredient == null) throw new IllegalArgumentException("InWorldCrafting ingredient must not be null");
        if (ingredient instanceof IIngredientWithAmount withAmount) return legacyIngredient(withAmount);
        return legacyItemIngredient(ingredient);
    }

    static Object legacyIngredient(IIngredientWithAmount ingredient) {
        if (ingredient == null) throw new IllegalArgumentException("InWorldCrafting ingredient must not be null");
        return new IngredientStack(legacyItemIngredient(ingredient.ingredient()), ingredient.amount());
    }

    private static legacyconnector.v1_12_2.crafttweaker.api.item.IIngredient legacyItemIngredient(IIngredient ingredient) {
        List<legacyconnector.v1_12_2.crafttweaker.api.item.IItemStack> stacks = new ArrayList<>();
        for (IItemStack stack : ingredient.getItems()) {
            var converted = CraftTweakerMC.fromModern(stack.getInternal());
            if (converted != null) stacks.add(converted);
        }
        return new LegacyIngredient(ingredient, stacks);
    }

    private record LegacyIngredient(IIngredient source,
                                    List<legacyconnector.v1_12_2.crafttweaker.api.item.IItemStack> stacks)
            implements legacyconnector.v1_12_2.crafttweaker.api.item.IIngredient {
        @Override public Object getInternal() { return source; }
        @Override public int getAmount() { return 1; }
        @Override public legacyconnector.v1_12_2.crafttweaker.api.item.IIngredient amount(int amount) {
            return new IngredientStack(this, amount);
        }
        @Override public List<legacyconnector.v1_12_2.crafttweaker.api.item.IItemStack> getItems() { return stacks; }
    }

    private static Class<?> arrayClass(String name) {
        return Array.newInstance(legacyClass(name), 0).getClass();
    }

    private static Class<?> legacyClass(String name) {
        try {
            return Class.forName(name, false, Thread.currentThread().getContextClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("CraftTweaker 4 API type is unavailable: " + name, e);
        }
    }

    static void invoke(String legacyClass, String method, Class<?>[] parameterTypes, Object[] args) {
        try {
            Class<?> owner = Class.forName(LEGACY_PREFIX + legacyClass, true, Thread.currentThread().getContextClassLoader());
            Method target = owner.getMethod(method, parameterTypes);
            target.invoke(null, args);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException runtime) throw runtime;
            if (cause instanceof Error error) throw error;
            throw new IllegalStateException("Original InWorldCrafting action " + method + " failed", cause);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not invoke original InWorldCrafting action " + method, e);
        }
    }
}
