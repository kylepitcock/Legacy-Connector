package org.kylepitcock.legacyconnector.compat;

import org.kylepitcock.legacyconnector.compat.tinkers.FoundryTinkers1710;

/** Registration points for the narrowly scoped 1.7.10 native-mod adapters (each one labelled and keyed by mod id in its own class). */
public final class Compat1710 {
    private Compat1710() {}

    /** Run before the ore dictionary tags and recipes are generated. */
    public static void beforeRecipes() {
        org.kylepitcock.legacyconnector.compat.mods.redpower.RedPowerOreNames.register();
        org.kylepitcock.legacyconnector.compat.mods.redpower.RedPowerCopper.register();
    }

    public static void register() {
        FoundryTinkers1710.register();
        org.kylepitcock.legacyconnector.compat.betterquesting.QuestBookBridge.register();
        org.kylepitcock.legacyconnector.compat.hqm.HqmBridge.register();
    }
}
