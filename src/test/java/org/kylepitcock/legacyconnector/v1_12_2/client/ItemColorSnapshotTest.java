package org.kylepitcock.legacyconnector.v1_12_2.client;

import static org.junit.jupiter.api.Assertions.*;
import java.util.IdentityHashMap;
import java.util.List;
import org.junit.jupiter.api.Test;

class ItemColorSnapshotTest {
    @Test void retainsPriorHandlerWhenNativeRegistryIsReplaced() {
        Object item = new Object();
        Object other = new Object();
        java.util.function.IntSupplier original = () -> 0x123456;
        java.util.function.IntSupplier replacement = () -> 0x654321;
        var registry = new IdentityHashMap<Object, java.util.function.IntSupplier>();
        registry.put(item, original);
        var captured = ItemColorSnapshot.capture(registry, List.of(item, other));
        registry.put(item, replacement);
        assertSame(original, captured.get(item));
        assertNull(captured.get(other));
        assertEquals(0x123456, captured.get(item).getAsInt());
    }
}
