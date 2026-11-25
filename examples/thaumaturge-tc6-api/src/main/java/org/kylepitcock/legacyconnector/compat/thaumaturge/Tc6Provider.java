package org.kylepitcock.legacyconnector.compat.thaumaturge;

import net.neoforged.fml.common.Mod;
import thaumcraft.api.ThaumcraftApi;

@Mod("thaumcraft")
public final class Tc6Provider {
    public Tc6Provider() {
        ThaumcraftApi.internalMethods = new NativeMethods();
    }
}
