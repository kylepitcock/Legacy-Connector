package legacyconnector.v1_12_2.net.minecraft.client.shader;

import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Deduplicates requests per target and ignores a request after its framebuffer was replaced. */
final class DeferredStencilRequest {
    private final AtomicReference<Object> pending = new AtomicReference<>();

    void submit(Object target, Supplier<Object> current, Consumer<Runnable> enqueue,
                Runnable enable, Consumer<Throwable> failed) {
        Object previous;
        do {
            previous = pending.get();
            if (previous == target) return;
        } while (!pending.compareAndSet(previous, target));

        try {
            enqueue.accept(() -> {
                try {
                    if (current.get() == target) enable.run();
                } catch (ThreadDeath | VirtualMachineError fatal) {
                    throw fatal;
                } catch (Throwable t) {
                    failed.accept(t);
                } finally {
                    pending.compareAndSet(target, null);
                }
            });
        } catch (RuntimeException | Error t) {
            pending.compareAndSet(target, null);
            throw t;
        }
    }
}
