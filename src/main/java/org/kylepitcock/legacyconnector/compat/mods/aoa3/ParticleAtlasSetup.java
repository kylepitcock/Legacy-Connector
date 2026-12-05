package org.kylepitcock.legacyconnector.compat.mods.aoa3;

/** Delays the mod's original particle setup until its sprite has real atlas coordinates. */
public final class ParticleAtlasSetup {
    private ParticleAtlasSetup() {}

    public static void defer(Class<?> particleRegister) {
        org.kylepitcock.legacyconnector.v1_12_2.client.AfterFirstAtlas1122.submit(() -> {
            try {
                particleRegister.getMethod("doInitTasks").invoke(null);
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/Particles").warn("Legacy particle setup failed after atlas stitching", e);
            }
        });
    }
}
