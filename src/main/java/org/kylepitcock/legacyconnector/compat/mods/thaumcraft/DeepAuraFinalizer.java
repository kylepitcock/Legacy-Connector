package org.kylepitcock.legacyconnector.compat.mods.thaumcraft;

/** Thaumcraft Fix's finalizer snapshots the normal aura; it is not an ore generator. */
public final class DeepAuraFinalizer {
    private static final String FINALIZER = "thecodex6824.thaumcraftfix.common.world.AuraFinalizerWorldGenerator";

    private DeepAuraFinalizer() {}

    /** Running this callback in the earlier shifted pass mutates aura before it exists. */
    public static boolean permitsShiftedPass(Object generator) {
        if (generator == null || !generator.getClass().getName().equals(FINALIZER)) return true;
        Class<?> type = generator.getClass();
        try {
            for (var mod : org.kylepitcock.legacyconnector.core.LegacyMods.all()) {
                if (!"thaumcraftfix".equals(mod.legacyId) || mod.mainClass == null) continue;
                boolean owner = type.getModule().isNamed() ? type.getModule() == mod.mainClass.getModule()
                        : type.getClassLoader() == mod.mainClass.getClassLoader();
                if (owner && "1.12.2-1.1.11".equals(mod.modVersion())) return false;
            }
        } catch (RuntimeException | LinkageError ignored) {
            // Unknown ownership or metadata retains the user's configured generation behavior.
        }
        return true;
    }

}
