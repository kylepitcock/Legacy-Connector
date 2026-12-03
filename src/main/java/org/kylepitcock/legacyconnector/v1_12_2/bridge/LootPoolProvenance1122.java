package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;

/** Scoped source-name metadata for one loot codec invocation, never retained across reloads. */
public final class LootPoolProvenance1122 {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/Loot1122");
    private static final java.util.concurrent.atomic.AtomicBoolean MISSING_HOOK_LOGGED = new java.util.concurrent.atomic.AtomicBoolean();
    private static final java.util.Set<String> WARNED_FAILURES = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final ThreadLocal<ArrayDeque<Frame>> FRAMES = new ThreadLocal<>();
    private LootPoolProvenance1122() {}
    public static void failed(String phase, Throwable failure) {
        if (WARNED_FAILURES.add(phase))
            LOG.warn("Cannot capture loot pool source names during {}; retaining existing pool names: {}", phase, failure.toString());
    }
    private static final class Frame {
        final JsonElement json;
        LootTable table;
        List<LootPool> pools;
        boolean captured;
        Frame(JsonElement json) { this.json = json; }
    }
    public static void enter(JsonElement json) {
        var stack = FRAMES.get();
        if (stack == null) { stack = new ArrayDeque<>(); FRAMES.set(stack); }
        stack.push(new Frame(json));
    }
    /** Warn only when a table decoded successfully without passing the event hook. */
    public static void checkHook(boolean isLootType, java.util.Optional<?> result) {
        var stack = FRAMES.get();
        if (isLootType && stack != null && !stack.peek().captured && result.isPresent()
                && result.get() instanceof LootTable table && table != LootTable.EMPTY
                && MISSING_HOOK_LOGGED.compareAndSet(false, true))
            LOG.warn("Loot table source-name hook did not run; automatic legacy pool aliases are unavailable");
    }
    public static void exit() {
        var stack = FRAMES.get();
        stack.pop();
        if (stack.isEmpty()) FRAMES.remove();
    }
    public static void capture(LootTable table) {
        var stack = FRAMES.get();
        if (stack == null || stack.isEmpty()) return;
        var frame = stack.peek();
        frame.captured = true;
        try { frame.pools = LootMetadata1122.pools(table); frame.table = table; }
        catch (RuntimeException | LinkageError ex) { frame.table = null; frame.pools = null; failed("pool reflection", ex); }
    }
    /** A proven synthetic alias must not rename the corresponding modern pool. */
    public static boolean isAlias(LootPool pool, String legacyName) {
        var stack = FRAMES.get();
        if (stack == null || stack.isEmpty()) return false;
        var frame = stack.peek();
        if (frame.table == null || frame.pools == null) return false;
        var names = names(frame.table);
        if (names == null) return false;
        for (int i = 0; i < frame.pools.size(); i++)
            if (frame.pools.get(i) == pool && Objects.equals(names.get(i), legacyName)
                    && !Objects.equals(pool.getName(), legacyName)) return true;
        return false;
    }
    /** Null means the JSON and current table cannot be safely matched. */
    public static List<String> names(LootTable table) {
        var stack = FRAMES.get();
        if (stack == null || stack.isEmpty()) return null;
        var frame = stack.peek();
        if (frame.table != table || frame.pools == null || frame.json == null || !frame.json.isJsonObject()) return null;
        JsonObject json = frame.json.getAsJsonObject();
        if (!json.has("pools") || !json.get("pools").isJsonArray()) return null;
        JsonArray raw = json.getAsJsonArray("pools");
        List<LootPool> current;
        try { current = LootMetadata1122.pools(table); }
        catch (RuntimeException | LinkageError ex) { failed("pool validation", ex); return null; }
        if (raw.size() != current.size() || current.size() != frame.pools.size()) return null;
        List<String> result = new ArrayList<>();
        int unnamed = 0;
        for (int i = 0; i < raw.size(); i++) {
            if (current.get(i) != frame.pools.get(i) || !raw.get(i).isJsonObject()) return null;
            JsonObject pool = raw.get(i).getAsJsonObject();
            // Conditions can remove pools before the codec assigns names; do not infer their positions.
            if (pool.has("neoforge:conditions") || pool.has("conditions") && !pool.get("conditions").isJsonArray()) return null;
            String nativeName = current.get(i).getName();
            if (pool.has("name")) {
                if (!pool.get("name").isJsonPrimitive() || !pool.get("name").getAsJsonPrimitive().isString()) return null;
                String explicit = pool.get("name").getAsString();
                if (!Objects.equals(explicit, nativeName)) return null;
                result.add(explicit);
            } else {
                String generated = raw.size() == 1 ? "main" : "pool" + i;
                if (!Objects.equals(generated, nativeName)) return null;
                result.add(unnamed++ == 0 ? "main" : "pool" + (unnamed - 1));
            }
        }
        return List.copyOf(result);
    }
}
