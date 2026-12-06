package org.kylepitcock.legacyconnector.v1_12_2;

import static org.junit.jupiter.api.Assertions.assertEquals;
import java.lang.annotation.Annotation;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.Mod;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.eventhandler.Event;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.junit.jupiter.api.Test;
import org.kylepitcock.legacyconnector.core.event.ReflectiveEventBus;

class SubscriberOwnership1122Test {
    private static String observedOwner;

    @Mod.EventBusSubscriber(modid = "parent")
    static class SharedJarSubscriber {
        @SubscribeEvent public static void onEvent(Event event) { observedOwner = activeOwner; }
    }

    private static String activeOwner;

    @Test
    void explicitSubscriberRetainsDeclaredOwnerWhenAddonIsScannedFirst() {
        observedOwner = null;
        var adapter = new ReflectiveEventBus.Adapter() {
            public Class<? extends Annotation> subscribeAnnotation() { return SubscribeEvent.class; }
            public Class<?> eventBaseClass() { return Event.class; }
            public int priority(Annotation sub) { return 0; }
            public boolean receiveCanceled(Annotation sub) { return false; }
            public boolean isCanceled(Object event) { return false; }
            public Object currentOwnerToken() { return activeOwner; }
            public Object enter(Object owner) { String previous = activeOwner; activeOwner = (String) owner; return previous; }
            public void exit(Object previous) { activeOwner = (String) previous; }
        };
        var bus = new ReflectiveEventBus("shared-jar", adapter);
        var declared = SharedJarSubscriber.class.getAnnotation(Mod.EventBusSubscriber.class).modid();
        for (String mod : new String[] {"addon", "parent"}) {
            activeOwner = mod;
            if (SubscriberOwnership1122.belongsToMod(declared, mod)) bus.register(SharedJarSubscriber.class);
        }
        activeOwner = null;
        bus.post(new Event());
        assertEquals("parent", observedOwner);
    }
}
