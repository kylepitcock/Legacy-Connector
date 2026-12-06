package legacyconnector.v1_12_2.net.minecraft.inventory;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Keeps a broken legacy container callback from taking down the hosting server. */
public final class ContainerCallbacks {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Container1122");
    private static final Set<String> REPORTED = ConcurrentHashMap.newKeySet();

    private ContainerCallbacks() {}

    /** Each callback is attempted on every notification; failures are reported once per class and operation. */
    public static boolean run(Object owner, String operation, Runnable callback) {
        try {
            callback.run();
            return true;
        } catch (RuntimeException | LinkageError failure) {
            String key = owner.getClass().getName() + "#" + operation;
            if (REPORTED.add(key)) {
                LOG.error("Legacy container callback {} failed; further failures for this callback are not logged", key, failure);
            }
            return false;
        }
    }
}
