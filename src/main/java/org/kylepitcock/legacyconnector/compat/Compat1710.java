package org.kylepitcock.legacyconnector.compat;

import org.kylepitcock.legacyconnector.compat.tinkers.TinkersRecipes1710;

/** Registration points for the narrowly scoped 1.7.10 native-mod adapters (each one labelled and keyed by mod id in its own class). */
public final class Compat1710 {
    private Compat1710() {}

    public static void register() {
        TinkersRecipes1710.register();
        org.kylepitcock.legacyconnector.compat.betterquesting.QuestBookBridge.register();
    }
}
