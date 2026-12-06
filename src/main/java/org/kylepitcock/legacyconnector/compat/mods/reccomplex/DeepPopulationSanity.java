package org.kylepitcock.legacyconnector.compat.mods.reccomplex;

/** Recurrent Complex Volts' population sanity callback is not an ore generator. */
public final class DeepPopulationSanity {
    private static final String CHECKER = "ivorius.reccomplex.world.gen.feature.GenerationSanityChecker";

    private DeepPopulationSanity() {}

    /** Keep its normal pass, but don't replay its saved-data mutations before population in a deep ore pass. */
    public static boolean permitsShiftedPass(Object generator) {
        if (generator == null) return true;
        Class<?> type = generator.getClass();
        try {
            if (!type.isHidden() || !CHECKER.equals(type.getNestHost().getName())) return true;
            for (var mod : org.kylepitcock.legacyconnector.core.LegacyMods.all()) {
                if (!"reccomplex".equals(mod.legacyId) || mod.mainClass == null) continue;
                boolean owner = type.getModule().isNamed() ? type.getModule() == mod.mainClass.getModule()
                        : type.getClassLoader() == mod.mainClass.getClassLoader();
                if (owner && "2.0.0.9".equals(mod.modVersion())) return false;
            }
        } catch (RuntimeException | LinkageError ignored) {
            // Unknown identity retains the configured generation behavior.
        }
        return true;
    }
}
