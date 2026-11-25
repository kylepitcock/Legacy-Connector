package legacyconnector.v1_12_2.net.minecraftforge.fml.common.eventhandler;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ListenerList1122Test {
    static class Base extends Event {}
    static class Child extends Base {}

    @Test
    void directAndAnnotatedCallbacksShareOrderingInterestAndUnregistration() throws Exception {
        var bus = new EventBus();
        var other = new EventBus();
        var id = EventBus.class.getDeclaredField("busID");
        id.setAccessible(true);
        int busId = id.getInt(bus);
        var calls = new ArrayList<String>();
        var child = new Child();
        IEventListener before = event -> calls.add("direct");
        bus.mcc$whenListened(Child.class, () -> calls.add("interest"));
        new Base().getListenerList().register(busId, EventPriority.HIGH, before);
        assertTrue(bus.mcc$hasListeners(Child.class));
        assertFalse(other.mcc$hasListeners(Child.class));
        Object receiver = new Object() {
            @SubscribeEvent public void receive(Child event) { calls.add("annotation"); }
        };
        bus.register(receiver);
        bus.post(child);
        assertEquals(List.of("interest", "direct", "annotation"), calls);
        bus.unregister(before);
        calls.clear();
        bus.post(child);
        assertEquals(List.of("annotation"), calls);
        ListenerList.clearBusID(busId);
        assertFalse(bus.mcc$hasListeners(Child.class));
    }
}
