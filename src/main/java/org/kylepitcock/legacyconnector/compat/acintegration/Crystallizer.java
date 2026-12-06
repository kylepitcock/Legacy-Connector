package org.kylepitcock.legacyconnector.compat.acintegration;

import com.blamejared.crafttweaker.api.annotation.ZenRegister;
import com.blamejared.crafttweaker.api.item.IItemStack;
import org.openzen.zencode.java.ZenCodeType;

@ZenRegister(modDeps = "acintegration")
@ZenCodeType.Name("mods.abyssalcraft.Crystallizer")
public final class Crystallizer {
    private static final Class<?> STACK = ACIIntegrationBridge.legacyItemStackType();
    private Crystallizer() {}

    @ZenCodeType.Method
    public static void addCrystallization(IItemStack input, IItemStack first, IItemStack second, float chance) {
        ACIIntegrationBridge.crystallizer("addCrystallization", new Class<?>[]{STACK, STACK, STACK, float.class},
                ACIIntegrationBridge.item(input), ACIIntegrationBridge.item(first), ACIIntegrationBridge.item(second), chance);
    }

    @ZenCodeType.Method
    public static void addSingleCrystallization(IItemStack input, IItemStack output, float chance) {
        ACIIntegrationBridge.crystallizer("addSingleCrystallization", new Class<?>[]{STACK, STACK, float.class},
                ACIIntegrationBridge.item(input), ACIIntegrationBridge.item(output), chance);
    }

    @ZenCodeType.Method
    public static void removeCrystallizationInput(IItemStack input) {
        ACIIntegrationBridge.crystallizer("removeCrystallizationInput", new Class<?>[]{STACK}, ACIIntegrationBridge.item(input));
    }

    @ZenCodeType.Method
    public static void removeCrystallizationOutput(IItemStack output) {
        ACIIntegrationBridge.crystallizer("removeCrystallizationOutput", new Class<?>[]{STACK}, ACIIntegrationBridge.item(output));
    }
}
