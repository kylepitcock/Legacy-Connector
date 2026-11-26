package org.kylepitcock.legacyconnector.compat.inworldcrafting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import com.blamejared.crafttweaker.api.ingredient.IIngredient;
import com.blamejared.crafttweaker.api.ingredient.IIngredientWithAmount;
import java.lang.reflect.Proxy;
import java.util.List;
import legacyconnector.v1_12_2.crafttweaker.api.item.IngredientStack;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class InWorldCrafting1122Test {
    @BeforeAll
    static void bootstrapMinecraftRegistries() throws Exception {
        var dist = net.neoforged.fml.loading.FMLLoader.class.getDeclaredField("dist");
        dist.setAccessible(true);
        dist.set(null, net.neoforged.api.distmarker.Dist.CLIENT);
        net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), java.util.Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    @Test
    void amountIngredientsKeepTheirQuantityWhenAdaptedToTheOriginalAction() {
        IIngredient ingredient = (IIngredient) Proxy.newProxyInstance(
                IIngredient.class.getClassLoader(), new Class<?>[]{IIngredient.class},
                (proxy, method, args) -> method.getName().equals("getItems")
                        ? new com.blamejared.crafttweaker.api.item.IItemStack[0] : null);
        IIngredientWithAmount counted = (IIngredientWithAmount) Proxy.newProxyInstance(
                IIngredientWithAmount.class.getClassLoader(), new Class<?>[]{IIngredientWithAmount.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "ingredient" -> ingredient;
                    case "amount" -> 64;
                    default -> null;
                });

        var convertedInputs = InWorldCrafting1122.legacyIngredients(new Object[]{counted});
        var converted = assertInstanceOf(IngredientStack.class, convertedInputs[0]);
        assertEquals(64, converted.getAmount());
        assertEquals(List.of(), converted.getItems());
    }
}
