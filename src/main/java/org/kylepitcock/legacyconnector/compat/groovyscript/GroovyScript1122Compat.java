package org.kylepitcock.legacyconnector.compat.groovyscript;

import java.lang.reflect.Field;
import java.util.List;
import net.neoforged.fml.ModList;
import org.kylepitcock.legacyconnector.compat.jdk.ReflectionCompat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Compatibility for GroovyScript's legacy decompiler running over the host-compiled 1.12 API shims. */
public final class GroovyScript1122Compat {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/GroovyScript");
    private static final String DECOMPILER = "com.cleanroommc.groovyscript.sandbox.transformer.AsmDecompileHelper";

    private GroovyScript1122Compat() {}

    /** Called before any legacy preInit handlers, when GroovyScript starts its init scripts. */
    public static void prepareLegacyDecompiler() {
        if (!ModList.get().isLoaded("groovyscript")) return;
        try {
            Class<?> helper = Class.forName(DECOMPILER, true, Thread.currentThread().getContextClassLoader());
            Field exceptions = ReflectionCompat.getDeclaredField(helper, "transformerExceptions");
            ReflectionCompat.setAccessible(exceptions, true);
            Object value = ReflectionCompat.get(exceptions, null);
            if (!(value instanceof List<?> list)) {
                LOG.warn("GroovyScript decompiler transformer exclusion list has unexpected type {}", value == null ? "null" : value.getClass().getName());
                return;
            }
            @SuppressWarnings("unchecked")
            List<String> prefixes = (List<String>) list;
            addShimPrefixes(prefixes);
            LOG.info("GroovyScript decompiler will read Connector 1.12 shim bytecode without legacy coremod transforms");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LOG.warn("Could not exclude translated 1.12 shim bytecode from GroovyScript's legacy coremod transforms", e);
        }
    }

    static void addShimPrefixes(List<String> prefixes) {
        if (!prefixes.contains("legacyconnector.v1_12_2.")) prefixes.add("legacyconnector.v1_12_2.");
        if (!prefixes.contains("legacyconnector_synth.v1_12_2.")) prefixes.add("legacyconnector_synth.v1_12_2.");
    }
}
