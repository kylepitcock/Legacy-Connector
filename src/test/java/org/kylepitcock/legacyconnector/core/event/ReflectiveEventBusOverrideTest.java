package org.kylepitcock.legacyconnector.core.event;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.annotation.Annotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.jupiter.api.Test;

class ReflectiveEventBusOverrideTest {
    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.METHOD)
    public @interface Subscribe {}

    public static final class Event {}

    public static class Base {
        int base;
        int own;

        @Subscribe
        public void onEvent(Event event) {
            base++;
        }

        @Subscribe
        private void hidden(Event event) {
            own++;
        }
    }

    public static final class Child extends Base {
        int child;
        int childOwn;

        @Subscribe
        @Override
        public void onEvent(Event event) {
            child++;
            super.onEvent(event);
        }

        @Subscribe
        private void hidden(Event event) {
            childOwn++;
        }
    }

    @Test
    void anAnnotatedOverrideRunsOnceAndPrivateNamesakesBothRun() {
        var bus = new ReflectiveEventBus("test-override", new ReflectiveEventBus.Adapter() {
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
                return null;
            }
        });
        var listener = new Child();
        bus.register(listener);
        bus.post(new Event());

        assertEquals(1, listener.child);
        assertEquals(1, listener.base);
        assertEquals(1, listener.own);
        assertEquals(1, listener.childOwn);
    }
}
