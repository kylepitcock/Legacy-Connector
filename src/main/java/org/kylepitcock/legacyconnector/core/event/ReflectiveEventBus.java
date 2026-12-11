package org.kylepitcock.legacyconnector.core.event;

import org.kylepitcock.legacyconnector.core.flags.Flags;
import java.lang.annotation.Annotation;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Version-neutral implementation of the legacy Forge event bus semantics: annotation-driven subscription,
 * dispatch to listeners of the event class and all its superclasses, priority ordering and cancellation.
 * Each shim's {@code EventBus} class is a thin facade over one of these.
 */
public final class ReflectiveEventBus {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/EventBus");
    private static final java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.atomic.AtomicInteger> FAILURES =
            new java.util.concurrent.ConcurrentHashMap<>();
    /** Live buses so a failed legacy mod can lose its listeners immediately across every shim bus. */
    private static final Set<ReflectiveEventBus> BUSES = Collections.newSetFromMap(new WeakHashMap<>());
    /** (handler, event class) pairs already reported as cancelling: which mod hides something is the first thing to know. */
    private static final java.util.Set<String> CANCELLERS = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Version-specific knowledge: which annotation marks handlers and how events report cancellation. */
    public interface Adapter {
        Class<? extends Annotation> subscribeAnnotation();

        Class<?> eventBaseClass();

        /** Higher runs first. */
        int priority(Annotation subscribe);

        boolean receiveCanceled(Annotation subscribe);

        boolean isCanceled(Object event);

        /** The legacy mod the code registering a listener belongs to (FML kept that mod active while it ran its handlers), or null. */
        default Object currentOwnerToken() {
            return null;
        }

        /** Makes a listener's owner the active mod while its handler runs; returns what to restore. */
        default Object enter(Object ownerToken) {
            return null;
        }

        default void exit(Object previous) {
        }
    }

    private static final class Listener {
        final Object owner;
        final Class<?> eventType;
        final int priority;
        final boolean receiveCanceled;
        final MethodHandle handle;
        final String name;
        final Class<?> generic;
        final Object ownerToken;
        /** Last event class already checked against {@link #CANCELLERS}, avoiding per-cancel String + map work on hot events. */
        volatile Class<?> lastReportedCancelClass;

        Listener(Object owner, Class<?> eventType, int priority, boolean receiveCanceled, MethodHandle handle, String name, Class<?> generic, Object ownerToken) {
            this.owner = owner;
            this.eventType = eventType;
            this.priority = priority;
            this.receiveCanceled = receiveCanceled;
            this.handle = handle;
            this.name = name;
            this.generic = generic;
            this.ownerToken = ownerToken;
        }
    }

    /** The type argument of a handler's event parameter ({@code Register<Item>} gives Item), or null for raw and wildcard parameters. */
    private static Class<?> genericOf(Method m) {
        try {
            if (m.getGenericParameterTypes()[0] instanceof java.lang.reflect.ParameterizedType p && p.getActualTypeArguments().length == 1) {
                java.lang.reflect.Type t = p.getActualTypeArguments()[0];
                if (t instanceof Class<?> c) return c;
                if (t instanceof java.lang.reflect.ParameterizedType pt && pt.getRawType() instanceof Class<?> c) return c;
            }
        } catch (TypeNotPresentException e) {
            // the type argument's class is absent (Register<PlanterRecipe> of an optional mod that is not installed): no registry of that
            // type exists, so the handler matches no generic event (it ran on every Register event and threw NoClassDefFoundError)
            return AbsentType.class;
        } catch (RuntimeException | LinkageError e) {
            // a synthesized event class has no type parameters, so its generic signature does not parse
        }
        return null;
    }

    /** Generic filter of a handler whose type argument's class is missing: equal to no event's generic type. */
    private static final class AbsentType {
        private AbsentType() {}
    }

    private final String name;
    private final Adapter adapter;
    private final List<Listener> listeners = new CopyOnWriteArrayList<>();
    private final java.util.Set<Method> staticHandlers = new java.util.HashSet<>();
    private final Map<Object, List<Listener>> byOwner = new IdentityHashMap<>();
    private final Map<Class<?>, List<Listener>> dispatchCache = new ConcurrentHashMap<>();
    /** Event classes that have at least one listener (including via superclass); lets bridges skip work. */
    private final Map<Class<?>, Boolean> interest = new ConcurrentHashMap<>();

    public ReflectiveEventBus(String name, Adapter adapter) {
        this.name = name;
        this.adapter = adapter;
        synchronized (BUSES) {
            BUSES.add(this);
        }
    }

    /** Removes all handlers attributed to {@code ownerToken} from every legacy bus. */
    public static void unregisterOwnerToken(Object ownerToken) {
        if (ownerToken == null) return;
        List<ReflectiveEventBus> buses;
        synchronized (BUSES) {
            buses = List.copyOf(BUSES);
        }
        for (ReflectiveEventBus bus : buses) bus.unregisterOwnerTokenLocal(ownerToken);
    }

    private synchronized void unregisterOwnerTokenLocal(Object ownerToken) {
        boolean changed = false;
        for (Listener listener : List.copyOf(listeners)) {
            if (listener.ownerToken != ownerToken) continue;
            listeners.remove(listener);
            List<Listener> own = byOwner.get(listener.owner);
            if (own != null) {
                own.remove(listener);
                if (own.isEmpty()) byOwner.remove(listener.owner);
            }
            changed = true;
        }
        if (changed) {
            dispatchCache.clear();
            interest.clear();
        }
    }

    /**
     * Registers instance handlers of {@code target}, or static handlers if {@code target} is a {@link Class}
     * (the 1.12 {@code @EventBusSubscriber} style).
     */
    public synchronized void register(Object target) {
        if (byOwner.containsKey(target)) return;
        boolean statics = target instanceof Class<?>;
        Class<?> type = statics ? (Class<?>) target : target.getClass();
        List<Listener> added = new ArrayList<>();
        // superclasses are walked for static subscribers too (Forge registered inherited public handlers); a handler two subscriber classes
        // share (Techguns' ClientProxy extends its CommonProxy, both @EventBusSubscriber) is kept to one run by staticHandlers below
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                Annotation sub = m.getAnnotation(adapter.subscribeAnnotation());
                if (sub == null) continue;
                if (SkippedHandlers.skip(c.getName(), m.getName())) continue;
                if (Modifier.isStatic(m.getModifiers()) != statics) continue;
                if (m.getParameterCount() != 1 || !adapter.eventBaseClass().isAssignableFrom(m.getParameterTypes()[0])) {
                    LOG.warn("[{}] Ignoring @SubscribeEvent method {} with invalid signature", name, m);
                    continue;
                }
                // an overriding method and the one it overrides, both annotated, are one handler, as in Forge: calling either runs the override
                // (Integrated Dynamics' facade item ran its ModelBakeEvent handler twice and made its model fall back to itself)
                if (!statics && !Modifier.isPrivate(m.getModifiers())
                        && added.stream().anyMatch(l -> l.name.endsWith("." + m.getName()) && l.eventType == m.getParameterTypes()[0])) continue;
                // a static handler inherited by a second subscriber class runs once (Techguns: ServerProxy extends CommonProxy, both
                // @EventBusSubscriber; its registerSounds nulls its list after the first run and threw on the second)
                if (statics && !staticHandlers.add(m)) continue;
                try {
                    m.setAccessible(true);
                    MethodHandle h = MethodHandles.lookup().unreflect(m);
                    if (!statics) h = h.bindTo(target);
                    added.add(new Listener(target, m.getParameterTypes()[0], adapter.priority(sub), adapter.receiveCanceled(sub), h,
                            m.getDeclaringClass().getName() + "." + m.getName(), genericOf(m), adapter.currentOwnerToken()));
                } catch (IllegalAccessException | RuntimeException e) {
                    LOG.error("[{}] Could not access event handler {}", name, m, e);
                }
            }
        }
        listeners.addAll(added);
        byOwner.put(target, added);
        dispatchCache.clear();
        interest.clear();
        runDeferred();
    }

    /** Registers a callback supplied through Forge's per-event listener lists. */
    public synchronized void registerDirect(Object owner, Class<?> eventType, int priority, MethodHandle callback) {
        Listener listener = new Listener(owner, eventType, priority, true, callback, owner.getClass().getName(), null, adapter.currentOwnerToken());
        listeners.add(listener);
        byOwner.computeIfAbsent(owner, key -> new ArrayList<>()).add(listener);
        dispatchCache.clear();
        interest.clear();
        runDeferred();
    }

    public synchronized void unregisterDirect(Object owner, Class<?> eventType) {
        List<Listener> own = byOwner.get(owner);
        if (own == null) return;
        own.removeIf(listener -> {
            if (listener.eventType != eventType) return false;
            listeners.remove(listener);
            return true;
        });
        if (own.isEmpty()) byOwner.remove(owner);
        dispatchCache.clear();
        interest.clear();
    }

    public synchronized void clear(Class<?> eventType) {
        for (var listener : List.copyOf(listeners)) {
            if (eventType == null || listener.eventType == eventType) unregisterDirect(listener.owner, listener.eventType);
        }
        if (eventType == null) staticHandlers.clear();
    }

    private record Deferred(Class<?> eventType, Runnable action) {}

    private final List<Deferred> deferred = new ArrayList<>();

    /**
     * Runs {@code action} once, as soon as a listener that receives {@code eventType} is registered (now if one already is). Bridges use it
     * to hook a modern event only when a legacy mod listens, so the modern event has no listener (and e.g. C2ME keeps its optimizations) otherwise.
     */
    public synchronized void whenListened(Class<?> eventType, Runnable action) {
        if (hasListeners(eventType)) action.run();
        else deferred.add(new Deferred(eventType, action));
    }

    private void runDeferred() {
        if (deferred.isEmpty()) return;
        for (var it = deferred.iterator(); it.hasNext();) {
            Deferred d = it.next();
            if (hasListeners(d.eventType)) {
                it.remove();
                d.action.run();
            }
        }
    }

    private static final int DISABLE_AFTER = 1000;
    /** Failures in a row per handler (reset by a success); only handlers that ever failed are in here. */
    private static final java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.atomic.AtomicInteger> STREAKS =
            new java.util.concurrent.ConcurrentHashMap<>();

    private synchronized void disable(Listener l, Throwable t, int failures) {
        if (!listeners.remove(l)) return;
        List<Listener> own = byOwner.get(l.owner);
        if (own != null) own.remove(l);
        dispatchCache.clear();
        interest.clear();
        LOG.error("[{}] Legacy event handler {} is disabled after {} failure(s) (last: {})", name, l.name, failures, t.toString());
    }

    public synchronized void unregister(Object target) {
        List<Listener> removed = byOwner.remove(target);
        if (removed != null) {
            listeners.removeAll(removed);
            dispatchCache.clear();
            interest.clear();
        }
    }

    /** {@code -Dlegacyconnector.traceHandlers=<part of a handler's name>}: log (the first 60) runs of matching legacy event handlers. */
    private static final String TRACE_HANDLERS = Flags.TRACE_HANDLERS.get();
    private static int traceCount;

    private static final ThreadLocal<Boolean> MOD_LOCKED = new ThreadLocal<>();

    /**
     * Runs {@code posts} so that every handler it reaches runs under its mod's lock ({@link org.kylepitcock.legacyconnector.core.LegacyModLocks}),
     * the lock that mod's world generators hold too. 1.7.10 and 1.12.2 posted chunk load/populate events and ran world generators on the one
     * server thread, so mods keep plain (unsynchronised) sets and fields shared between them; here generation runs on workers.
     */
    public static void withModLocks(Runnable posts) {
        Boolean previous = MOD_LOCKED.get();
        MOD_LOCKED.set(Boolean.TRUE);
        try {
            posts.run();
        } finally {
            if (previous == null) MOD_LOCKED.remove(); else MOD_LOCKED.set(previous);
        }
    }

    /** Waits a few seconds for the lock (a handler that waits on a chunk must not deadlock the game); the caller runs unlocked when it did not get it. */
    private static boolean lockForHandler(java.util.concurrent.locks.ReentrantLock lock) {
        try {
            return lock.tryLock(5, java.util.concurrent.TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /** @return true if the event was canceled */
    public boolean post(Object event) {
        Class<?> eventClass = event.getClass();
        List<Listener> targets = targets(eventClass);
        // indexed: posted for every entity every tick and for HUD elements every frame (no iterator, no lambda per post)
        for (int i = 0, count = targets.size(); i < count; i++) {
            Listener l = targets.get(i);
            boolean canceledBefore = adapter.isCanceled(event);
            if (!l.receiveCanceled && canceledBefore) continue;
            if (l.generic != null && event instanceof GenericEventType g && g.mcc$genericType() != l.generic) continue;
            Object previousOwner = l.ownerToken == null ? null : adapter.enter(l.ownerToken);
            java.util.concurrent.locks.ReentrantLock modLock = null;
            if (MOD_LOCKED.get() != null && l.owner != null) {
                var candidate = org.kylepitcock.legacyconnector.core.LegacyModLocks.of(l.owner instanceof Class<?> c ? c : l.owner.getClass());
                if (lockForHandler(candidate)) modLock = candidate;
            }
            try {
                if (TRACE_HANDLERS != null && l.name.contains(TRACE_HANDLERS) && traceCount++ < 60) {
                    LOG.info("[{}] Legacy handler {} runs for {}", name, l.name, eventClass.getName());
                }
                l.handle.invoke(event);
                if (!STREAKS.isEmpty()) {
                    var streak = STREAKS.get(l.name);
                    if (streak != null) streak.set(0);
                }
                if (!canceledBefore && adapter.isCanceled(event) && l.lastReportedCancelClass != eventClass) {
                    l.lastReportedCancelClass = eventClass;
                    if (CANCELLERS.add(l.name + " " + eventClass.getName())) {
                        LOG.info("[{}] Legacy handler {} cancels {} (reported once)", name, l.name, eventClass.getName());
                    }
                }
            } catch (Throwable t) {
                // A handler that fails every tick would flood the log (and the disk) in seconds: say so a few times.
                int n = FAILURES.computeIfAbsent(l.name, k -> new java.util.concurrent.atomic.AtomicInteger()).incrementAndGet();
                if (n <= 3) {
                    LOG.error("[{}] Exception in legacy event handler {} for {}", name, l.name, eventClass.getName(), t);
                } else if (n == 4 || n % 5000 == 0) {
                    LOG.error("[{}] Legacy event handler {} keeps failing ({} times so far, last: {}); further failures are not logged", name,
                            l.name, n, t.toString());
                }
                // A handler that can never work is dropped instead of paying for an exception on every tick or frame (ChromatiCraft's
                // handlers, registered before the mod failed for want of DragonAPI, failed ~1,000 times a second): 1,000 failures in a
                // row without one success is not a passing glitch. (One branch failing on a missing class resets with every success.)
                int streak = STREAKS.computeIfAbsent(l.name, k -> new java.util.concurrent.atomic.AtomicInteger()).incrementAndGet();
                if (streak >= DISABLE_AFTER) disable(l, t, n);
                // Mixin reports an attempt to load an unapplied accessor interface as an Error,
                // not a LinkageError. It is still a broken legacy handler, not a fatal JVM error.
                if (t instanceof Error err && !(t instanceof LinkageError)
                        && !(t instanceof org.spongepowered.asm.mixin.transformer.throwables.IllegalClassLoadError)) throw err;
            } finally {
                if (modLock != null) modLock.unlock();
                if (l.ownerToken != null) adapter.exit(previousOwner);
            }
        }
        return adapter.isCanceled(event);
    }

    /** One listener as legacy code sees it (Forge's listener lists): its handler's name, priority and an invoker. */
    public record ListenerView(String name, int priority, Object owner, java.util.function.Consumer<Object> invoker) {}

    /** The listeners an event of {@code eventType} reaches, in dispatch order. */
    public List<ListenerView> listenersFor(Class<?> eventType) {
        List<ListenerView> out = new ArrayList<>();
        for (Listener l : dispatchCache.computeIfAbsent(eventType, this::collect)) {
            out.add(new ListenerView(l.name, l.priority, l.owner, event -> {
                try {
                    l.handle.invoke(event);
                } catch (RuntimeException | Error e) {
                    throw e;
                } catch (Throwable t) {
                    throw new RuntimeException(t);
                }
            }));
        }
        return out;
    }

    public boolean hasListeners(Class<?> eventType) {
        Boolean known = interest.get(eventType);
        if (known != null) return known;
        return interest.computeIfAbsent(eventType, t -> !collect(t).isEmpty());
    }

    /** The listeners of an event class in dispatch order: a plain read once cached (computeIfAbsent with this::collect allocates). */
    private List<Listener> targets(Class<?> eventType) {
        List<Listener> known = dispatchCache.get(eventType);
        if (known != null) return known;
        return dispatchCache.computeIfAbsent(eventType, this::collect);
    }

    private List<Listener> collect(Class<?> eventType) {
        List<Listener> out = new ArrayList<>();
        for (Listener l : listeners) {
            if (l.eventType.isAssignableFrom(eventType)) out.add(l);
        }
        out.sort(Comparator.comparingInt((Listener l) -> -l.priority));
        return out;
    }

    @Override
    public String toString() {
        return "LegacyEventBus[" + name + ", " + listeners.size() + " listeners]";
    }
}
