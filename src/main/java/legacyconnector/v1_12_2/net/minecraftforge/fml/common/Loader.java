package legacyconnector.v1_12_2.net.minecraftforge.fml.common;

import org.kylepitcock.legacyconnector.core.flags.Flags;
import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import org.kylepitcock.legacyconnector.core.LegacyModRecord;
import org.kylepitcock.legacyconnector.core.LegacyMods;
import org.kylepitcock.legacyconnector.v1_12_2.LegacyModContainer1122;

public class Loader {
    /** Read by reflection (Custom Main Menu's {@code #mcpversion#} placeholder). */
    private static String mcpversion = "9.42";

    /** Forge's directory fields, read by reflection (Base's resource loader puts its folder into {@code minecraftDir}). */
    private static File minecraftDir = mcc$dir(null);
    private final File canonicalConfigDir = mcc$dir("config");
    private final File canonicalModsDir = mcc$dir("mods");

    private static File mcc$dir(String child) {
        File game = FMLPaths.GAMEDIR.get() == null ? new File(".").getAbsoluteFile() : FMLPaths.GAMEDIR.get().toAbsolutePath().toFile();
        return child == null ? game : new File(game, child);
    }

    public static final String MC_VERSION = "1.12.2";
    private static final Loader INSTANCE = new Loader();

    public static Loader instance() {
        // game paths are initialized after some legacy shims are first touched by config setup
        if (FMLPaths.GAMEDIR.get() != null) minecraftDir = mcc$dir(null);
        return INSTANCE;
    }

    /** FML's mod discoverer; coremods and mixin loaders read it by reflection (EnderCore's annotation mixins ask its ASM data table). */
    private final legacyconnector.v1_12_2.net.minecraftforge.fml.common.discovery.ModDiscoverer discoverer =
            new legacyconnector.v1_12_2.net.minecraftforge.fml.common.discovery.ModDiscoverer();

    /** FML's load controller; libraries read its per-mod lifecycle buses by reflection (SuperMartijn642's Core Lib). */
    private final LoadController modController = new LoadController();

    /** Populate Forge's class-package ownership index after mod construction. */
    public static void mcc$buildPackageOwners() {
        INSTANCE.modController.mcc$buildPackageOwners();
    }

    /**
     * True for legacy mods (by legacy id), for platform ids legacy code probes for, and for modern NeoForge mods
     * whose id equals the normalized legacy id (so {@code isModLoaded("Baubles")} finds a modern "baubles").
     */
    /** Mod containers of legacy coremods (FML registered them as mods; mods check their ids). */
    private static final List<ModContainer> MCC$CORE_CONTAINERS = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static volatile LoaderState mcc$state = LoaderState.LOADING;

    public static void mcc$addCoreModContainer(ModContainer container) {
        if (container != null && container.getModId() != null) MCC$CORE_CONTAINERS.add(container);
    }

    /** The coremods' containers. */
    public static List<ModContainer> mcc$coreContainers() {
        return java.util.Collections.unmodifiableList(MCC$CORE_CONTAINERS);
    }

    public static boolean mcc$isLoading() {
        return mcc$state.ordinal() >= LoaderState.CONSTRUCTING.ordinal() && mcc$state.ordinal() <= LoaderState.POSTINITIALIZATION.ordinal();
    }

    /** Legacy mixins intercept this boundary before per-mod handlers run. Reloading a world only resets the state. */
    public static void mcc$distributeState(LoaderState state, Object... eventData) {
        if (state == mcc$state) return;
        mcc$state = state;
        try {
            INSTANCE.modController.distributeStateMessage(state, eventData);
        } catch (Throwable e) {
            if (e instanceof VirtualMachineError fatal) throw fatal;
            if (e instanceof ThreadDeath death) throw death;
            org.slf4j.LoggerFactory.getLogger(LoadController.class).error("Legacy lifecycle hook failed at {}", state, e);
        }
    }

    public static void mcc$setState(LoaderState state) {
        mcc$state = state;
    }

    /**
     * Mods find an API through its package ({@code Package.getPackage(name).getAnnotation(API.class)}), which only exists
     * once a class of the package has loaded; the API's owner had usually loaded it by then in 1.7.10. Loading every
     * API package-info first makes the check independent of the order mods load in.
     */
    private static volatile boolean mcc$apiPackagesLoaded;
    /** The loader of the mods' classes (their API packages are found through it). */
    static volatile ClassLoader mcc$apiLoader;

    public static void mcc$loadApiPackages(ClassLoader loader) {
        if (mcc$apiPackagesLoaded) return;
        mcc$apiPackagesLoaded = true;
        mcc$apiLoader = loader;
        for (String pkg : Flags.LEGACY_API_PACKAGES.get("").split(",")) {
            if (pkg.isEmpty()) continue;
            try {
                Class.forName(pkg + ".package-info", false, loader);
            } catch (ClassNotFoundException | LinkageError ignored) {
                // a stripped or absent package-info: the API is checked by mod id only
            }
        }
    }

    public static boolean isModLoaded(String modname) {
        if (modname == null) return false;
        for (ModContainer c : MCC$CORE_CONTAINERS) if (modname.equals(c.getModId())) return true;
        String lower = modname.toLowerCase(Locale.ROOT);
        if (lower.equals("forge") || lower.equals("fml") || lower.equals("mcp") || lower.equals("minecraft")) return true;
        // a mod of the same name for another legacy version is not this one (its integration would crash on it)
        if (LegacyMods.onlyOtherVersions(modname, "1.12.2")) return false;
        if (LegacyMods.byLegacyId(modname) != null) return true;
        for (String present : Flags.PRESENT_LEGACY_MODS.get("").split(",")) {
            if (!present.isEmpty() && present.equalsIgnoreCase(modname)) return true;
        }
        // Legacy libraries replaced by a modern mod (LibraryBridges in the loader) count as loaded.
        for (String bridged : Flags.BRIDGED_MODS.get("").split(",")) {
            if (!bridged.isEmpty() && bridged.equalsIgnoreCase(modname)) return true;
        }
        // A modern mod of the same id is not the legacy one: legacy integrations call the legacy API (ChromatiCraft registered its
        // Forestry bee frame for ATM10's modern Forestry and failed on the missing forestry.api classes). Bridged APIs are above.
        return false;
    }

    public File getConfigDir() {
        return FMLPaths.CONFIGDIR.get().toFile();
    }

    public List<ModContainer> getModList() {
        return new ArrayList<>(getIndexedModList().values());
    }

    public List<ModContainer> getActiveModList() {
        return getModList();
    }

    private static final Map<String, ModContainer> PSEUDO = new java.util.concurrent.ConcurrentHashMap<>();

    private static ModContainer pseudo(String id) {
        return PSEUDO.computeIfAbsent(id, k -> {
            ModMetadata md = new ModMetadata();
            md.modId = k;
            md.name = k;
            md.version = switch (k) {
                case "Forge" -> "14.23.5.2860";
                case "FML" -> "8.0.99.99";
                case "mcp" -> "9.42";
                case "Minecraft" -> "1.12.2";
                default -> "1.0.0";
            };
            DummyModContainer c = new DummyModContainer(md);
            c.mcc$source = new java.io.File(k.equals("Minecraft") ? "minecraft.jar" : "minecraftforge-universal.jar");
            return c;
        });
    }

    /** Mod container -> the mod's instance (FML's registry of {@code @Mod} objects). */
    public com.google.common.collect.BiMap<ModContainer, Object> getModObjectList() {
        com.google.common.collect.BiMap<ModContainer, Object> map = com.google.common.collect.HashBiMap.create();
        for (ModContainer c : getModList()) {
            Object mod = c.getMod();
            if (mod != null && !map.containsValue(mod)) map.put(c, mod);
        }
        return map;
    }

    /** The indexed mod list: ids match the way {@link #isModLoaded} does (any case), so a mod that asks one then reads the other gets the container. */
    private static final class IdMap extends LinkedHashMap<String, ModContainer> {
        @Override
        public ModContainer get(Object key) {
            ModContainer c = super.get(key);
            if (c != null || !(key instanceof String s)) return c;
            for (var e : entrySet()) if (e.getKey().equalsIgnoreCase(s)) return e.getValue();
            return null;
        }

        @Override
        public boolean containsKey(Object key) {
            return get(key) != null;
        }
    }

    public Map<String, ModContainer> getIndexedModList() {
        Map<String, ModContainer> out = new IdMap();
        for (LegacyModRecord r : LegacyMods.ordered()) {
            if (r.platformData instanceof LegacyModContainer1122 c) out.put(r.legacyId, c);
        }
        for (ModContainer c : MCC$CORE_CONTAINERS) out.putIfAbsent(c.getModId(), c);
        // Forge itself and the libraries bridged to modern mods are "mods" too (mods read their versions).
        for (String id : new String[] {"Forge", "FML", "mcp", "Minecraft"}) out.computeIfAbsent(id, Loader::pseudo);
        for (String bridged : Flags.BRIDGED_MODS.get("").split(",")) {
            if (!bridged.isEmpty()) out.computeIfAbsent(bridged, Loader::pseudo);
        }
        // mods the pack declares present (isModLoaded says yes, so the indexed list must hold them too)
        // Building the map is frequent during coremod transformation. Avoid a full
        // case-insensitive scan of the growing map for every declared mod id.
        java.util.Set<String> presentIds = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        presentIds.addAll(out.keySet());
        for (String present : Flags.PRESENT_LEGACY_MODS.get("").split(",")) {
            if (!present.isEmpty() && presentIds.add(present)) out.put(present, pseudo(present));
        }
        return out;
    }

    private static final MinecraftDummyContainer MCC$MINECRAFT = new MinecraftDummyContainer(MC_VERSION);

    /** Minecraft's own mod container. */
    public MinecraftDummyContainer getMinecraftModContainer() {
        return MCC$MINECRAFT;
    }

    public ModContainer activeModContainer() {
        return LegacyModContainer1122.active();
    }

    /** Makes a container the one registrations are attributed to (null clears it); only the layer's own containers can be active. */
    public void setActiveModContainer(ModContainer container) {
        if (container == null) LegacyModContainer1122.setActive(null);
        else if (container instanceof LegacyModContainer1122 c) LegacyModContainer1122.setActive(c);
    }

    private static volatile ModClassLoader mcc$modClassLoader;

    /** The loader of mod classes: the game layer's, which holds every translated mod. */
    public ModClassLoader getModClassLoader() {
        ModClassLoader l = mcc$modClassLoader;
        if (l == null) {
            synchronized (Loader.class) {
                if (mcc$modClassLoader == null) mcc$modClassLoader = new ModClassLoader(Loader.class.getClassLoader());
                l = mcc$modClassLoader;
            }
        }
        return l;
    }

    public String getMCVersionString() {
        return "Minecraft " + MC_VERSION;
    }

    /** The FML version string the 1.12.2 crash report line shows. */
    public String getFMLVersionString() {
        return "8.0.99.99";
    }

    /**
     * The state of a mod. The layer runs every mod through the lifecycle together, so this is the loader's state mapped onto the mod
     * states (an unknown mod reads as unloaded).
     */
    public LoaderState.ModState getModState(ModContainer selectedMod) {
        if (selectedMod == null) return LoaderState.ModState.UNLOADED;
        return switch (mcc$state) {
            case NOINIT, LOADING -> LoaderState.ModState.UNLOADED;
            case CONSTRUCTING -> LoaderState.ModState.CONSTRUCTED;
            case PREINITIALIZATION -> LoaderState.ModState.PREINITIALIZED;
            case INITIALIZATION -> LoaderState.ModState.INITIALIZED;
            case POSTINITIALIZATION -> LoaderState.ModState.POSTINITIALIZED;
            case ERRORED -> LoaderState.ModState.ERRORED;
            default -> LoaderState.ModState.AVAILABLE;
        };
    }

    public String getMCPVersionString() {
        return "MCP 9.42";
    }

    public boolean hasReachedState(LoaderState state) {
        return mcc$state.ordinal() >= state.ordinal() && mcc$state != LoaderState.ERRORED;
    }

    public boolean isInState(LoaderState state) {
        return mcc$state == state;
    }

    public LoaderState getLoaderState() {
        return mcc$state;
    }

}
