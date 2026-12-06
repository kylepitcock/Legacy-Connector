package legacyconnector.v1_7_10.minetweaker;

import legacyconnector.v1_7_10.minetweaker.api.oredict.IOreDict;
import legacyconnector.v1_7_10.minetweaker.api.oredict.IOreDictEntry;
import legacyconnector.v1_7_10.minetweaker.api.server.IServer;
import legacyconnector.v1_7_10.net.minecraftforge.oredict.OreDictionary;
import org.kylepitcock.legacyconnector.compat.minetweaker.MineTweakerHost1710;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * MineTweaker 3's add-on API on native CraftTweaker. Add-ons apply actions and register commands; the ZenScript language and its
 * bindings are not run here, native CraftTweaker reads its own scripts.
 */
public class MineTweakerAPI {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/MineTweaker");

    public static IServer server = MineTweakerHost1710.server();
    public static IOreDict oreDict = new IOreDict() {
        @Override public IOreDictEntry get(String name) { return () -> name; }
        @Override public java.util.List<IOreDictEntry> getEntries() {
            java.util.List<IOreDictEntry> out = new java.util.ArrayList<>();
            for (String name : OreDictionary.getOreNames()) out.add(() -> name);
            return out;
        }
    };

    private static final java.util.Set<String> REPORTED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public static void apply(IUndoableAction action) { MineTweakerHost1710.apply(action); }

    public static void logCommand(String message) { LOG.info(message); }
    public static void logInfo(String message) { LOG.info(message); }
    public static void logWarning(String message) { LOG.warn(message); }
    public static void logError(String message) { LOG.error(message); }
    public static void logError(String message, Throwable error) { LOG.error(message, error); }

    public static void registerClass(Class<?> zenClass) { ignored("ZenScript class", zenClass.getName()); }
    public static void registerClassRegistry(Class<?> registry) { ignored("ZenScript class registry", registry.getName()); }
    public static void registerClassRegistry(Class<?> registry, String name) { ignored("ZenScript class registry", registry.getName()); }
    public static boolean registerClassRegistry(String className) { ignored("ZenScript class registry", className); return false; }
    public static boolean registerClassRegistry(String className, String name) { ignored("ZenScript class registry", className); return false; }
    public static void registerRemover(IRecipeRemover remover) { ignored("recipe remover", remover.getClass().getName()); }
    public static void registerBracketHandler(IBracketHandler handler) { ignored("bracket handler", handler.getClass().getName()); }

    private static void ignored(String kind, String name) {
        if (REPORTED.add(kind + name)) {
            LOG.info("MineTweaker add-on {} {} is accepted but not run: native CraftTweaker executes its own scripts", kind, name);
        }
    }
}
