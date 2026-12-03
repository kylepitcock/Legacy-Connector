package legacyconnector.v1_12_2.net.minecraft.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ContainerCallbacksTest {
    @Test
    void failedListenerDoesNotStopHealthyListenersAndIsRetried() {
        Object failingListener = new Object();
        Object healthyListener = new Object();
        AtomicInteger failedCalls = new AtomicInteger();
        AtomicInteger healthyCalls = new AtomicInteger();
        for (int i = 0; i < 2; i++) {
            ContainerCallbacks.run(failingListener, "slot", () -> {
                failedCalls.incrementAndGet();
                throw new IllegalStateException("test listener");
            });
            ContainerCallbacks.run(healthyListener, "slot", healthyCalls::incrementAndGet);
        }
        assertEquals(2, failedCalls.get());
        assertEquals(2, healthyCalls.get());
    }
    @Test
    void fatalVmErrorsAreNotSwallowed() {
        assertThrows(OutOfMemoryError.class, () -> ContainerCallbacks.run(this, "slot", () -> {
            throw new OutOfMemoryError("test");
        }));
        assertThrows(ThreadDeath.class, () -> ContainerCallbacks.run(this, "slot", () -> {
            throw new ThreadDeath();
        }));
    }
}
