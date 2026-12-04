package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class HookPositionGuard1122Test {
    @Test void nestedQueriesAtDifferentPositionsOrWorldsRemainAllowed() {
        var guard = new HookPositionGuard1122();
        Object world = new Object(), other = new Object();
        assertTrue(guard.enter(world, 1));
        assertFalse(guard.enter(world, 1));
        assertTrue(guard.enter(world, 2));
        assertTrue(guard.enter(other, 1));
        guard.leave(world, 2);
        guard.leave(other, 1);
        assertFalse(guard.enter(world, 1));
        guard.leave(world, 1);
        assertTrue(guard.enter(world, 1));
        guard.leave(world, 1);
    }

    @Test void newlyCreatedViewsUseTheSameUnderlyingAccessIdentity() {
        var getter = (net.minecraft.world.level.BlockGetter) java.lang.reflect.Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[]{net.minecraft.world.level.BlockGetter.class}, (proxy, method, args) -> null);
        var first = WorldBridge1122.access(getter);
        var second = WorldBridge1122.access(getter);
        assertNotSame(first, second);
        assertSame(getter, WorldBridge1122.accessIdentity(first));
        assertSame(WorldBridge1122.accessIdentity(first), WorldBridge1122.accessIdentity(second));
    }

    @Test void cleanupAfterExceptionReleasesThePosition() {
        var guard = new HookPositionGuard1122();
        Object world = new Object();
        assertThrows(IllegalStateException.class, () -> {
            assertTrue(guard.enter(world, 42));
            try { throw new IllegalStateException("hook failure"); }
            finally { guard.leave(world, 42); }
        });
        assertTrue(guard.enter(world, 42));
        guard.leave(world, 42);
    }

    @Test void unlimitedDifferentPositionRecursionIsBounded() {
        var guard = new HookPositionGuard1122();
        Object world = new Object();
        for (int i = 0; i < HookPositionGuard1122.MAX_DEPTH; i++) assertTrue(guard.enter(world, i));
        assertFalse(guard.enter(world, HookPositionGuard1122.MAX_DEPTH));
        for (int i = HookPositionGuard1122.MAX_DEPTH - 1; i >= 0; i--) guard.leave(world, i);
        assertTrue(guard.enter(world, 0));
        guard.leave(world, 0);
    }
}
