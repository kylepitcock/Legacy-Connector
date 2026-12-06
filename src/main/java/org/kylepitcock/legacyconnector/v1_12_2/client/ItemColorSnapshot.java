package org.kylepitcock.legacyconnector.v1_12_2.client;

import java.util.IdentityHashMap;
import java.util.Map;

/** Snapshot existing handlers before registration replaces the live registry entries. */
final class ItemColorSnapshot {
    private ItemColorSnapshot() {}
    static <K, V> Map<K, V> capture(Map<K, V> handlers, Iterable<K> items) {
        Map<K, V> snapshot = new IdentityHashMap<>();
        for (K item : items) {
            V provider = handlers.get(item);
            if (provider != null) snapshot.put(item, provider);
        }
        return snapshot;
    }
}
