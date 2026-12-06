package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Set;

/** Prevents same-access, same-position hook recursion while allowing nested queries at other positions. */
final class HookPositionGuard1122 {
    static final int MAX_DEPTH = 32;
    private static final class State {
        final IdentityHashMap<Object, Set<Object>> accesses = new IdentityHashMap<>();
        int depth;
    }
    private final ThreadLocal<State> active = ThreadLocal.withInitial(State::new);

    boolean enter(Object access, Object pos) {
        var state = active.get();
        if (state.depth >= MAX_DEPTH || !state.accesses.computeIfAbsent(access, ignored -> new HashSet<>()).add(pos)) return false;
        state.depth++;
        return true;
    }

    void leave(Object access, Object pos) {
        var state = active.get();
        var positions = state.accesses.get(access);
        if (positions != null && positions.remove(pos)) {
            state.depth--;
            if (positions.isEmpty()) state.accesses.remove(access);
        }
        if (state.depth == 0) active.remove();
    }
}
