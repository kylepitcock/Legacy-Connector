package org.kylepitcock.legacyconnector.v1_20_1.migrate;

/**
 * Super calls of 1.20.1 methods whose signature 1.21.1 changed. {@code super.getCloneItemStack(getter, pos, state)} in a mod class is redirected to a static
 * helper that converts the arguments and calls the 1.21.1 method on the object; that call is virtual, so it lands in the bridge the loader added to the same
 * class, which runs the mod's old method again, endlessly. The loader marks such a call ({@link #enter}, {@link #exit}); the bridges it reaches then pass it on
 * to their superclass ({@link #forward}) up to and including the class that made the super call, which ends the marking: Minecraft's own method runs.
 */
public final class SuperCalls {
    private SuperCalls() {}

    private static final class Pending {
        private final Object self;
        private final String key;
        private final String caller;

        private Pending(Object self, String key, String caller) {
            this.self = self;
            this.key = key;
            this.caller = caller;
        }
    }

    private static final ThreadLocal<Pending> PENDING = new ThreadLocal<>();

    /** Before the redirected super call {@code super.<key>} of class {@code caller} on {@code self}. */
    public static void enter(Object self, String key, String caller) {
        PENDING.set(new Pending(self, key, caller));
    }

    /** After it (also clears a mark no bridge consumed: the helper did not dispatch). */
    public static void exit() {
        PENDING.set(null);
    }

    /** At the start of a bridge of class {@code bridge}: true when the bridge must hand the call to its superclass instead of running the old method. */
    public static boolean forward(Object self, String key, String bridge) {
        Pending p = PENDING.get();
        if (p == null || p.self != self || !p.key.equals(key)) return false;
        if (p.caller.equals(bridge)) PENDING.set(null);
        return true;
    }
}
