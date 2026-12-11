package legacyconnector.v1_12_2.net.minecraft.launchwrapper;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Stand-in for LaunchWrapper's class loader. Class lookups delegate to the game's module class loader; byte lookups
 * read class files from it (legacy Minecraft names are tried under the shim namespace too). Transformers are created for plugins that consult their state at runtime.
 */
public class LaunchClassLoader extends URLClassLoader {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/LaunchWrapper");
    private final ClassLoader game;
    private final Map<String, byte[]> resourceCache = new ConcurrentHashMap<>();
    private final List<IClassTransformer> transformers = new ArrayList<>();

    public LaunchClassLoader(URL[] sources) {
        this(LaunchClassLoader.class.getClassLoader());
    }

    LaunchClassLoader(ClassLoader game) {
        super(new URL[0], game);
        this.game = game;
    }

    /** Target of rewritten {@code (LaunchClassLoader) x} casts: any other class loader becomes {@link Launch#classLoader}. */
    public static LaunchClassLoader mcc$cast(Object o) {
        return o == null || o instanceof LaunchClassLoader ? (LaunchClassLoader) o : Launch.classLoader;
    }

    /** Target of rewritten {@code x instanceof LaunchClassLoader}: the loader of the game's classes was one in 1.12. */
    public static boolean mcc$isInstance(Object o) {
        return o instanceof LaunchClassLoader || o != null && o == LaunchClassLoader.class.getClassLoader();
    }

    @Override
    public Class<?> findClass(String name) throws ClassNotFoundException {
        try {
            return Class.forName(name, false, game);
        } catch (ClassNotFoundException e) {
            String relocated = relocate(name);
            if (relocated != null) return Class.forName(relocated, false, game);
            byte[] generated = resourceCache.get(name);
            if (generated != null) {
                synchronized (getClassLoadingLock(name)) {
                    Class<?> loaded = findLoadedClass(name);
                    return loaded != null ? loaded : defineClass(name, generated, 0, generated.length);
                }
            }
            throw e;
        }
    }

    private String transformName(String name) {
        String relocated = relocate(name);
        return relocated == null ? name : relocated;
    }

    private String untransformName(String name) {
        return name.startsWith("legacyconnector.v1_12_2.") ? name.substring("legacyconnector.v1_12_2.".length()) : name;
    }

    /**
     * LaunchWrapper listed the resources of the mod and game jars only, each readable. The game's module loader also lists entries that
     * fail to open or parse (jar-in-jar and union file system roots); a mod that scans every {@code META-INF/MANIFEST.MF} for its own (Logistics Pipes
     * reads its version that way and treats an IOException as fatal) must not meet them, so unreadable URLs are dropped.
     */
    @Override
    public java.util.Enumeration<URL> getResources(String name) throws IOException {
        List<URL> readable = new ArrayList<>();
        java.util.Enumeration<URL> all;
        try {
            all = game.getResources(name);
        } catch (IOException | RuntimeException e) {
            LOG.warn("Could not list the resources named {}", name, e);
            return java.util.Collections.emptyEnumeration();
        }
        while (all.hasMoreElements()) {
            URL url = all.nextElement();
            try {
                if (name.endsWith("MANIFEST.MF")) {
                    // read now and served from memory: the module loader's own URLs are not always reopenable by the caller
                    byte[] data;
                    try (InputStream in = url.openStream()) {
                        data = in.readAllBytes();
                    }
                    new java.util.jar.Manifest(new java.io.ByteArrayInputStream(data)); // a malformed one throws IOException too
                    URL served;
                    try {
                        served = memoryUrl(url, data);
                    } catch (IOException | RuntimeException e) {
                        served = url;
                    }
                    readable.add(served);
                } else {
                    try (InputStream in = url.openStream()) {
                        in.read();
                    }
                    readable.add(url);
                }
            } catch (IOException | RuntimeException e) {
                LOG.info("Skipping unreadable resource {}: {}", url, e.toString());
            }
        }
        if (name.endsWith("MANIFEST.MF")) LOG.info("getResources({}): {} readable URLs", name, readable.size());
        return java.util.Collections.enumeration(readable);
    }

    private static URL memoryUrl(URL origin, byte[] data) throws IOException {
        return java.net.URL.of(java.net.URI.create(origin.toString().replace(' ', '+')), new java.net.URLStreamHandler() {
            @Override
            protected java.net.URLConnection openConnection(URL u) {
                return new java.net.URLConnection(u) {
                    @Override
                    public void connect() { }

                    @Override
                    public InputStream getInputStream() {
                        return new java.io.ByteArrayInputStream(data);
                    }
                };
            }
        });
    }

    public byte[] getClassBytes(String name) throws IOException {
        // In a production game Minecraft's classes only existed under obfuscated names: mods probe for
        // "net.minecraft.world.World" to detect a development environment (and then ask for MCP mappings). Other
        // classes are read (CodeChickenLib builds multipart pass-through traits from ISidedInventory, IFluidHandler...).
        byte[] cached = resourceCache.get(name);
        if (cached != null) return cached;
        if (DEV_PROBES.contains(untransformName(name))) return null;
        // LaunchWrapper searched its own URLs, which exclude the JDK. Bytecode tools fall back to reflection for
        // those classes (java.lang.Object has no superclass in its class file).
        if (ClassLoader.getPlatformClassLoader().getResource(name.replace('.', '/') + ".class") != null) return null;
        for (String n : new String[] {name, relocate(name)}) {
            if (n == null) continue;
            try (InputStream in = game.getResourceAsStream(n.replace('.', '/') + ".class")) {
                if (in != null) {
                    byte[] bytes = in.readAllBytes();
                    resourceCache.putIfAbsent(name, bytes);
                    return bytes;
                }
            }
        }
        return null;
    }

    private static final Set<String> DEV_PROBES = Set.of("net.minecraft.world.World", "net.minecraft.client.Minecraft",
            "net.minecraft.server.MinecraftServer", "net.minecraft.entity.Entity", "net.minecraft.block.Block", "net.minecraft.item.Item");

    private static String relocate(String name) {
        if (name.startsWith("net.minecraft.") || name.startsWith("net.minecraftforge.") || name.startsWith("cpw.mods.fml.")) {
            return "legacyconnector.v1_12_2." + name;
        }
        return null;
    }

    public void registerTransformer(String transformerClassName) {
        try {
            Class<? extends IClassTransformer> type = findClass(transformerClassName).asSubclass(IClassTransformer.class);
            for (IClassTransformer transformer : transformers) if (transformer.getClass() == type) return;
            transformers.add(type.getDeclaredConstructor().newInstance());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LOG.warn("Could not construct legacy class transformer {}", transformerClassName, e);
        }
    }

    public List<IClassTransformer> getTransformers() {
        return transformers;
    }

    private final Set<String> transformerExceptions = new java.util.HashSet<>();
    private final Set<String> classLoaderExceptions = new java.util.HashSet<>();
    private final Set<String> invalidClasses = new java.util.HashSet<>();

    /**
     * LaunchWrapper's private hook that libraries call by reflection (ForgeMultipart's mixin compiler) on classes it
     * assembled from already translated bytes: nothing is left to transform.
     */
    private byte[] runTransformers(String name, String transformedName, byte[] basicClass) {
        return basicClass;
    }

    public void addTransformerExclusion(String prefix) {
        transformerExceptions.add(prefix);
    }

    public void addClassLoaderExclusion(String prefix) {
        classLoaderExceptions.add(prefix);
    }

    /** LaunchWrapper's loader made {@code URLClassLoader.addURL} public (IC2's Libraries adds its downloaded library jars through it); a call through this type must link. */
    @Override
    public void addURL(URL url) {
        super.addURL(url);
    }

    public void clearNegativeEntries(Set<String> entries) {
    }

    public List<URL> getSources() {
        return new ArrayList<>();
    }
}
