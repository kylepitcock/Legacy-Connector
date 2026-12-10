package org.kylepitcock.legacyconnector.v1_7_10.bridge;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * The tags generated from the ore dictionary, collected before they are written. A tag of the common convention with a group
 * ({@code c:ores/tin}, {@code c:ingots/tin}) is also listed in its parent ({@code c:ores}), as NeoForge lists its own: NeoForge only knows
 * the metals of the game, so a mod's tin was in {@code c:ores/tin} and in no {@code c:ores}.
 */
final class CommonTags {
    private static final Set<String> GROUPS = Set.of("c:ores", "c:ingots", "c:nuggets", "c:dusts", "c:gems", "c:storage_blocks",
            "c:raw_materials", "c:rods", "c:gears", "c:plates", "c:crops", "c:seeds");

    private final Map<String, Set<String>> tags = new LinkedHashMap<>();

    void add(String tag, Set<String> ids) {
        if (ids.isEmpty()) return;
        tags.computeIfAbsent(tag, k -> new LinkedHashSet<>()).addAll(ids);
        int slash = tag.indexOf('/');
        if (slash > 0 && GROUPS.contains(tag.substring(0, slash))) {
            tags.computeIfAbsent(tag.substring(0, slash), k -> new LinkedHashSet<>()).add("#" + tag);
        }
    }

    /** Puts {@code other} into every tag starting with {@code prefix} that lists {@code id}. */
    void alsoWherever(String id, String other, String prefix) {
        for (var e : new ArrayList<>(tags.entrySet())) {
            if (e.getKey().startsWith(prefix) && e.getValue().contains(id)) e.getValue().add(other);
        }
    }

    Map<String, Set<String>> tags() {
        return tags;
    }
}
