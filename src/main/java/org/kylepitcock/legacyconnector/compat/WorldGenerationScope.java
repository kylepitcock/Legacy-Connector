package org.kylepitcock.legacyconnector.compat;

/** Callback-local compatibility state for original legacy world generators. */
public final class WorldGenerationScope {
    private WorldGenerationScope() {}

    public static boolean enter(Object generator) {
        return org.kylepitcock.legacyconnector.compat.mods.dimdoors.SchematicSections.enter(generator);
    }

    public static void leave(boolean previous) {
        org.kylepitcock.legacyconnector.compat.mods.dimdoors.SchematicSections.leave(previous);
    }
}
