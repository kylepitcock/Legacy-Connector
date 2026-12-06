package org.kylepitcock.legacyconnector;

import legacyconnector.v1_12_2.net.minecraft.util.LazyLoadBase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LazyLoadBase1122Test {
    @Test
    void loadsOnceAndCachesTheOriginalValue() {
        Object expected = new Object();
        int[] calls = {0};
        LazyLoadBase<Object> lazy = new LazyLoadBase<>() {
            public Object load() { calls[0]++; return expected; }
        };
        assertSame(expected, lazy.getValue());
        assertSame(expected, lazy.getValue());
        assertEquals(1, calls[0]);
    }

    @Test
    void cachesNullAndDoesNotRetryAnException() {
        int[] calls = {0};
        LazyLoadBase<Object> empty = new LazyLoadBase<>() {
            public Object load() { calls[0]++; return null; }
        };
        assertNull(empty.getValue());
        assertNull(empty.getValue());
        assertEquals(1, calls[0]);

        LazyLoadBase<Object> failing = new LazyLoadBase<>() {
            public Object load() { throw new IllegalStateException(); }
        };
        assertThrows(IllegalStateException.class, failing::getValue);
        assertNull(failing.getValue());
    }
}
