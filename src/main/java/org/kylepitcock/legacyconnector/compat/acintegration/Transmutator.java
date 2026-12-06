package org.kylepitcock.legacyconnector.compat.acintegration;

import com.blamejared.crafttweaker.api.annotation.ZenRegister;
import com.blamejared.crafttweaker.api.item.IItemStack;
import org.openzen.zencode.java.ZenCodeType;

@ZenRegister(modDeps = "acintegration")
@ZenCodeType.Name("mods.abyssalcraft.Transmutator")
public final class Transmutator {
    private static final Class<?> STACK = ACIIntegrationBridge.legacyItemStackType();
    private Transmutator() {}

    @ZenCodeType.Method
    public static void addTransmutation(IItemStack input, IItemStack output, float chance) {
        ACIIntegrationBridge.transmutator("addTransmutation", new Class<?>[]{STACK, STACK, float.class},
                ACIIntegrationBridge.item(input), ACIIntegrationBridge.item(output), chance);
    }

    @ZenCodeType.Method
    public static void removeTransmutationInput(IItemStack input) {
        ACIIntegrationBridge.transmutator("removeTransmutationInput", new Class<?>[]{STACK}, ACIIntegrationBridge.item(input));
    }

    @ZenCodeType.Method
    public static void removeTransmutationOutput(IItemStack output) {
        ACIIntegrationBridge.transmutator("removeTransmutationOutput", new Class<?>[]{STACK}, ACIIntegrationBridge.item(output));
    }
}
