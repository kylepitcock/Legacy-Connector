package legacyconnector.v1_12_2.net.minecraft.client.shader;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class DeferredStencilRequestTest {
    @Test
    void replacementSkipsStaleRequestAndStillRunsNewRequest() {
        var requests = new DeferredStencilRequest();
        var calls = new ArrayList<Runnable>();
        var oldTarget = new Object();
        var newTarget = new Object();
        var current = new AtomicReference<>(oldTarget);
        var enabled = new ArrayList<Object>();

        requests.submit(oldTarget, current::get, calls::add, () -> enabled.add(oldTarget), t -> fail(t));
        requests.submit(oldTarget, current::get, calls::add, () -> enabled.add(oldTarget), t -> fail(t));
        current.set(newTarget);
        requests.submit(newTarget, current::get, calls::add, () -> enabled.add(newTarget), t -> fail(t));
        assertEquals(2, calls.size());
        calls.forEach(Runnable::run);
        assertEquals(List.of(newTarget), enabled);
    }

    @Test
    void failuresAreReportedAndFatalErrorsPropagate() {
        var requests = new DeferredStencilRequest();
        var calls = new ArrayList<Runnable>();
        var target = new Object();
        var errors = new AtomicInteger();
        requests.submit(target, () -> target, calls::add, () -> { throw new IllegalStateException(); }, t -> errors.incrementAndGet());
        calls.remove(0).run();
        assertEquals(1, errors.get());
        requests.submit(target, () -> target, calls::add, () -> { throw new OutOfMemoryError(); }, t -> fail(t));
        assertThrows(OutOfMemoryError.class, calls.remove(0)::run);
        requests.submit(target, () -> target, calls::add, () -> { throw new ThreadDeath(); }, t -> fail(t));
        assertThrows(ThreadDeath.class, calls.remove(0)::run);
    }
}
