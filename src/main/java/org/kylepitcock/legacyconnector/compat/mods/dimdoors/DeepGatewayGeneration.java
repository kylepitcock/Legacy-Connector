package org.kylepitcock.legacyconnector.compat.mods.dimdoors;

/** Dimensional Doors' gateway callback builds structures and is not an ore generator. */
public final class DeepGatewayGeneration {
    private static final String GATEWAY = "org.dimdev.dimdoors.shared.world.gateways.GatewayGenerator";

    private DeepGatewayGeneration() {}

    /** Keep the original callback in the normal pass, with no ore-write partition or shifted replay. */
    public static boolean permitsShiftedPass(Object generator) {
        if (generator == null || !generator.getClass().getName().equals(GATEWAY)) return true;
        Class<?> type = generator.getClass();
        try {
            for (var mod : org.kylepitcock.legacyconnector.core.LegacyMods.all()) {
                if (!"dimdoors".equals(mod.legacyId) || mod.mainClass == null) continue;
                boolean owner = type.getModule().isNamed() ? type.getModule() == mod.mainClass.getModule()
                        : type.getClassLoader() == mod.mainClass.getClassLoader();
                if (owner && "3.2.2".equals(mod.modVersion())) return false;
            }
        } catch (RuntimeException | LinkageError ignored) {
            // Unknown ownership or metadata retains the user's configured generation behavior.
        }
        return true;
    }
}
