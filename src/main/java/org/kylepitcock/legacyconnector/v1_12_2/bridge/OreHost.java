package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Which ground an old ore sits in, told by its names and harvest tool (1.12 had no such notion beyond them). */
public final class OreHost {
    private OreHost() {}

    /** The tags every subtype of a block has: what a tag of the whole block may claim. Empty for no subtypes. */
    static Set<String> common(List<Set<String>> subtypes) {
        if (subtypes.isEmpty()) return Set.of();
        Set<String> out = new LinkedHashSet<>(subtypes.get(0));
        for (Set<String> tags : subtypes) out.retainAll(tags);
        return out;
    }

    /**
     * @param texts ore dictionary names and display name
     * @param tool the harvest tool the block declares for this subtype, or null
     * @return null for a stone ore; else {@code netherrack}, {@code end_stone}, {@code gravel}, {@code sand}, or {@code ""} for
     *     another soft ground
     */
    public static String of(Collection<String> texts, String tool) {
        StringBuilder words = new StringBuilder(" ");
        for (String text : texts) {
            String spaced = text.replaceAll("(?<=[a-z])(?=[A-Z])", " ").toLowerCase(Locale.ROOT);
            for (String w : spaced.split("[^a-z]+")) if (!w.isEmpty()) words.append(w).append(' ');
            words.append("| ");
        }
        String s = words.toString();
        if (s.contains(" netherrack ") || s.contains(" nether ")) return "netherrack";
        if (s.contains(" end stone ") || s.contains(" endstone ") || s.contains(" ore end ")) return "end_stone";
        boolean shovel = "shovel".equals(tool);
        if (s.contains(" gravel ") || shovel && s.contains(" shale ")) return "gravel";
        // saltpeter (niter) is the mineral that forms in sand and desert ground, not in rock: a mod's saltpeter ore sits in sand
        if (s.contains(" sand ") || s.contains(" saltpeter ") || s.contains(" saltpetre ") || s.contains(" niter ") || s.contains(" nitre ")) return "sand";
        return shovel ? "" : null;
    }
}
