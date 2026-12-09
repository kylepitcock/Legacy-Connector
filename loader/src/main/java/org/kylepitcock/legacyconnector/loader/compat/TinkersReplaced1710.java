package org.kylepitcock.legacyconnector.loader.compat;

import java.util.List;
import java.util.Set;
import org.kylepitcock.legacyconnector.loader.LegacyJar;
import org.kylepitcock.legacyconnector.loader.LegacyVersion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A 1.7.10 (or older) Tinkers' Construct next to a modern one (Modern Foundry, or Neo Tinkers'): the old mod is not run. Its jar stays as a
 * class library without a mod, because add-ons are compiled against its API. 1.12.2 has its own handling ({@link TinkersApiRelocation1122}).
 * Labelled, isolated and easy to remove; keyed by mod id.
 */
public final class TinkersReplaced1710 {
    private static final Logger LOG = LoggerFactory.getLogger("Legacy Connector");
    private static final String ID = "tconstruct";

    private TinkersReplaced1710() {}

    /** Takes the mod declaration out of the old jar. True when one was taken: add-ons must then be told the mod is present. */
    public static boolean apply(List<LegacyJar> legacy, Set<String> modernIds) {
        if (modernIds == null || !modernIds.contains("modernfoundry") && !modernIds.contains(ID)) return false;
        boolean replaced = false;
        for (LegacyJar jar : legacy) {
            if (jar.version == LegacyVersion.V1_12_2 || !jar.mods.removeIf(m -> ID.equals(m.modernId()))) continue;
            replaced = true;
            String note = "Tinkers' Construct is not run because a modern Tinkers' Construct is installed; its classes stay available to add-ons";
            jar.notes.add(note);
            LOG.info("Legacy Connector: {}: {}", jar.fileName(), note);
        }
        return replaced;
    }
}
