package legacyconnector.v1_12_2.net.minecraft.launchwrapper;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Stand-in for LaunchWrapper's class loader. Class lookups delegate to the game's module class loader; byte lookups
 * read class files from it (legacy Minecraft names are tried under the shim namespace too). Transformer and
 * exclusion registration is accepted and ignored.
 */
public class LaunchClassLoader extends URLClassLoader {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/LaunchWrapper");
    private final ClassLoader game;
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
            throw e;
        }
    }

    public byte[] getClassBytes(String name) throws IOException {
        // In a production game Minecraft's classes only existed under obfuscated names: mods probe for
        // "net.minecraft.world.World" to detect a development environment (and then ask for MCP mappings). Other
        // classes are read (CodeChickenLib builds multipart pass-through traits from ISidedInventory, IFluidHandler...).
        String plain = name.startsWith("legacyconnector.v1_12_2.") ? name.substring("legacyconnector.v1_12_2.".length()) : name;
        if (DEV_PROBES.contains(plain)) return null;
        for (String n : new String[] {name, relocate(name)}) {
            if (n == null) continue;
            try (InputStream in = game.getResourceAsStream(n.replace('.', '/') + ".class")) {
                if (in != null) return in.readAllBytes();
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
        LOG.info("Ignoring legacy class transformer {} (legacy bytecode patches cannot apply to 1.21.1)", transformerClassName);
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

    public void clearNegativeEntries(Set<String> entries) {
    }

    public List<URL> getSources() {
        return new ArrayList<>();
    }
}
