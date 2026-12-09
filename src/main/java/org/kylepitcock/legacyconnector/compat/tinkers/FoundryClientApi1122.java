package org.kylepitcock.legacyconnector.compat.tinkers;

import net.neoforged.fml.loading.FMLEnvironment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Initializes the original client-only TConstruct render API when Modern Foundry replaces its mod entrypoint. */
public final class FoundryClientApi1122 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/FoundryClientApi");
    private static final String CLIENT_PROXY = "legacyconnector_relocated.sbs_1_12_2.slimeknights.tconstruct.common.ClientProxy";

    private FoundryClientApi1122() {}

    public static void initialize() {
        if (!FMLEnvironment.dist.isClient()) return;
        String nativeId = NativeTinkers.id();
        if (nativeId == null) return;
        initialize(nativeId, true, Thread.currentThread().getContextClassLoader(), CLIENT_PROXY);
    }

    static boolean initialize(String nativeId, boolean client, ClassLoader loader, String proxyName) {
        if (!client || !"modernfoundry".equals(nativeId) && !"tconstruct".equals(nativeId)) return false;
        try {
            Class<?> proxy = Class.forName(proxyName, true, loader);
            // The upstream preInit path calls initClient first, but that also registers legacy model loaders.
            // Tinkers' Aether needs only the static render materials; initialize that API without registering
            // legacy content or client hooks owned by the replaced mod.
            Object materials = proxy.getField("RenderMaterials").get(null);
            if (materials != null) return false;
            proxy.getMethod("initRenderMaterials").invoke(null);
            LOG.info("Initialized original TConstruct client API for Modern Foundry addons");
            return true;
        } catch (ClassNotFoundException absent) {
            // no 1.12.2 Tinkers' Construct in the mod set (a 1.7.10 pack with Modern Foundry): nothing to initialize
            LOG.debug("No original 1.12.2 TConstruct client API present: {}", proxyName);
            return false;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            LOG.warn("Could not initialize original TConstruct client API for Modern Foundry addons", ex);
            return false;
        }
    }
}
