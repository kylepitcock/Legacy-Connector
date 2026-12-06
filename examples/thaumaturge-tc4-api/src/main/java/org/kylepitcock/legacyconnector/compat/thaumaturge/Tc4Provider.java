package org.kylepitcock.legacyconnector.compat.thaumaturge;

import net.neoforged.fml.common.Mod;
import org.kylepitcock.legacyconnector.core.LegacyConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import thaumcraft.api.ThaumcraftApi;
import thaumcraft.api.internal.DummyInternalMethodHandler;

/**
 * Backs the Thaumcraft 4 API that 1.7.10 addons call with the native Thaumaturge. It only installs itself when the API has no real
 * implementation (the dummy handler of the API jar), so a real Thaumcraft 4 in the pack is left alone; switch it off with
 * {@code bridges.thaumcraft1710.enabled=false}.
 */
@Mod("thaumcraft")
public final class Tc4Provider {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Thaumcraft4");

    public Tc4Provider() {
        if (!LegacyConfig.bridgeEnabled("thaumcraft1710")) return;
        var current = ThaumcraftApi.internalMethods;
        if (current != null && !(current instanceof DummyInternalMethodHandler)) {
            LOG.info("Thaumcraft 4 already provides its API ({}); the Thaumaturge provider stays out", current.getClass().getName());
            return;
        }
        ThaumcraftApi.internalMethods = new NativeMethods1710();
    }
}
