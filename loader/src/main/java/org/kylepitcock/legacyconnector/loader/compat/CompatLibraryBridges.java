package org.kylepitcock.legacyconnector.loader.compat;

import java.util.List;
import org.kylepitcock.legacyconnector.loader.LibraryBridges.Bridge;

/**
 * Library bridges for one specific mod. They live here, not in the core bridge table, so the core stays free of mod names
 * (tools/dev/check_mod_specific.py); {@code LibraryBridges.KNOWN} includes this list. Each entry is labelled and easy to remove.
 */
public final class CompatLibraryBridges {
    private CompatLibraryBridges() {}

    public static final List<Bridge> BRIDGES = List.of(
            // Avaritiaddons (1.12.2) extreme crafting is mapped to the native Re:Avaritia recipes and content.
            new Bridge("avaritia", "morph/avaritia/", "avaritia", "avaritia1122"));
}
