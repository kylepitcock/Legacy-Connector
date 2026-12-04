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

    /** A hosted 1.12 script means the old API when both it and the host expose the same name. */
    public static String legacyTypeName(String name) {
        if (name == null || !(name.startsWith("net.minecraft.") || name.startsWith("net.minecraftforge."))) return name;
        // Only the hosted legacy GroovyScript loader; a modern Groovy consumer may share this
        // ResolveVisitor and must retain the host names. Check the actual module, not only its name.
        Class<?> compiler = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).walk(frames -> frames
                .filter(frame -> frame.getClassName().equals("com.cleanroommc.groovyscript.sandbox.GroovyScriptClassLoader")
                        && frame.getMethodName().equals("doParseClass"))
                .map(StackWalker.StackFrame::getDeclaringClass).findFirst().orElse(null));
        if (compiler == null) return name;
        boolean legacy = org.kylepitcock.legacyconnector.core.LegacyMods.all().stream().anyMatch(mod ->
                "groovyscript".equals(mod.legacyId) && "1.12.2".equals(mod.version) && mod.mainClass != null
                        && mod.mainClass.getModule() == compiler.getModule());
        return legacy ? existingLegacyTypeName(name, GroovyScript1122Compat.class.getClassLoader()) : name;
    }

    static String existingLegacyTypeName(String name, ClassLoader loader) {
        if (name == null || !(name.startsWith("net.minecraft.") || name.startsWith("net.minecraftforge."))) return name;
        for (String prefix : List.of("legacyconnector.v1_12_2.", "legacyconnector_synth.v1_12_2.")) {
            String translated = prefix + name;
            if (loader.getResource(translated.replace('.', '/') + ".class") != null) return translated;
        }
        return name;
    }

    static void addShimPrefixes(List<String> prefixes) {
        if (!prefixes.contains("legacyconnector.v1_12_2.")) prefixes.add("legacyconnector.v1_12_2.");
        if (!prefixes.contains("legacyconnector_synth.v1_12_2.")) prefixes.add("legacyconnector_synth.v1_12_2.");
    }
}
