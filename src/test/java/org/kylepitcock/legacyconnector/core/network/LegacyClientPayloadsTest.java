package org.kylepitcock.legacyconnector.core.network;

import static org.junit.jupiter.api.Assertions.*;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class LegacyClientPayloadsTest {
    @Test
    void disconnectedClientDropsWithoutInvokingSender() {
        AtomicInteger sends = new AtomicInteger();
        LegacyClientPayloads.dispatch(() -> null, ignored -> sends.incrementAndGet());
        assertEquals(0, sends.get());
    }

    @Test
    void connectedClientUsesExactlyTheCapturedConnection() {
        Object connection = new Object();
        AtomicInteger lookups = new AtomicInteger();
        LegacyClientPayloads.dispatch(() -> { lookups.incrementAndGet(); return connection; }, actual -> assertSame(connection, actual));
        assertEquals(1, lookups.get());
    }

    @Test
    void senderFailureIsNotMistakenForMissingConnection() {
        assertThrows(NullPointerException.class, () -> LegacyClientPayloads.dispatch(Object::new, ignored -> { throw new NullPointerException("send failure"); }));
    }
}
