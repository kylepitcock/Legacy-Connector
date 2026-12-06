package org.kylepitcock.legacyconnector.compat.acintegration;

import com.blamejared.crafttweaker.api.annotation.ZenRegister;
import com.blamejared.crafttweaker.api.item.IItemStack;
import org.openzen.zencode.java.ZenCodeType;

@ZenRegister(modDeps = "acintegration")
@ZenCodeType.Name("mods.abyssalcraft.CreationRitual")
public final class CreationRitual {
    private static final Class<?> STACK = ACIIntegrationBridge.legacyItemStackType();
    private CreationRitual() {}

    @ZenCodeType.Method
    public static void removeRitual(IItemStack output) {
        ACIIntegrationBridge.creationRitual("removeRitual", new Class<?>[]{STACK}, ACIIntegrationBridge.item(output));
    }
}
