package org.kylepitcock.legacyconnector.compat.acintegration;

import com.blamejared.crafttweaker.api.annotation.ZenRegister;
import org.openzen.zencode.java.ZenCodeType;

@ZenRegister(modDeps = "acintegration")
@ZenCodeType.Name("mods.abyssalcraft.Rituals")
public final class Rituals {
    private Rituals() {}

    @ZenCodeType.Method
    public static void removeRitual(String ritualId) {
        ACIIntegrationBridge.rituals("removeRitual", new Class<?>[]{String.class}, ritualId);
    }
}
