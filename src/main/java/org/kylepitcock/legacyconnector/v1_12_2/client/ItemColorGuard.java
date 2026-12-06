package org.kylepitcock.legacyconnector.v1_12_2.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.IntSupplier;

/** Prevent cyclic item/tint delegation while allowing other stacks and tint layers to be evaluated. */
final class ItemColorGuard {
    private record Entry(Object stack, int tint) {}
    private static final ThreadLocal<List<Entry>> ACTIVE = ThreadLocal.withInitial(ArrayList::new);
    private ItemColorGuard() {}

    static <T> int evaluate(T stack, int tint, BiPredicate<T, T> same, IntSupplier color) {
        var active = ACTIVE.get();
        // A pathological chain can keep producing distinct stacks; bound it as well as detecting cycles.
        if (active.size() >= 64) return -1;
        for (var entry : active) {
            @SuppressWarnings("unchecked") T previous = (T) entry.stack();
            if (entry.tint() == tint && same.test(previous, stack)) return -1;
        }
        active.add(new Entry(stack, tint));
        try {
            return color.getAsInt();
        } finally {
            active.remove(active.size() - 1);
            if (active.isEmpty()) ACTIVE.remove();
        }
    }
}
