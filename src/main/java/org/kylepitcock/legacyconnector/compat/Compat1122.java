package org.kylepitcock.legacyconnector.compat;

import org.kylepitcock.legacyconnector.compat.tinkers.FoundryClientApi1122;
import org.kylepitcock.legacyconnector.compat.tinkers.FoundryFluids1122;
import org.kylepitcock.legacyconnector.compat.tinkers.FoundryMaterials1122;

/** Registration points for narrowly scoped 1.12.2 native-mod adapters. */
public final class Compat1122 {
    private Compat1122() {}

    public static void register() {
        FoundryMaterials1122.register();
    }

    public static void beforePreInit() {
        FoundryFluids1122.bind();
        FoundryClientApi1122.initialize();
    }
}
