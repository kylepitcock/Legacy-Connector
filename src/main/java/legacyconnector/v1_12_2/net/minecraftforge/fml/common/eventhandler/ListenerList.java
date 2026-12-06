package legacyconnector.v1_12_2.net.minecraftforge.fml.common.eventhandler;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/** Per-event access to the same subscriptions and dispatch order used by EventBus.post. */
public class ListenerList {
    private static final MethodHandle INVOKE;
    static {
        try {
            INVOKE = MethodHandles.lookup().findVirtual(IEventListener.class, "invoke", MethodType.methodType(void.class, Event.class));
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private final Class<? extends Event> eventType;

    public ListenerList() {
        this(Event.class);
    }

    public ListenerList(ListenerList parent) {
        this(parent == null ? Event.class : parent.eventType);
    }

    ListenerList(Class<? extends Event> eventType) {
        this.eventType = eventType;
    }

    public void register(int id, EventPriority priority, IEventListener listener) {
        var bus = EventBus.mcc$byId(id);
        if (bus != null) bus.delegate.registerDirect(listener, eventType, 4 - priority.ordinal(), INVOKE.bindTo(listener));
    }

    public IEventListener[] getListeners(int id) {
        var bus = EventBus.mcc$byId(id);
        if (bus == null) return new IEventListener[0];
        return bus.delegate.listenersFor(eventType).stream()
                .map(view -> view.owner() instanceof IEventListener listener ? listener : (IEventListener) view.invoker()::accept)
                .toArray(IEventListener[]::new);
    }

    public void unregister(int id, IEventListener listener) {
        var bus = EventBus.mcc$byId(id);
        if (bus != null) bus.delegate.unregisterDirect(listener, eventType);
    }

    public static void unregisterAll(int id, IEventListener listener) {
        var bus = EventBus.mcc$byId(id);
        if (bus != null) bus.unregister(listener);
    }

    public void unregisterAll(int id) {
        var bus = EventBus.mcc$byId(id);
        if (bus != null) bus.delegate.clear(eventType);
    }

    public static void clearBusID(int id) {
        EventBus bus = EventBus.mcc$byId(id);
        if (bus != null) bus.mcc$clear();
    }
}
