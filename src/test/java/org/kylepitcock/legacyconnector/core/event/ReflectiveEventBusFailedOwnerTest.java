package org.kylepitcock.legacyconnector.core.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.annotation.Annotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.jupiter.api.Test;

class ReflectiveEventBusFailedOwnerTest {
    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.METHOD)
    private @interface Subscribe {}

    private static final class Event {}

    private static final class Listener {
        private int calls;

        @Subscribe
        private void onEvent(Event event) {
            calls++;
        }
    }

    @Test
    void failedOwnerIsRemovedWithoutAffectingOtherListeners() {
        Object failedOwner = new Object();
        Object healthyOwner = new Object();
        Object[] activeOwner = {null};
        var adapter = new ReflectiveEventBus.Adapter() {
            @Override
            public Class<? extends Annotation> subscribeAnnotation() {
                return Subscribe.class;
            }

            @Override
            public Class<?> eventBaseClass() {
                return Event.class;
            }

            @Override
            public int priority(Annotation subscribe) {
                return 0;
            }

            @Override
            public boolean receiveCanceled(Annotation subscribe) {
                return true;
            }

            @Override
            public boolean isCanceled(Object event) {
                return false;
            }

            @Override
            public Object currentOwnerToken() {
                return activeOwner[0];
            }
        };
        var bus = new ReflectiveEventBus("test-failed-owner", adapter);
        Listener failedListener = new Listener();
        Listener healthyListener = new Listener();

        activeOwner[0] = failedOwner;
        bus.register(failedListener);
        activeOwner[0] = healthyOwner;
        bus.register(healthyListener);

        bus.post(new Event());
        assertEquals(1, failedListener.calls);
        assertEquals(1, healthyListener.calls);

        ReflectiveEventBus.unregisterOwnerToken(failedOwner);
        bus.post(new Event());

        assertEquals(1, failedListener.calls);
        assertEquals(2, healthyListener.calls);
        assertTrue(bus.hasListeners(Event.class));
        assertEquals(1, bus.listenersFor(Event.class).size());
    }
}
