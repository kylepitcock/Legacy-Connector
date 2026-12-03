package org.kylepitcock.legacyconnector.v1_12_2.client;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Objects;
import org.junit.jupiter.api.Test;

class ItemColorGuardTest {
    private static int run(String stack, int tint, java.util.function.IntSupplier supplier) {
        return ItemColorGuard.evaluate(stack, tint, Objects::equals, supplier);
    }

    @Test void recursiveDelegationStopsButOtherStacksAndTintsStillRun() {
        assertEquals(-1, run("same", 0, () -> run(new String("same"), 0, () -> 9)));
        assertEquals(9, run("same", 0, () -> run("other", 0, () -> 9)));
        assertEquals(7, run("same", 0, () -> run("same", 1, () -> 7)));
        assertEquals(3, run("same", 0, () -> 3));
    }

    private static int descend(int depth) {
        return run("stack-" + depth, 0, () -> descend(depth + 1));
    }

    @Test void boundsChainsOfDistinctStacks() {
        assertEquals(-1, descend(0));
        assertEquals(5, run("stack-0", 0, () -> 5));
    }

    @Test void failureUnwindsGuard() {
        assertThrows(IllegalStateException.class, () -> run("same", 0, () -> { throw new IllegalStateException(); }));
        assertEquals(4, run("same", 0, () -> 4));
    }
}
