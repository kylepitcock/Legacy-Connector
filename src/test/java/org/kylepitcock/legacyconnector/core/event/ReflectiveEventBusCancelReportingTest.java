package org.kylepitcock.legacyconnector.core.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.annotation.Annotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Field;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ReflectiveEventBusCancelReportingTest {
    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.METHOD)
    private @interface Subscribe {}

    private static class BaseEvent {
        boolean canceled;
    }

    private static final class SubEventA extends BaseEvent {}

    private static final class SubEventB extends BaseEvent {}

    private static final class CancellingListener {
        private int calls;

        @Subscribe
        private void onEvent(BaseEvent event) {
            calls++;
            event.canceled = true;
        }
    }

    @SuppressWarnings("unchecked")
    private static Set<String> cancellersSet() throws Exception {
        Field field = ReflectiveEventBus.class.getDeclaredField("CANCELLERS");
        field.setAccessible(true);
        return (Set<String>) field.get(null);
    }

    @Test
    void repeatedCancellationsUsePerListenerFastPathAndFallbackForSubclasses() throws Exception {
        var adapter = new ReflectiveEventBus.Adapter() {
            @Override
            public Class<? extends Annotation> subscribeAnnotation() {
                return Subscribe.class;
            }

            @Override
            public Class<?> eventBaseClass() {
                return BaseEvent.class;
            }

            @Override
            public int priority(Annotation subscribe) {
                return 0;
            }

            @Override
            public boolean receiveCanceled(Annotation subscribe) {
                return false;
            }

            @Override
            public boolean isCanceled(Object event) {
                return ((BaseEvent) event).canceled;
            }
        };
        var bus = new ReflectiveEventBus("test-cancel-reporting", adapter);
        var listener = new CancellingListener();
        bus.register(listener);

        String handlerName = CancellingListener.class.getName() + ".onEvent";
        String keyA = handlerName + " " + SubEventA.class.getName();
        String keyB = handlerName + " " + SubEventB.class.getName();
        Set<String> cancellers = cancellersSet();
        cancellers.remove(keyA);
        cancellers.remove(keyB);

        try {
            assertTrue(bus.post(new SubEventA()));
            assertEquals(1, listener.calls);
            assertTrue(cancellers.contains(keyA));

            // Removing from CANCELLERS proves the repeated cancel hits the per-listener fast path without touching CANCELLERS.
            cancellers.remove(keyA);
            assertTrue(bus.post(new SubEventA()));
            assertEquals(2, listener.calls);
            assertFalse(cancellers.contains(keyA));

            // A different event subclass misses the single-entry cache and falls back to CANCELLERS.
            assertTrue(bus.post(new SubEventB()));
            assertEquals(3, listener.calls);
            assertTrue(cancellers.contains(keyB));
        } finally {
            cancellers.remove(keyA);
            cancellers.remove(keyB);
        }
    }
}
