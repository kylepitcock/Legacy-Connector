package legacyconnector.v1_12_2.crafttweaker;

import java.lang.annotation.Annotation;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.apache.logging.log4j.Logger;

public final class CraftTweakerAPI {
    private static final Set<String> REPORTED_CLASS_REGISTRATIONS = ConcurrentHashMap.newKeySet();

    private CraftTweakerAPI() {}

    private record NativeAction(IAction original) implements com.blamejared.crafttweaker.api.action.base.IAction {
        @Override public void apply() { original.apply(); }
        @Override public String describe() { return original.describe(); }
        @Override public String systemName() { return "LegacyConnector"; }

        @Override
        public boolean validate(Logger logger) {
            if (original.validate()) return true;
            logger.error("Action could not be applied: {}", original.describeInvalid());
            return false;
        }
    }

    public static void apply(IAction original) {
        NativeAction action = new NativeAction(original);
        try {
            com.blamejared.crafttweaker.api.CraftTweakerAPI.apply(action);
            return;
        } catch (UnsupportedOperationException error) {
            // CT 21 refuses actions outside a script run. In 1.12 add-ons also applied them
            // from Forge lifecycle callbacks, where the operation was synchronous.
            if (!"Unable to apply an action outside of a script run".equals(error.getMessage())) throw error;
        }
        Logger logger = action.logger();
        if (!action.validate(logger)) return;
        String description = action.describe();
        if (description != null && !description.isEmpty()) logger.info(description);
        action.apply();
    }

    public static void logInfo(String message) { logger().info(message); }
    public static void logWarning(String message) { logger().warn(message); }
    public static void logError(String message) { logger().error(message); }
    public static void logError(String message, Throwable error) { logger().error(message, error); }
    public static void logCommand(String message) { logger().info(message); }
    public static void logDefault(String message) { logger().info(message); }

    /**
     * CraftTweaker 4 uses this while reporting registration errors. In particular, ZenUtils parses the
     * returned value unconditionally, so the synthesized null default turns an ordinary registration
     * diagnostic into a preInit NPE. Match CT4's file:line lookup and its non-null fallback.
     */
    public static String getScriptFileAndLine() {
        return getScriptFileAndLine(Thread.currentThread().getStackTrace());
    }

    static String getScriptFileAndLine(StackTraceElement[] stack) {
        if (stack != null) for (StackTraceElement frame : stack) {
            if (frame == null) continue;
            String file = frame.getFileName();
            if (file != null && file.endsWith(".zs")) return file + ":" + frame.getLineNumber();
        }
        return "<?>";
    }

    private static Logger logger() {
        return com.blamejared.crafttweaker.api.CraftTweakerAPI.getLogger("LegacyConnector");
    }

    /**
     * CraftTweaker 4 add-ons call this directly during their lifecycle callbacks. CraftTweaker 21
     * discovers native wrappers through its own registry, so a matching wrapper stays discoverable
     * there and the old declaration is skipped. Unmatched legacy classes are also isolated here:
     * they are reported by class name, but never represented by an empty Zen class or fake methods.
     */
    public static void registerClass(Class<?> scriptClass) {
        String className = scriptClass == null ? "<null>" : scriptClass.getName();
        String zenName = legacyZenClassName(scriptClass);
        boolean matched = zenName != null && hasNativeBinding(zenName);
        String reportKey = className + "|" + (matched ? "matched" : "unsupported");
        if (!REPORTED_CLASS_REGISTRATIONS.add(reportKey)) return;
        if (matched) {
            logger().info("Using native CraftTweaker 21 binding {} for legacy class {}; skipping its CraftTweaker 4 registration",
                    zenName, className);
        } else {
            logger().warn("Skipping unsupported legacy CraftTweaker API class {} (ZenClass: {}): no matching registered CraftTweaker 21 binding with satisfied mod dependencies",
                    className, zenName == null ? "<missing>" : zenName);
        }
    }

    private static String legacyZenClassName(Class<?> scriptClass) {
        if (scriptClass == null) return null;
        for (Annotation annotation : scriptClass.getDeclaredAnnotations()) {
            if (!annotation.annotationType().getName().endsWith(".ZenClass")) continue;
            try {
                Object value = annotation.annotationType().getMethod("value").invoke(annotation);
                return value instanceof String name && !name.isBlank() ? name : null;
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
                return null;
            }
        }
        return null;
    }

    private static boolean hasNativeBinding(String zenName) {
        try {
            var registry = com.blamejared.crafttweaker.api.CraftTweakerAPI.getRegistry();
            if (registry == null || registry.getZenClassRegistry() == null) return false;
            var zenClasses = registry.getZenClassRegistry();
            String packageName = zenName.contains(".")
                    ? zenName.substring(0, zenName.lastIndexOf('.'))
                    : "";
            Collection<com.blamejared.crafttweaker.api.zencode.IScriptLoader> loaders = registry.getAllLoaders();
            if (loaders == null) return false;
            for (var loader : loaders) {
                List<Class<?>> candidates = zenClasses.getClassesInPackage(loader, packageName);
                if (candidates == null) continue;
                for (Class<?> candidate : candidates) {
                    if (!zenClasses.getNameFor(loader, candidate).filter(zenName::equals).isPresent()) continue;
                    var registration = candidate.getAnnotation(com.blamejared.crafttweaker.api.annotation.ZenRegister.class);
                    if (registration == null) continue;
                    boolean dependenciesLoaded = true;
                    for (String dependency : registration.modDeps()) {
                        if (!net.neoforged.fml.ModList.get().isLoaded(dependency)) {
                            dependenciesLoaded = false;
                            break;
                        }
                    }
                    if (dependenciesLoaded) return true;
                }
            }
        } catch (RuntimeException | LinkageError ignored) {
            // CT's registry may not be ready yet or an optional native API may not resolve. Do not
            // claim that a binding exists; the explicit unsupported-class warning below is safer.
        }
        return false;
    }
}
