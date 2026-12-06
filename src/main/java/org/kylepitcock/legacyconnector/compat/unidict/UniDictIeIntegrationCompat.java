package org.kylepitcock.legacyconnector.compat.unidict;

import java.lang.reflect.InvocationTargetException;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Keeps UniDict's 1.12 recipe-list integration away from native, data-driven Immersive Engineering recipes. */
public final class UniDictIeIntegrationCompat {
    private static final String IE_INTEGRATION = "wanion.unidict.integration.IEIntegration";
    private static final Logger LOGGER = LoggerFactory.getLogger("Legacy Connector");
    private static final AtomicBoolean REPORTED = new AtomicBoolean();

    private UniDictIeIntegrationCompat() {}

    public static boolean shouldSkip(String integrationClassName, boolean nativeIeWithoutLegacyApi) {
        return nativeIeWithoutLegacyApi && IE_INTEGRATION.equals(integrationClassName);
    }

    /** The legacy IE villager-trade reflection is optional; don't suppress the rest of UniDict's villager handling. */
    public static boolean shouldTreatLegacyIeAsUnavailable(String modId, boolean nativeIeWithoutLegacyApi) {
        return nativeIeWithoutLegacyApi && "immersiveengineering".equals(modId);
    }

    /** Replaces UniDict's Manager.add call, retaining every integration except the unsupported legacy IE recipe-list adapter. */
    public static boolean addIntegration(Object manager, Class<?> integrationClass, boolean nativeIeWithoutLegacyApi) {
        if (shouldSkip(integrationClass.getName(), nativeIeWithoutLegacyApi)) {
            if (REPORTED.compareAndSet(false, true)) {
                LOGGER.warn("Skipping UniDict's legacy Immersive Engineering recipe-list integration and legacy IE villager-trade reflection: "
                        + "native IE uses data-pack recipes and does not expose the 1.12 trade classes; other UniDict integrations remain enabled, "
                        + "and native IE recipes/trades are not unified by UniDict");
            }
            return false;
        }
        try {
            return (boolean) manager.getClass().getMethod("add", Class.class).invoke(manager, integrationClass);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException runtime) throw runtime;
            if (cause instanceof Error error) throw error;
            throw new IllegalStateException("UniDict integration registration failed", cause);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not forward UniDict integration registration", e);
        }
    }
}
