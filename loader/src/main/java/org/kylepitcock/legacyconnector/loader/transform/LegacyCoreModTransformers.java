package org.kylepitcock.legacyconnector.loader.transform;

import org.kylepitcock.legacyconnector.loader.LoaderFlags;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.UnaryOperator;
import java.util.function.BiConsumer;
import org.kylepitcock.legacyconnector.loader.LegacyJar;
import org.kylepitcock.legacyconnector.loader.LegacyVersion;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The class transformers of legacy 1.7.10 coremods, applied to legacy mod classes before translation - as
 * LaunchWrapper did when it loaded them. Coremods routinely rewrite other mods' classes: CoFH's {@code @Strippable} and
 * AE2's {@code @Integration} remove interfaces of absent mods, OpenMods and EnderCore inject interfaces, and patcher
 * mods fix API mismatches between mods. Transformers aimed at Minecraft's own classes find nothing to do (Minecraft is
 * not present here; the shim replaces it).
 *
 * <p>Coremod plugins are loaded in an isolated class loader (a stand-in {@code LaunchClassLoader} over the legacy jars,
 * with a legacy-named LaunchWrapper/FML API from {@code coremod-api.jar}) and see the production environment: SRG
 * names, {@code runtimeDeobfuscationEnabled}. A plugin or transformer that fails is skipped and logged.</p>
 */
public final class LegacyCoreModTransformers {
    private static final Logger LOG = LoggerFactory.getLogger("Legacy Connector");
    private static final String API_RESOURCE = "legacyconnector/legacy/%s/coremod-api.jar";

    /** @param afterDeobf its plugin sorts after FML's deobfuscation (sorting index above 1000): it saw Minecraft's classes in SRG names */
    /** {@code mc}: the Minecraft version of the jar the transformer comes from (one class loader serves 1.6.4, 1.5.2 and 1.4.7 jars). */
    private record Transformer(String name, Object instance, boolean afterDeobf, String mc, Path owner) {}

    /** In-memory observations of actual transformer calls, not proof of cache contents or mixin application. */
    public record TransformEvidence(Path owner, Path targetOwner, String transformer, String className, String inputSha256,
                                    String outputSha256, Status status, String finalRawSha256) {
        public enum Status { CHANGED, UNCHANGED, FAILED }
    }
    public record TransformSite(Path owner, Path targetOwner, String transformer, String className) {}

    private final List<Transformer> transformers = new ArrayList<>();
    private final Set<String> exclusions;
    private final Method transform;
    private final Map<String, Integer> failures = new HashMap<>();
    private List<StagedMixinRegistrations.Request> mixinRequests = List.of();
    private boolean captureEvidence;
    private java.util.function.Predicate<TransformSite> evidenceFilter = site -> false;
    private boolean evidenceStarted;
    private final List<TransformEvidence> evidence = new ArrayList<>();

    /** Requests captured in the isolated staging loader; the host must apply them. */
    public List<StagedMixinRegistrations.Request> mixinRequests() { return mixinRequests; }
    public synchronized List<TransformEvidence> transformEvidence() { return List.copyOf(evidence); }
    /** Select sites before translation; absence of an observation is never proof of a successful transform. */
    public synchronized void observeOnly(java.util.function.Predicate<TransformSite> filter) {
        if (!captureEvidence) throw new IllegalStateException("coremod evidence requires staging");
        if (evidenceStarted) throw new IllegalStateException("evidence filter must be set before translation");
        evidenceFilter = java.util.Objects.requireNonNull(filter);
    }

    private LegacyCoreModTransformers(List<Transformer> transformers, Set<String> exclusions, Method transform) {
        this.transformers.addAll(transformers);
        this.exclusions = exclusions;
        this.transform = transform;
    }

    private final java.util.Map<String, byte[]> results = new java.util.HashMap<>();

    public boolean isEmpty() {
        return transformers.isEmpty();
    }

    /**
     * Launcher-provided libraries that legacy coremods may use. Scala 2.10 and 2.11 are not binary compatible;
     * only expose the family corresponding to this isolated loader's Forge API.
     */
    static boolean isCoremodLibrary(String fileName, LegacyVersion api) {
        if (fileName.startsWith("scala-")) {
            boolean scala210 = fileName.startsWith("scala-library-2.10") || fileName.startsWith("scala-reflect-2.10");
            return api == LegacyVersion.V1_6_4 ? scala210 : !scala210;
        }
        return fileName.startsWith("argo-") || fileName.startsWith("trove4j-") || fileName.startsWith("lzma-")
                || fileName.startsWith("akka-actor") || fileName.startsWith("config-")
                || fileName.startsWith("vecmath-") || fileName.startsWith("jakarta.activation-");
    }

    /** The coremod API flavour a version's plugins link against: 1.7.10's, or Forge 1.6.4's (java.util.logging, getLibraryRequestClass; also 1.5.2). */
    public static LegacyVersion apiFor(LegacyVersion version) {
        return version.numericIds() ? LegacyVersion.V1_6_4 : version == LegacyVersion.V1_12_2 ? LegacyVersion.V1_12_2 : LegacyVersion.V1_7_10;
    }

    /** Versions whose coremods run: the 1.7.10 family (1.4.7 to 1.7.10) and 1.12.2. */
    public static boolean supports(LegacyVersion version) {
        return version.family() == LegacyVersion.V1_7_10 || version == LegacyVersion.V1_12_2;
    }

    /** The FML package of an API flavour: {@code cpw.mods.fml} (to 1.7.10) or {@code net.minecraftforge.fml} (1.12.2). */
    private static String fmlPackage(LegacyVersion api) {
        return api == LegacyVersion.V1_12_2 ? "net.minecraftforge.fml" : "cpw.mods.fml";
    }

    /** The cache file name of an API flavour's nested jar. */
    public static String apiJarName(LegacyVersion api) {
        return api == LegacyVersion.V1_6_4 ? "coremod-api-1.6.4.jar" : api == LegacyVersion.V1_12_2 ? "coremod-api-1.12.2.jar" : "coremod-api.jar";
    }

    /**
     * The transformers of every coremod among {@code jars} whose version uses the {@code api} flavour (1.7.10, or 1.6.4 and 1.5.2 together); empty when
     * there are none or loading failed. Each flavour has its own isolated class loader.
     */
    public static LegacyCoreModTransformers load(List<LegacyJar> jars, Path cacheDir, Path gameDir, String side, Path runtimeJar, LegacyVersion api) {
        return load(jars, cacheDir, gameDir, side, runtimeJar, api, null, false);
    }

    /** The optional adapter receives actual plugin instances before sorting. Capturing requests is opt-in:
     * the caller must arrange host-side registration of every returned request. */
    public static LegacyCoreModTransformers load(List<LegacyJar> jars, Path cacheDir, Path gameDir, String side, Path runtimeJar, LegacyVersion api,
            BiConsumer<List<Object>, ClassLoader> earlyHook, boolean captureMixinRequests) {
        return load(jars, cacheDir, gameDir, side, runtimeJar, api, earlyHook, captureMixinRequests, name -> true);
    }

    /** Restrict mixin-call capture to explicitly selected original coremod classes. */
    public static LegacyCoreModTransformers load(List<LegacyJar> jars, Path cacheDir, Path gameDir, String side, Path runtimeJar, LegacyVersion api,
            BiConsumer<List<Object>, ClassLoader> earlyHook, boolean captureMixinRequests, java.util.function.Predicate<String> captureClass) {
        return load(jars, cacheDir, gameDir, side, runtimeJar, api, earlyHook, captureMixinRequests, captureClass, null);
    }

    /** The optional callback runs after a plugin's own injectData completes in the original loader. */
    public static LegacyCoreModTransformers load(List<LegacyJar> jars, Path cacheDir, Path gameDir, String side, Path runtimeJar, LegacyVersion api,
            BiConsumer<List<Object>, ClassLoader> earlyHook, boolean captureMixinRequests, java.util.function.Predicate<String> captureClass,
            java.util.function.BiFunction<Object, ClassLoader, List<String>> completedHook) {
        return load(jars, cacheDir, gameDir, side, runtimeJar, api, earlyHook, captureMixinRequests, captureClass, completedHook, null);
    }

    /** The selected bundled library paths are those actually admitted for this launch; null is for standalone probes. */
    public static LegacyCoreModTransformers load(List<LegacyJar> jars, Path cacheDir, Path gameDir, String side, Path runtimeJar, LegacyVersion api,
            BiConsumer<List<Object>, ClassLoader> earlyHook, boolean captureMixinRequests, java.util.function.Predicate<String> captureClass,
            java.util.function.BiFunction<Object, ClassLoader, List<String>> completedHook, Set<Path> selectedLibraries) {
        java.util.Objects.requireNonNull(captureClass);
        List<StagedMixinRegistrations.Request> requests = new ArrayList<>();
        List<LegacyJar> legacy = jars.stream().filter(j -> supports(j.version) && apiFor(j.version) == api).toList();
        List<LegacyJar> coremods = legacy.stream().filter(j -> j.coreModClass != null && !j.coreModClass.isBlank()).toList();
        if (coremods.isEmpty()) return empty();
        try {
            Path apiJar = cacheDir.resolve(apiJarName(api));
            String apiResource = API_RESOURCE.formatted(api.id());
            try (InputStream in = LegacyCoreModTransformers.class.getClassLoader().getResourceAsStream(apiResource)) {
                if (in == null) {
                    LOG.warn("Legacy Connector: {} is missing; legacy coremod transformers are not applied", apiResource);
                    return empty();
                }
                Files.copy(in, apiJar, StandardCopyOption.REPLACE_EXISTING);
            }
            System.setProperty("java.awt.headless", "true");
            if (side != null) LoaderFlags.SIDE.set(side);
            ClassLoader parent = LegacyCoreModTransformers.class.getClassLoader();
            URLClassLoader apiLoader = new URLClassLoader("legacyconnector-coremod-api", new URL[] {apiJar.toUri().toURL()}, parent);
            Path runtimeClasses = runtimeJar != null ? runtimeJar
                    : LoaderFlags.RUNTIME_CLASSES.get() != null ? Path.of(LoaderFlags.RUNTIME_CLASSES.get()) : null;
            ClassLoader fml = runtimeClasses == null ? apiLoader : new ShimLoader(runtimeClasses, apiLoader, api);
            List<URL> urls = new ArrayList<>();
            for (LegacyJar j : legacy) urls.add(j.path.toUri().toURL());
            // Only admit selected files in a game launch: stale libraries in the cache need not
            // have been chosen by BundledLibraries for the current mod set.
            if (selectedLibraries != null) {
                for (Path lib : selectedLibraries.stream().sorted().toList())
                    if (isCoremodLibrary(lib.getFileName().toString(), api) && Files.isRegularFile(lib)) urls.add(lib.toUri().toURL());
            } else {
                try (var dirs = Files.list(cacheDir)) {
                    for (Path dir : dirs.filter(d -> Files.isDirectory(d) && d.getFileName().toString().startsWith("libs-")).toList()) {
                        try (var libs = Files.list(dir)) {
                            for (Path lib : libs.filter(f -> isCoremodLibrary(f.getFileName().toString(), api) && f.toString().endsWith(".jar")).toList()) urls.add(lib.toUri().toURL());
                        }
                    }
                }
            }
            Class<?> lclClass = apiLoader.loadClass("net.minecraft.launchwrapper.LaunchClassLoader");
            LegacyVersion renameVersion = api == LegacyVersion.V1_6_4 ? coremods.get(0).version : null;
            lclClass.getField("mcc$definer").set(null, (UnaryOperator<byte[]>) b -> {
                byte[] transformed = CoremodPresenceProbe.rewrite(forwardRenames(modernizeApi(b), renameVersion));
                return captureMixinRequests && captureClass.test(new ClassReader(transformed).getClassName())
                        ? StagedMixinRegistrations.redirect(transformed) : transformed;
            });
            Class<?> lclImpl = api == LegacyVersion.V1_6_4 ? apiLoader.loadClass("cpw.mods.fml.relauncher.RelaunchClassLoader") : lclClass;
            URLClassLoader lcl = (URLClassLoader) lclImpl.getConstructor(URL[].class, ClassLoader.class)
                    .newInstance(urls.toArray(URL[]::new), fml);
            lclClass.getMethod("mcc$setKnownParentClass", java.util.function.Predicate.class).invoke(lcl,
                    (java.util.function.Predicate<String>) name -> fml instanceof ShimLoader shim && shim.canProbe(name));
            // Forge 1.12 plugins bootstrap SpongePowered Mixin (MixinBooter and mixin-only coremods): their copy lives in the isolated loader, the game's own is not theirs to drive
            if (api == LegacyVersion.V1_12_2) lclClass.getMethod("mcc$isolate", String.class).invoke(lcl, "org.spongepowered.");
            openLegacyReflectionPackages(lcl);
            Class<?> launch = apiLoader.loadClass("net.minecraft.launchwrapper.Launch");
            launch.getField("classLoader").set(null, lcl);
            String fmlPkg = fmlPackage(api);
            apiLoader.loadClass(fmlPkg + ".relauncher.FMLLaunchHandler").getMethod("mcc$setClassLoader", Object.class).invoke(null, lcl);
            apiLoader.loadClass(fmlPkg + ".relauncher.FMLInjectionData").getField("mcVersion").set(null, coremods.get(0).version.id());
            launch.getField("minecraftHome").set(null, gameDir.toFile());
            @SuppressWarnings("unchecked")
            Map<String, Object> blackboard = (Map<String, Object>) launch.getField("blackboard").get(null);
            blackboard.put("fml.deobfuscatedEnvironment", Boolean.FALSE);
            // LaunchWrapper's own entries: plugins read (and add to) the tweaker lists without a null check
            blackboard.putIfAbsent("TweakClasses", new java.util.ArrayList<String>());
            blackboard.putIfAbsent("Tweaks", new java.util.ArrayList<Object>());
            blackboard.putIfAbsent("ArgumentList", new java.util.ArrayList<String>());

            Class<?> pluginType = apiLoader.loadClass(fmlPkg + ".relauncher.IFMLLoadingPlugin");
            Class<? extends java.lang.annotation.Annotation> sortingIndex = annotation(apiLoader, fmlPkg, "SortingIndex");
            Class<? extends java.lang.annotation.Annotation> exclusionsAnn = annotation(apiLoader, fmlPkg, "TransformerExclusions");
            @SuppressWarnings("unchecked")
            Set<String> exclusions = (Set<String>) lclClass.getMethod("mcc$transformerExclusions").invoke(lcl);
            Method addExclusion = lclClass.getMethod("addTransformerExclusion", String.class);
            Method bootstrapTarget = lclClass.getMethod("mcc$bootstrapTarget", String.class);
            Method bootstrapAdd = lclClass.getMethod("mcc$addBootstrapTransformer", apiLoader.loadClass("net.minecraft.launchwrapper.IClassTransformer"));
            Method bootstrapBegin = lclClass.getMethod("mcc$beginBootstrap", java.util.concurrent.atomic.AtomicBoolean.class);
            Method bootstrapEnd = lclClass.getMethod("mcc$endBootstrap");
            Method bootstrapCancel = lclClass.getMethod("mcc$cancelBootstrap", java.util.concurrent.atomic.AtomicBoolean.class);
            Method bootstrapBusy = lclClass.getMethod("mcc$busyBootstrapTransformers");

            List<String> coremodNames = coremods.stream().map(j -> j.coreModClass.trim()).toList();
            Class<?> transformerType = apiLoader.loadClass("net.minecraft.launchwrapper.IClassTransformer");
            Method transform = transformerType.getMethod("transform", String.class, String.class, byte[].class);
            // As FML: every plugin is constructed first (in discovery order); then, by sorting index, each one's
            // transformers are created and its injectData runs (plugins check each other's state there).
            List<Plugin> plugins = new ArrayList<>();
            for (LegacyJar jar : coremods) {
                String pluginClass = jar.coreModClass.trim();
                Plugin p = timed(pluginClass, jar, lcl, () -> {
                    addExclusion.invoke(lcl, pluginClass);
                    Class<?> cls = Class.forName(pluginClass, true, lcl);
                    if (!pluginType.isAssignableFrom(cls)) return null;
                    var ex = cls.getAnnotation(exclusionsAnn);
                    if (ex != null) for (String e : (String[]) exclusionsAnn.getMethod("value").invoke(ex)) if (!e.isEmpty()) addExclusion.invoke(lcl, e);
                    var si = cls.getAnnotation(sortingIndex);
                    int index = si == null ? 0 : (Integer) sortingIndex.getMethod("value").invoke(si);
                    return new Plugin(jar, index, cls.getDeclaredConstructor().newInstance());
                });
                if (p != null) plugins.add(p);
                // A plugin may add other plugins to FML's CoreModManager.loadPlugins while it is constructed (CodeChickenCore's deobfuscation plugin): they join the set
                if (p != null) drainInjectedPlugins(apiLoader, fmlPkg, jar, plugins, pluginType);
            }
            if (earlyHook != null) {
                try {
                    earlyHook.accept(plugins.stream().map(Plugin::instance).toList(), lcl);
                } catch (Throwable e) {
                    LOG.warn("Legacy Connector: coremod early staging hook failed: {}", rootChain(e));
                }
            }
            plugins.sort(Comparator.comparingInt(Plugin::index));
            record Loaded(String jar, List<Transformer> transformers) {}
            List<Loaded> loaded = new ArrayList<>();
            for (Plugin p : plugins) {
                LegacyJar jar = p.jar();
                var bootstrapPermit = new java.util.concurrent.atomic.AtomicBoolean(true);
                List<StagedMixinRegistrations.Request> pluginRequests = new ArrayList<>();
                Loaded l = timed(jar.coreModClass.trim(), jar, lcl, () -> {
                    bootstrapBegin.invoke(lcl, bootstrapPermit);
                    if (captureMixinRequests) StagedMixinRegistrations.begin(jar.path, pluginRequests);
                    try {
                    String[] names;
                    // Some plugins use a class literal in this callback, defining their next
                    // transformer before they return its name. Earlier transformers must see it.
                    bootstrapTarget.invoke(lcl, "*");
                    try { names = (String[]) pluginType.getMethod("getASMTransformerClass").invoke(p.instance()); }
                    finally { bootstrapTarget.invoke(lcl, (Object) null); }
                    List<Transformer> created = new ArrayList<>();
                    if (names != null) for (String name : names) {
                        if (name == null || name.isBlank()) continue;
                        try {
                            String transformerName = name.trim();
                            Object instance;
                            bootstrapTarget.invoke(lcl, transformerName);
                            try { instance = Class.forName(transformerName, true, lcl).getDeclaredConstructor().newInstance(); }
                            finally { bootstrapTarget.invoke(lcl, (Object) null); }
                            if (transformerType.isInstance(instance)) {
                                created.add(new Transformer(transformerName, instance, p.index() > 1000, jar.version.id(), jar.path));
                                bootstrapAdd.invoke(lcl, instance);
                            }
                        } catch (Throwable e) {
                            LOG.warn("Legacy Connector: class transformer {} of {} could not be created and is skipped: {}", name, jar.fileName(), rootChain(e));
                        }
                    }
                    if (api == LegacyVersion.V1_12_2) {
                        Class<?> manager = apiLoader.loadClass(fmlPkg + ".relauncher.CoreModManager");
                        manager.getMethod("mcc$recordTransformers", pluginType, java.io.File.class, List.class)
                                .invoke(null, p.instance(), jar.path.toFile(), created.stream().map(Transformer::name).toList());
                    }
                    Map<String, Object> data = new HashMap<>();
                    data.put("mcLocation", gameDir.toFile());
                    data.put("coremodList", coremodNames);
                    data.put("runtimeDeobfuscationEnabled", Boolean.TRUE);
                    data.put("coremodLocation", jar.path.toFile());
                    data.put("classLoader", lcl);   // FML 1.5.2 handed the RelaunchClassLoader to the plugin (CodeChickenCore keeps it)
                    pluginType.getMethod("injectData", Map.class).invoke(p.instance(), data);
                    if (completedHook != null) {
                        for (String config : completedHook.apply(p.instance(), lcl)) {
                            if (config == null || config.isBlank()) throw new IllegalStateException("empty completed coremod configuration");
                            pluginRequests.add(new StagedMixinRegistrations.Request(jar.path, config));
                        }
                    }
                    // FML constructed the plugin's mod container before any class was transformed; transformers rely on
                    // what its constructor sets up (loggers, shared state).
                    try {
                        String containerClass = (String) pluginType.getMethod("getModContainerClass").invoke(p.instance());
                        if (containerClass != null && !containerClass.isBlank()) {
                            Class.forName(containerClass.trim(), true, lcl).getDeclaredConstructor().newInstance();
                        }
                    } catch (Throwable e) {
                        LOG.warn("Legacy Connector: mod container of {} could not be created: {}", jar.fileName(), cause(e).toString());
                    }
                    return new Loaded(jar.fileName(), created);
                    } finally {
                        if (captureMixinRequests) StagedMixinRegistrations.end();
                        bootstrapEnd.invoke(lcl);
                    }
                });
                if (l != null) {
                    loaded.add(l);
                    requests.addAll(pluginRequests);
                    for (Transformer transformer : l.transformers()) bootstrapAdd.invoke(lcl, transformer.instance());
                } else bootstrapCancel.invoke(lcl, bootstrapPermit);
            }
            // This bootstrap reproduces the 1.7.10 AE2 rv3 integration transformer's
            // pre-init config, not the unrelated 1.12.2 AE2 coremod API.
            if (api == LegacyVersion.V1_7_10) Ae2CoremodConfig.prepare(lcl, gameDir);
            @SuppressWarnings("unchecked")
            Set<Object> busyBootstrap = (Set<Object>) bootstrapBusy.invoke(lcl);
            List<Transformer> out = new ArrayList<>();
            Map<String, String> owners = new LinkedHashMap<>();
            for (Loaded l : loaded) {
                for (Transformer tr : l.transformers()) {
                    if (busyBootstrap.contains(tr.instance())) {
                        LOG.warn("Legacy Connector: transformer {} is still preparing a timed-out coremod and is skipped", tr.name());
                        continue;
                    }
                    out.add(tr);
                    owners.put(tr.name(), l.jar());
                }
            }
            // Transformers a mod registers itself ({@code Launch.classLoader.registerTransformer(X.class.getName())} in a static initialiser, which FML 1.5
            // ran while loading the mod's classes: Immibis Core's trait injection). The initialiser itself touches the game (it cannot run here), so
            // its constant parts are replayed: the registered transformer classes, and the constant pairs it puts into static maps.
            try {
                for (LegacyJar jar : coremods) {
                    for (StaticRegistration reg : staticTransformerRegistrations(jar.path)) {
                        timed(reg.holder(), jar, lcl, () -> {
                            for (String[] put : reg.puts()) {
                                try {
                                    @SuppressWarnings("unchecked")
                                    Map<Object, Object> map = (Map<Object, Object>) Class.forName(put[0], true, lcl).getField(put[1]).get(null);
                                    map.put(Class.forName(put[2], true, lcl), Class.forName(put[3], true, lcl));
                                } catch (Throwable e) {
                                    LOG.warn("Legacy Connector: {} of {}: a registration of the static initialiser could not be replayed: {}", reg.holder(), jar.fileName(), rootChain(e));
                                }
                            }
                            for (String name : reg.transformers()) {
                                try {
                                    Object instance = Class.forName(name, true, lcl).getDeclaredConstructor().newInstance();
                                    if (transformerType.isInstance(instance) && out.stream().noneMatch(o -> o.name().equals(name))) {
                                        out.add(new Transformer(name, instance, false, jar.version.id(), jar.path));
                                        owners.put(name, jar.fileName());
                                    }
                                } catch (Throwable e) {
                                    LOG.warn("Legacy Connector: class transformer {} registered by {} could not be created and is skipped: {}", name, reg.holder(), rootChain(e));
                                }
                            }
                            return null;
                        });
                    }
                }
            } catch (Throwable e) {
                LOG.warn("Legacy Connector: transformers registered by mod classes could not be collected: {}", rootChain(e));
            }
            if (!out.isEmpty()) LOG.info("Legacy Connector: applying {} legacy coremod class transformer(s): {}", out.size(), owners);
            LegacyCoreModTransformers result = new LegacyCoreModTransformers(out, exclusions, transform);
            result.mixinRequests = List.copyOf(requests);
            result.captureEvidence = captureMixinRequests;
            return result;
        } catch (Throwable e) {
            LOG.warn("Legacy Connector: legacy coremod transformers are not applied", e);
            return empty();
        }
    }

    private record Plugin(LegacyJar jar, int index, Object instance) {}

    /** Moves the wrappers plugins added to {@code CoreModManager.loadPlugins} into the plugin list (each counts as belonging to the jar that added it). */
    private static void drainInjectedPlugins(ClassLoader apiLoader, String fmlPkg, LegacyJar jar, List<Plugin> plugins, Class<?> pluginType) {
        try {
            Class<?> manager = apiLoader.loadClass(fmlPkg + ".relauncher.CoreModManager");
            java.lang.reflect.Field field = manager.getDeclaredField("loadPlugins");
            field.setAccessible(true);
            List<?> list = (List<?>) field.get(null);
            if (list == null || list.isEmpty()) return;
            for (Object wrapper : new ArrayList<>(list)) {
                Class<?> wc = wrapper.getClass();
                Object instance = wc.getField("coreModInstance").get(wrapper);
                int index = wc.getField("sortIndex").getInt(wrapper);
                if (instance != null && instance.getClass().getClassLoader() != apiLoader && pluginType.isInstance(instance) && plugins.stream().noneMatch(o -> o.instance() == instance)) {
                    plugins.add(new Plugin(jar, index, instance));
                }
            }
            list.removeIf(w -> {
                try {
                    return w.getClass().getField("coreModInstance").get(w).getClass().getClassLoader() != apiLoader;
                } catch (ReflectiveOperationException e) {
                    return false;
                }
            });
        } catch (ClassNotFoundException | NoSuchFieldException e) {
            // this API flavour has no plugin list
        } catch (Throwable e) {
            LOG.warn("Legacy Connector: plugins added by {} to the coremod manager could not be taken over: {}", jar.fileName(), rootChain(e));
        }
    }

    /** What a static initialiser registers: transformer classes and constant (map field, key class, value class) puts. */
    private record StaticRegistration(String holder, List<String> transformers, List<String[]> puts) {}

    /** The classes of a jar whose static initialiser calls {@code registerTransformer} on a class loader (mods that install their own transformers). */
    private static List<StaticRegistration> staticTransformerRegistrations(Path jar) {
        List<StaticRegistration> found = new ArrayList<>();
        try (var zip = new java.util.zip.ZipFile(jar.toFile())) {
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                var e = entries.nextElement();
                if (!e.getName().endsWith(".class") || e.getSize() > 400_000) continue;
                byte[] bytes;
                try (InputStream in = zip.getInputStream(e)) {
                    bytes = in.readAllBytes();
                }
                if (indexOf(bytes, "registerTransformer".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1)) < 0) continue;
                var node = new org.objectweb.asm.tree.ClassNode();
                new ClassReader(bytes).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                for (var m : node.methods) {
                    if (!m.name.equals("<clinit>")) continue;
                    List<String> transformers = new ArrayList<>();
                    List<String[]> puts = new ArrayList<>();
                    var insns = m.instructions.toArray();
                    for (int i = 0; i < insns.length; i++) {
                        if (!(insns[i] instanceof org.objectweb.asm.tree.MethodInsnNode mi)) continue;
                        if (mi.name.equals("registerTransformer") && mi.owner.endsWith("ClassLoader")) {
                            // ... ldc X.class; invokevirtual Class.getName; invokevirtual registerTransformer  (or ldc "x.Y")
                            for (int k = i - 1; k >= Math.max(0, i - 4); k--) {
                                if (insns[k] instanceof org.objectweb.asm.tree.LdcInsnNode l) {
                                    if (l.cst instanceof org.objectweb.asm.Type t) transformers.add(t.getClassName());
                                    else if (l.cst instanceof String str) transformers.add(str);
                                    break;
                                }
                            }
                        } else if (mi.name.equals("put") && mi.owner.equals("java/util/Map") && i >= 3
                                && insns[i - 3] instanceof org.objectweb.asm.tree.FieldInsnNode f && f.getOpcode() == org.objectweb.asm.Opcodes.GETSTATIC
                                && insns[i - 2] instanceof org.objectweb.asm.tree.LdcInsnNode k1 && k1.cst instanceof org.objectweb.asm.Type kt
                                && insns[i - 1] instanceof org.objectweb.asm.tree.LdcInsnNode v1 && v1.cst instanceof org.objectweb.asm.Type vt) {
                            puts.add(new String[] {f.owner.replace('/', '.'), f.name, kt.getClassName(), vt.getClassName()});
                        }
                    }
                    if (!transformers.isEmpty()) found.add(new StaticRegistration(node.name.replace('/', '.'), transformers, puts));
                }
            }
        } catch (java.io.IOException | RuntimeException ex) {
            LOG.debug("Legacy Connector: {} could not be scanned for transformer registrations: {}", jar.getFileName(), ex.toString());
        }
        return found;
    }

    private static int indexOf(byte[] data, byte[] needle) {
        outer:
        for (int i = 0; i + needle.length <= data.length; i++) {
            for (int j = 0; j < needle.length; j++) if (data[i + j] != needle[j]) continue outer;
            return i;
        }
        return -1;
    }

    /** Coremods use Java 8 reflection on ClassLoader and MethodHandles.Lookup during early configuration. */
    private static void openLegacyReflectionPackages(ClassLoader lcl) {
        try {
            java.lang.reflect.Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            sun.misc.Unsafe unsafe = (sun.misc.Unsafe) f.get(null);
            java.lang.reflect.Field implField = java.lang.invoke.MethodHandles.Lookup.class.getDeclaredField("IMPL_LOOKUP");
            var impl = (java.lang.invoke.MethodHandles.Lookup) unsafe.getObject(unsafe.staticFieldBase(implField), unsafe.staticFieldOffset(implField));
            var addOpens = impl.findVirtual(Module.class, "implAddOpens", java.lang.invoke.MethodType.methodType(void.class, String.class, Module.class));
            addOpens.invoke(Object.class.getModule(), "java.lang", lcl.getUnnamedModule());
            addOpens.invoke(Object.class.getModule(), "java.lang.invoke", lcl.getUnnamedModule());
        } catch (Throwable t) {
            LOG.debug("Legacy Connector: could not open legacy reflection packages to the coremod class loader: {}", t.toString());
        }
    }

    private interface Step<T> {
        T run() throws Throwable;
    }

    /** Runs one step of a plugin on its own thread (plugins may block on network or UI), with a time limit. */
    private static <T> T timed(String plugin, LegacyJar jar, ClassLoader context, Step<T> step) throws InterruptedException {
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Throwable> error = new AtomicReference<>();
        Thread t = new Thread(() -> {
            try {
                result.set(step.run());
            } catch (Throwable e) {
                error.set(cause(e));
            }
        }, "Legacy Connector coremod " + plugin);
        t.setDaemon(true);
        t.setContextClassLoader(context);
        t.start();
        t.join(30_000);
        if (t.isAlive()) LOG.warn("Legacy Connector: coremod plugin {} of {} did not finish in 30 s; its transformers are not applied", plugin, jar.fileName());
        else if (error.get() != null) LOG.warn("Legacy Connector: coremod plugin {} of {} failed; its transformers are not applied: {}", plugin, jar.fileName(), rootChain(error.get()));
        return t.isAlive() ? null : result.get();
    }

    /** The exception with its cause chain, one line (a class that failed in a static initialiser hides the reason in a cause). */
    private static String rootChain(Throwable e) {
        StringBuilder sb = new StringBuilder();
        for (Throwable t = cause(e); t != null && sb.length() < 600; t = t.getCause() == t ? null : t.getCause()) {
            if (sb.length() > 0) sb.append(" <- ");
            sb.append(t);
            StackTraceElement[] st = t.getStackTrace();
            if (st.length > 0) sb.append(" at ").append(st[0]);
        }
        return sb.toString();
    }

    private static Throwable cause(Throwable e) {
        return e instanceof java.lang.reflect.InvocationTargetException ite && ite.getCause() != null ? ite.getCause() : e;
    }

    private static LegacyCoreModTransformers empty() {
        return new LegacyCoreModTransformers(List.of(), Set.of(), null);
    }

    @SuppressWarnings("unchecked")
    private static Class<? extends java.lang.annotation.Annotation> annotation(ClassLoader loader, String fmlPkg, String name) throws ClassNotFoundException {
        return (Class<? extends java.lang.annotation.Annotation>) loader.loadClass(fmlPkg + ".relauncher.IFMLLoadingPlugin$" + name);
    }

    /** Runs every transformer over one legacy class (internal name), in plugin order; failures leave the input. */
    public synchronized byte[] apply(String internalName, byte[] bytes) {
        return apply(null, internalName, bytes);
    }

    /** The target owner must be supplied by the translation caller when evidence is used for admission. */
    public synchronized byte[] apply(Path targetOwner, String internalName, byte[] bytes) {
        evidenceStarted = true;
        if (transformers.isEmpty()) return bytes;
        String name = internalName.replace('/', '.');
        for (String e : exclusions) if (name.startsWith(e)) return bytes;
        // A jar is read more than once (a scan for the hierarchy, then the translation) and FML ran each transformer once
        // per class: some remember what they patched (Binnie Patcher) and leave the second copy untouched. The first result
        // is therefore reused for the same input.
        boolean observe = captureEvidence && transformers.stream().anyMatch(t -> evidenceFilter.test(new TransformSite(t.owner, targetOwner, t.name, name)));
        String key = name + ':' + (observe ? String.valueOf(targetOwner) + ':' + sha256(bytes) : bytes.length + ":" + java.util.Arrays.hashCode(bytes));
        byte[] remembered = results.get(key);
        if (remembered != null) return remembered;
        byte[] current = bytes;
        int evidenceStart = evidence.size();
        for (Transformer t : transformers) {
            boolean track = observe && evidenceFilter.test(new TransformSite(t.owner, targetOwner, t.name, name));
            byte[] before = track ? current.clone() : null;
            try {
                byte[] next = (byte[]) transform.invoke(t.instance, name, name, current);
                if (next != null && next != current) current = recomputeMaxs(next);
                if (track) evidence.add(new TransformEvidence(t.owner, targetOwner, t.name, name, sha256(before), sha256(current),
                        java.util.Arrays.equals(before, current) ? TransformEvidence.Status.UNCHANGED : TransformEvidence.Status.CHANGED, null));
            } catch (Throwable e) {
                if (track) {
                    current = before;
                    evidence.add(new TransformEvidence(t.owner, targetOwner, t.name, name, sha256(before), null, TransformEvidence.Status.FAILED, null));
                }
                Throwable cause = e instanceof java.lang.reflect.InvocationTargetException ite && ite.getCause() != null ? ite.getCause() : e;
                int n = failures.merge(t.name, 1, Integer::sum);
                if (n <= 3) LOG.warn("Legacy Connector: class transformer {} failed on {} (class left as it was): {}", t.name, name, cause.toString());
                if (n == 1) LOG.debug("Legacy Connector: class transformer {} failure detail", t.name, cause);
            }
        }
        if (evidence.size() != evidenceStart) {
            String finalRawHash = sha256(current);
            for (int i = evidenceStart; i < evidence.size(); i++) {
                var e = evidence.get(i);
                evidence.set(i, new TransformEvidence(e.owner(), e.targetOwner(), e.transformer(), e.className(),
                        e.inputSha256(), e.outputSha256(), e.status(), finalRawHash));
            }
        }
        if (current != bytes) results.put(key, current);
        return current;
    }

    private static String sha256(byte[] bytes) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    /** What one transformer made of a Minecraft class it was shown. */
    public interface VanillaResult {
        void accept(String transformer, byte[] transformed);
    }

    /**
     * Shows one of Minecraft's own classes to every transformer separately, as LaunchWrapper did ({@code name} is the name in the jar, {@code transformedName}
     * the deobfuscated one), and reports each transformer that changed it. Nothing is kept: the game's classes are not present at run time, so this only tells
     * which hooks a coremod puts where (see {@code CoremodHookDiscovery}).
     *
     * @param afterDeobf which transformers: those sorted after FML's deobfuscation, or those before it
     * @param mc the Minecraft version the class is from: only the transformers of that version's jars see it
     */
    public synchronized void applyToVanilla(String name, String transformedName, byte[] bytes, boolean afterDeobf, String mc, VanillaResult out) {
        for (Transformer t : transformers) {
            if (t.afterDeobf != afterDeobf || !t.mc.equals(mc)) continue;
            try {
                byte[] next = (byte[]) transform.invoke(t.instance, name, transformedName, bytes.clone());
                if (next != null && !java.util.Arrays.equals(next, bytes)) out.accept(t.name, next);
            } catch (Throwable e) {
                Throwable cause = cause(e);
                int n = failures.merge(t.name + "#vanilla", 1, Integer::sum);
                if (n <= 3) LOG.debug("Legacy Connector: class transformer {} failed on Minecraft's {}: {}", t.name, transformedName, cause.toString());
            }
        }
    }

    /**
     * Legacy FML/Forge classes beyond the launch API, served from Legacy Connector's own shim with the relocation undone
     * ({@code legacyconnector/v1_7_10/cpw/mods/fml/common/DummyModContainer} as {@code cpw/mods/fml/common/DummyModContainer}).
     * Coremod plugins extend and call these (mod containers, versioning, events). Parts that reach into the running game
     * cannot link here and fail only if used.
     */
    private static final class ShimLoader extends ClassLoader {
        private static final String PREFIX = LegacyVersion.V1_7_10.shimPrefix();
        private final LegacyVersion hierarchy;
        /** The API flavour's own version when it is not the hierarchy's (1.6.4: classes of Forge 1.6 the 1.7.10 data lacks, e.g. IChatListener). */
        private final LegacyVersion ownHierarchy;
        /** Shim roots tried in order: the 1.6.4 API (ITickHandler, TickType...) lives in its own root over the 1.7.10 one. */
        private final List<String> prefixes;
        private final java.util.zip.ZipFile jar;
        private final Path dir;

        /** @param runtime the runtime jar, or (development) its classes directory */
        ShimLoader(Path runtime, ClassLoader parent, LegacyVersion api) throws java.io.IOException {
            super("legacyconnector-coremod-shim", parent);
            this.prefixes = api == LegacyVersion.V1_6_4 ? List.of(LegacyVersion.V1_6_4.shimPrefix(), PREFIX)
                    : api == LegacyVersion.V1_12_2 ? List.of(LegacyVersion.V1_12_2.shimPrefix()) : List.of(PREFIX);
            this.hierarchy = api == LegacyVersion.V1_12_2 ? LegacyVersion.V1_12_2 : LegacyVersion.V1_7_10;
            this.ownHierarchy = api == LegacyVersion.V1_6_4 ? LegacyVersion.V1_6_4 : null;
            this.dir = Files.isDirectory(runtime) ? runtime : null;
            this.jar = dir == null ? new java.util.zip.ZipFile(runtime.toFile()) : null;
        }

        private byte[] read(String entry) throws java.io.IOException {
            if (dir != null) {
                Path p = dir.resolve(entry);
                return Files.exists(p) ? Files.readAllBytes(p) : null;
            }
            var e = jar.getEntry(entry);
            if (e == null) return null;
            try (InputStream in = jar.getInputStream(e)) {
                return in.readAllBytes();
            }
        }

        /** Verify a class exists without defining it or exposing the host's Minecraft classes. */
        boolean canProbe(String name) {
            String internal = name.replace('.', '/');
            // The parent's real shared libraries are part of the launch classpath; only
            // legacy platform names must avoid accidentally probing the modern host.
            if (!LegacyVersion.isRelocatedRoot(internal) || name.startsWith("net.minecraft.launchwrapper.")) {
                if (getParent().getResource(internal + ".class") != null) return true;
                // In the module layer ASM classes can be loadable while their class files
                // are hidden from the launch loader's parent resource lookup. This is the
                // same trusted library the coremod staging pipeline already links against.
                if (name.startsWith("org.objectweb.asm.")) {
                    try {
                        Class.forName(name, false, org.objectweb.asm.ClassReader.class.getClassLoader());
                        return true;
                    } catch (ClassNotFoundException | LinkageError ignored) {
                        return false;
                    }
                }
                return false;
            }
            try {
                for (String prefix : prefixes) {
                    String entry = prefix + internal + ".class";
                    if (dir != null ? Files.isRegularFile(dir.resolve(entry)) : jar.getEntry(entry) != null) return true;
                }
            } catch (RuntimeException ignored) { return false; }
            return org.kylepitcock.legacyconnector.loader.synth.LegacyHierarchyData.forVersion(hierarchy).get(internal) != null
                    || ownHierarchy != null && org.kylepitcock.legacyconnector.loader.synth.LegacyHierarchyData.forVersion(ownHierarchy).get(internal) != null;
        }

        @Override
        protected Class<?> findClass(String name) throws ClassNotFoundException {
            String internal = name.replace('.', '/');
            byte[] bytes = null;
            try {
                if (ownHierarchy != null && internal.startsWith("facade/")) {
                    bytes = read(prefixes.get(0) + internal + ".class"); // the forward layer's facades (addFacadeMethods)
                } else if (LegacyVersion.isRelocatedRoot(internal)) {
                    for (String prefix : prefixes) {
                        bytes = read(prefix + internal + ".class");
                        if (bytes != null) break;
                    }
                } else {
                    bytes = read(internal + ".class");
                }
            } catch (java.io.IOException ex) {
                throw new ClassNotFoundException(name, ex);
            }
            if (bytes == null) {
                // A vanilla class the shim has no hand-written version of: coremods still name it (ClassWriter's
                // frame computation asks for common superclasses), so serve an empty class with its real supertypes.
                var entryData = org.kylepitcock.legacyconnector.loader.synth.LegacyHierarchyData.forVersion(hierarchy).get(internal);
                if (entryData == null && ownHierarchy != null) entryData = org.kylepitcock.legacyconnector.loader.synth.LegacyHierarchyData.forVersion(ownHierarchy).get(internal);
                if (entryData == null) {
                    // A Minecraft class of the mod's own version (1.5.2 names such as net.minecraft.network.packet.Packet are not in the 1.7.10
                    // data): mod classes whose static initialisers install transformers (Immibis Core) only name it in signatures, and the verifier
                    // accepts any value for an interface type, so an empty interface lets them link.
                    if (!internal.startsWith("net/minecraft/")) throw new ClassNotFoundException(name);
                    ClassWriter stub = new ClassWriter(0);
                    stub.visit(org.objectweb.asm.Opcodes.V17, org.objectweb.asm.Opcodes.ACC_PUBLIC | org.objectweb.asm.Opcodes.ACC_INTERFACE
                            | org.objectweb.asm.Opcodes.ACC_ABSTRACT, internal, null, "java/lang/Object", null);
                    stub.visitEnd();
                    byte[] bytesOut = stub.toByteArray();
                    return defineClass(name, bytesOut, 0, bytesOut.length);
                }
                ClassWriter bare = new ClassWriter(0);
                boolean iface = (entryData.access() & org.objectweb.asm.Opcodes.ACC_INTERFACE) != 0;
                bare.visit(org.objectweb.asm.Opcodes.V17, entryData.access() | org.objectweb.asm.Opcodes.ACC_PUBLIC, internal, null,
                        iface || entryData.superName() == null ? "java/lang/Object" : entryData.superName(),
                        entryData.interfaces().toArray(new String[0]));
                bare.visitEnd();
                byte[] out = bare.toByteArray();
                return defineClass(name, out, 0, out.length);
            }
            org.objectweb.asm.tree.ClassNode node = unrelocated(bytes);
            if (ownHierarchy != null && (node.access & org.objectweb.asm.Opcodes.ACC_INTERFACE) == 0) addFacadeMethods(node, internal);
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            byte[] out = writer.toByteArray();
            return defineClass(name, out, 0, out.length);
        }

        private Remapper unrelocate() {
            return new Remapper() {
                @Override
                public String map(String n) {
                    for (String prefix : prefixes) if (n.startsWith(prefix)) return n.substring(prefix.length());
                    return n;
                }
            };
        }

        private org.objectweb.asm.tree.ClassNode unrelocated(byte[] bytes) {
            org.objectweb.asm.tree.ClassNode raw = new org.objectweb.asm.tree.ClassNode();
            new ClassReader(bytes).accept(raw, 0);
            neutralizeBridgeCalls(raw);
            org.objectweb.asm.tree.ClassNode node = new org.objectweb.asm.tree.ClassNode();
            raw.accept(new ClassRemapper(node, unrelocate()));
            return node;
        }

        /**
         * A shim class served here has lost its relocation, but the runtime's bridges (which the shim calls into the running game with) keep theirs, so a call whose
         * descriptor names shim types can never link. A coremod's class loader has no running game anyway: such a call pops its operands and answers the type's
         * default (null, 0, false), the way the game answers before it is set up.
         */
        private void neutralizeBridgeCalls(org.objectweb.asm.tree.ClassNode node) {
            for (org.objectweb.asm.tree.MethodNode m : node.methods) {
                for (org.objectweb.asm.tree.AbstractInsnNode insn = m.instructions.getFirst(); insn != null; ) {
                    org.objectweb.asm.tree.AbstractInsnNode next = insn.getNext();
                    if (insn instanceof org.objectweb.asm.tree.MethodInsnNode call && call.owner.startsWith("org/kylepitcock/legacyconnector/") && namesShimType(call.desc)) {
                        // Nested classes of this same bridge are served by this loader as well:
                        // their constructors are unrelocated together with the caller. Removing
                        // such a call leaves the NEW value uninitialized and fails verification.
                        if (call.name.equals("<init>") && call.owner.startsWith(node.name + "$")) {
                            insn = next;
                            continue;
                        }
                        org.objectweb.asm.tree.InsnList code = new org.objectweb.asm.tree.InsnList();
                        org.objectweb.asm.Type[] args = org.objectweb.asm.Type.getArgumentTypes(call.desc);
                        for (int i = args.length - 1; i >= 0; i--) code.add(new org.objectweb.asm.tree.InsnNode(args[i].getSize() == 2 ? org.objectweb.asm.Opcodes.POP2 : org.objectweb.asm.Opcodes.POP));
                        if (call.getOpcode() != org.objectweb.asm.Opcodes.INVOKESTATIC) code.add(new org.objectweb.asm.tree.InsnNode(org.objectweb.asm.Opcodes.POP));
                        switch (org.objectweb.asm.Type.getReturnType(call.desc).getSort()) {
                            case org.objectweb.asm.Type.VOID -> { }
                            case org.objectweb.asm.Type.LONG -> code.add(new org.objectweb.asm.tree.InsnNode(org.objectweb.asm.Opcodes.LCONST_0));
                            case org.objectweb.asm.Type.FLOAT -> code.add(new org.objectweb.asm.tree.InsnNode(org.objectweb.asm.Opcodes.FCONST_0));
                            case org.objectweb.asm.Type.DOUBLE -> code.add(new org.objectweb.asm.tree.InsnNode(org.objectweb.asm.Opcodes.DCONST_0));
                            case org.objectweb.asm.Type.OBJECT, org.objectweb.asm.Type.ARRAY -> code.add(new org.objectweb.asm.tree.InsnNode(org.objectweb.asm.Opcodes.ACONST_NULL));
                            default -> code.add(new org.objectweb.asm.tree.InsnNode(org.objectweb.asm.Opcodes.ICONST_0));
                        }
                        m.instructions.insert(call, code);
                        m.instructions.remove(call);
                    }
                    insn = next;
                }
            }
        }

        private boolean namesShimType(String desc) {
            for (String prefix : prefixes) if (desc.contains(prefix)) return true;
            return false;
        }

        /** The forward layer's facade of a class ({@code <version root>facade/<name>}): static helpers taking the receiver first, for the calls the 1.7.10 shim shapes differently. */
        private org.objectweb.asm.tree.ClassNode facadeOf(String plainName) {
            try {
                byte[] bytes = read(prefixes.get(0) + "facade/" + plainName + ".class");
                return bytes == null ? null : unrelocated(bytes);
            } catch (java.io.IOException | RuntimeException e) {
                return null;
            }
        }

        /**
         * Gives the class the instance methods 1.4.7-1.6.4 mods call on it that the 1.7.10 shim shapes differently ({@code Configuration.getItem(String, int)}): each
         * public static method of its facade whose first parameter is the class becomes an instance method that calls it. Translated mods get the same through
         * {@code ForwardCalls}/{@code ForwardRedirects}; untranslated mod code a transformer runs sees the class this way.
         */
        private void addFacadeMethods(org.objectweb.asm.tree.ClassNode node, String facadeFor) {
            org.objectweb.asm.tree.ClassNode facade = facadeOf(facadeFor);
            if (facade == null) return;
            String receiverDesc = "L" + facadeFor + ";";
            for (org.objectweb.asm.tree.MethodNode m : facade.methods) {
                if ((m.access & (org.objectweb.asm.Opcodes.ACC_STATIC | org.objectweb.asm.Opcodes.ACC_PUBLIC)) != (org.objectweb.asm.Opcodes.ACC_STATIC | org.objectweb.asm.Opcodes.ACC_PUBLIC)
                        || !m.desc.startsWith("(" + receiverDesc)) continue;
                String desc = "(" + m.desc.substring(1 + receiverDesc.length());
                boolean exists = false;
                for (org.objectweb.asm.tree.MethodNode have : node.methods) if (have.name.equals(m.name) && have.desc.equals(desc)) exists = true;
                if (exists) continue;
                org.objectweb.asm.tree.MethodNode add = new org.objectweb.asm.tree.MethodNode(org.objectweb.asm.Opcodes.ACC_PUBLIC, m.name, desc, null, null);
                add.instructions.add(new org.objectweb.asm.tree.VarInsnNode(org.objectweb.asm.Opcodes.ALOAD, 0));
                int slot = 1;
                for (org.objectweb.asm.Type t : org.objectweb.asm.Type.getArgumentTypes(desc)) {
                    add.instructions.add(new org.objectweb.asm.tree.VarInsnNode(t.getOpcode(org.objectweb.asm.Opcodes.ILOAD), slot));
                    slot += t.getSize();
                }
                add.instructions.add(new org.objectweb.asm.tree.MethodInsnNode(org.objectweb.asm.Opcodes.INVOKESTATIC, facade.name, m.name, m.desc, false));
                add.instructions.add(new org.objectweb.asm.tree.InsnNode(org.objectweb.asm.Type.getReturnType(desc).getOpcode(org.objectweb.asm.Opcodes.IRETURN)));
                node.methods.add(add);
            }
        }
    }

    /**
     * Coremod classes run before (and outside) the jar translation: calls to Guava methods that newer Guava moved
     * (Objects.firstNonNull, used by OpenMods' transformer helpers) are redirected the way translated mods' are.
     */
    private static byte[] guavaCalls(byte[] bytes) {
        try {
            String text = new String(bytes, java.nio.charset.StandardCharsets.ISO_8859_1);
            // also the (URLClassLoader) casts of dependency loaders (Galacticraft's plugin adds its libraries to the class path)
            if (!text.contains("com/google/common/base/Objects") && !text.contains("java/net/URLClassLoader")) return bytes;
            org.objectweb.asm.tree.ClassNode node = new org.objectweb.asm.tree.ClassNode();
            new ClassReader(bytes).accept(node, 0);
            if (JavaCompatRedirects.apply(node) == 0) return bytes;
            ClassWriter writer = new ClassWriter(0);
            node.accept(writer);
            return writer.toByteArray();
        } catch (RuntimeException e) {
            return bytes;
        }
    }

    /** Patched methods may need a deeper operand stack than they declare; FML's writers computed it, so do the same. */
    private static byte[] recomputeMaxs(byte[] bytes) {
        try {
            ClassReader reader = new ClassReader(bytes);
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            reader.accept(writer, 0);
            return writer.toByteArray();
        } catch (RuntimeException e) {
            return bytes;
        }
    }

    /**
     * The class renames of the forward layer ({@code ForwardRenames}: 1.6.4's {@code Configuration} is the shim's {@code config.Configuration}) applied to a class
     * the coremod loader defines, so untranslated 1.4.7-1.6.4 mod code a transformer runs names the shim's classes, as translated mods do.
     */
    static byte[] forwardRenames(byte[] bytes, LegacyVersion version) {
        if (version == null || version.forward() == null) return bytes;
        try {
            ClassWriter writer = new ClassWriter(0);
            new ClassReader(bytes).accept(new ClassRemapper(writer, new Remapper() {
                @Override
                public String map(String internalName) {
                    return org.kylepitcock.legacyconnector.loader.mapping.ForwardRenames.map(version, internalName);
                }
            }), 0);
            return writer.toByteArray();
        } catch (RuntimeException e) {
            return bytes;
        }
    }

    /** Classes of coremods compiled against ASM 5 use names ASM 9 replaced (see {@link LegacyRemapper#JDK_RELOCATIONS}). */
    private static byte[] modernizeApi(byte[] bytes) {
        bytes = CoremodPatches.apply(bytes);
        bytes = LegacyAsmVisitorApi.upgrade(bytes);
        bytes = guavaCalls(bytes);
        bytes = AsmNodeCompat.apply(bytes);
        bytes = AsmVisitorCompat.apply(bytes);
        Map<String, String> renames = new HashMap<>();
        for (var e : LegacyRemapper.JDK_RELOCATIONS.entrySet()) {
            if (e.getKey().startsWith("org/objectweb/asm/")) renames.put(e.getKey(), e.getValue());
        }
        renames.put("org/objectweb/asm/ClassWriter", "org/kylepitcock/legacyconnector/loader/transform/CompatClassWriter");
        boolean mentions = false;
        String text = new String(bytes, java.nio.charset.StandardCharsets.ISO_8859_1);
        for (String k : renames.keySet()) if (text.contains(k)) mentions = true;
        if (!mentions) return bytes;
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(0);
        reader.accept(new ClassRemapper(writer, new Remapper() {
            @Override
            public String map(String internalName) {
                return renames.getOrDefault(internalName, internalName);
            }
        }), 0);
        return writer.toByteArray();
    }
}
