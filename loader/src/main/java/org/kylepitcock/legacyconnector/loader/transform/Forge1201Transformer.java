package org.kylepitcock.legacyconnector.loader.transform;

import org.kylepitcock.legacyconnector.loader.LoaderFlags;
import org.kylepitcock.legacyconnector.loader.transform.compat.AlienEvoBeamAbilityParticles1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.AlienEvoBoneAnchors1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.AlienEvoBufferingGlowConsumer1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.AlienEvoColoredProjectileRenderer1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.AlienEvoDynamicColorParticleRenderType1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.AlienEvoForgeEvents1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.AlienEvoGeckoException1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.AlienEvoGeckoMixins1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.AlienEvoGeckoRenderLayer1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.AlienEvoGeckoRenderLayerModel1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.AlienEvoLateEffectBuffers1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.AlienEvoLegacyMixins1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.AlienEvoMixins1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.AlienEvoMolang1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.AlienEvoNoopRenderBuffer1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.AlienEvoResourceCompat1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.AlienEvoSlimeDecalMesh1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.AlienEvoStepHeight1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.AlienEvoSuperheroFlightController1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.AlienEvoVertexConsumer1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.AlienEvoWorldGen1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.IllageAndSpillageRagno1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumAccessoryScreen1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumAddonPackCheckbox1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumAddonPackManager1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumAdvancementWidget1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumColor1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumCommandFunction1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumCoreLightningBoltMixin1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumCoreOverlay1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumCorePlayerSkin1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumCrossbowApi1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumCrossbowItem1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumCustomProjectile1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumCustomProjectileRenderer1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumFlightHandler1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumFlightInputTrace1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumGeckoRenderLayer1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumGeckoRenderLayerModel1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumKubeJS1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumLootCompat1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumMixinCompat1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumPlayerSkinFetcher1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumPowersScreen1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumProjectileExplosion1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumRenderLayer1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumRendererRotation1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumResourceCompat1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumSelectionLists1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumSuitStand1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumTailoringScreen1201;
import org.kylepitcock.legacyconnector.loader.transform.compat.PalladiumWidgetButtons1201;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.Manifest;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.kylepitcock.legacyconnector.loader.LegacyJar;
import org.kylepitcock.legacyconnector.loader.LegacyJarInspector;
import org.kylepitcock.legacyconnector.loader.LegacyVersion;
import org.kylepitcock.legacyconnector.loader.Provenance;
import org.kylepitcock.legacyconnector.loader.SideBySide;
import org.kylepitcock.legacyconnector.loader.mapping.SrgMojangTable;
import org.kylepitcock.legacyconnector.loader.shim.ShimIndex;
import org.kylepitcock.legacyconnector.loader.resource.DataConverter1201;
import org.kylepitcock.legacyconnector.loader.resource.FunctionConverter1201;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Type;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Forge 1.20.1 to NeoForge 1.21.1, in place. Unlike 1.7.10 and 1.12.2 nothing is relocated into a shim: the mod keeps calling the real
 * Minecraft classes. What changes:
 * <ul>
 *   <li>SRG ids ({@code m_46859_}, {@code f_46441_}) become Mojang names ({@link SrgMojangTable}), also in reflection strings;</li>
 *   <li>Forge classes become NeoForge's (tables in {@code legacyconnector/forward/1.20.1/*.tsv}, then the package moves); the few Forge API classes
 *       1.21.1 no longer has are served by a facade ({@code legacyconnector/v1_20_1/...} in the shim index) and take precedence;</li>
 *   <li>{@code mods.toml} becomes {@code neoforge.mods.toml}, the access transformer and mixin configs are made Mojang-named.</li>
 * </ul>
 * The result is a plain NeoForge mod that FML loads and constructs itself; no legacy lifecycle runs.
 */
public final class Forge1201Transformer {
    private static final Pattern SRG = Pattern.compile("^[mf]_\\d+_$");
    /** A dotted binary class name ({@code net.minecraftforge.registries.ForgeRegistries}, {@code a.b.Outer$Inner}) as reflective code passes it to Class.forName. */
    static final Pattern DOTTED_CLASS = Pattern.compile("^[a-z_][a-z0-9_]*(\\.[a-z_][a-z0-9_]*)+\\.[A-Z][A-Za-z0-9_]*(\\$[A-Za-z0-9_]+)*$");
    // KubeJS 7 moved ConsoleJS from the KubeJS 6 util package into script.
    // Palladium 4.5.x was compiled against the old owner; its ConsoleJS method
    // names and descriptors remain compatible after this owner/type relocation.
    private static final String KUBEJS6_CONSOLE = "dev/latvian/mods/kubejs/util/ConsoleJS";
    private static final String KUBEJS7_CONSOLE = "dev/latvian/mods/kubejs/script/ConsoleJS";

    /**
     * Curated aliases which must target the native NeoForge class even when a
     * same-named Forge facade exists. Other overlapping aliases retain the
     * compatibility facade by default.
     */
    private static final java.util.Set<String> NATIVE_ALIAS_OVERRIDES = java.util.Set.of(
            "net/minecraftforge/event/TickEvent$PlayerTickEvent",
            "net/minecraftforge/event/TickEvent$ServerTickEvent",
            "net/minecraftforge/event/TickEvent$RenderTickEvent",
            "net/minecraftforge/client/event/RenderGuiOverlayEvent",
            "net/minecraftforge/client/gui/overlay/VanillaGuiOverlay");

    private static final String[][] PACKAGE_MOVES = {
            {"net/minecraftforge/fml/", "net/neoforged/fml/"},
            {"net/minecraftforge/eventbus/", "net/neoforged/bus/"},
            {"net/minecraftforge/api/", "net/neoforged/api/"},
            {"net/minecraftforge/forgespi/", "net/neoforged/neoforgespi/"},
            {"net/minecraftforge/", "net/neoforged/neoforge/"},
    };

    private final ShimIndex shim;
    private final Map<String, String> srg;
    private final Map<String, String> classRenames;

    private static final LegacyVersion VER = LegacyVersion.V1_20_1;
    /** Isolated library copies (side-by-side libraries): their packages are relocated, their mod ids replaced. */
    private SideBySide plan = SideBySide.current();
    /** Classes (original internal names) and lower-case mod ids of the jar being translated. */
    private Set<String> ownClasses = Set.of();
    private Set<String> ownIds = Set.of();

    public Forge1201Transformer sideBySide(SideBySide plan) {
        this.plan = plan == null ? SideBySide.NONE : plan;
        return this;
    }

    public Forge1201Transformer(ShimIndex shim) {
        this.shim = shim;
        this.srg = SrgMojangTable.loadChain(ForwardStage.sourceVersion());
        this.classRenames = loadRenames();
    }

    private static volatile Map<String, String> renamesCache;

    private static synchronized Map<String, String> loadRenames() {
        if (renamesCache != null) return renamesCache;
        Map<String, String> map = new HashMap<>();
        for (String f : List.of("forge-event-renames.tsv", "forge-fml-renames.tsv", "forge-curated-renames.tsv")) {
            try (InputStream in = ForwardStage.D_1201.open(f)) {
                if (in == null) continue;
                for (String l : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
                    if (l.startsWith("#")) continue;
                    String[] a = l.strip().split("\t");
                    if (a.length == 2) map.put(a[0], a[1]);
                }
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }
        return renamesCache = map;
    }

    private static volatile Map<String, String> membersCache;

    /** forge-members.tsv: {@code owner<TAB>name<TAB>newName} (original Forge owner; fields and methods of that name, whatever the descriptor). */
    private static synchronized Map<String, String> forgeMembers() {
        if (membersCache != null) return membersCache;
        Map<String, String> map = new HashMap<>();
        try (InputStream in = ForwardStage.D_1201.open("forge-members.tsv")) {
            if (in != null) {
                for (String l : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
                    if (l.startsWith("#") || l.isBlank()) continue;
                    String[] a = l.strip().split("\t");
                    if (a.length == 3) map.put(a[0] + "." + a[1], a[2]);
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return membersCache = map;
    }

    /** {@code experimental.forge1201.softlink} (default on; the loader sets the system property from the config). */
    static boolean softLinkEnabled() {
        return !"false".equalsIgnoreCase(LoaderFlags.FORGE1201_SOFTLINK.get("true").trim());
    }

    // ---- names ----------------------------------------------------------------------------------------------------------------

    /** Maps one class name; names outside Forge are returned unchanged (Minecraft's own class names are the same in both runtimes). */
    String mapClass(String name) {
        // Also remap inner classes such as ConsoleJS$VarFunc, without moving
        // the rest of KubeJS's util package.
        if (name.equals(KUBEJS6_CONSOLE) || name.startsWith(KUBEJS6_CONSOLE + "$")) {
            return KUBEJS7_CONSOLE + name.substring(KUBEJS6_CONSOLE.length());
        }
        // curated renames outside Forge's packages (Kotlin for Forge 5 moved its loading context into a neoforge package)
        if (!name.startsWith("net/minecraftforge/")) return classRenames.getOrDefault(name, name);
        int dollar = name.indexOf('$');
        String outerName = dollar > 0 ? name.substring(0, dollar) : name;
        boolean nativeAliasMustWin = NATIVE_ALIAS_OVERRIDES.contains(name)
                || NATIVE_ALIAS_OVERRIDES.contains(outerName);
        String facade = LegacyVersion.V1_20_1.shimPrefix() + name;
        // Preserve compatibility facades except for APIs whose new NeoForge class
        // is required by a dedicated migration adapter. RegisterGuiOverlaysEvent
        // deliberately remains shim-backed for PalladiumCore.
        if (!nativeAliasMustWin && shim.contains(facade)) return facade;
        String direct = classRenames.get(name);
        if (direct != null) return direct;
        if (dollar > 0) {
            // Curated aliases on outer event classes also apply to their nested classes.
            String directOuter = classRenames.get(outerName);
            if (directOuter != null) return directOuter + name.substring(dollar);
        }
        if (shim.contains(facade)) return facade;
        if (dollar > 0) {
            String outer = mapClass(name.substring(0, dollar));
            if (!outer.equals(name.substring(0, dollar))) return outer + name.substring(dollar);
        }
        for (String[] move : PACKAGE_MOVES) if (name.startsWith(move[0])) return move[1] + name.substring(move[0].length());
        return name;
    }

    /** A class of an isolated library that this jar does not define: the library tables of the native build do not apply to it. */
    private boolean isForeignIsolated(String owner) {
        return owner != null && !plan.isEmpty() && !ownClasses.contains(owner) && plan.mapClass(VER, owner) != null;
    }

    private String srgOnly(String name) {
        if (name.length() > 3 && name.charAt(1) == '_') {
            String m = srg.get(name);
            if (m != null) return m;
        }
        return name;
    }

    /**
     * A table rename that would fold two classes of the jar being translated into one name: the 1.20.1 build of a library that the table maps to its
     * 1.21.1 shape (GeckoLib 4.8's {@code CoreGeoModel}, an interface the model class implements, is {@code GeoModel} in 4.9) translated as the fallback
     * when the pack has no 1.21.1 build. Renaming there made {@code GeoModel} implement itself, which the JVM rejects with a ClassCircularityError when
     * the class is defined. The jar keeps both names (its own classes agree with each other); the OTHER jars' references still follow the table.
     */
    static boolean mergesOwnClasses(Set<String> own, String from, String to) {
        return own.contains(from) && own.contains(to);
    }

    private final class Mapper extends Remapper {
        private final Set<String> own;

        Mapper() {
            this(ownClasses);
        }

        Mapper(Set<String> own) {
            this.own = own;
        }
        private int authlibPropertyMethodReferences;

        @Override
        public String map(String internalName) {
            String moved = plan.isEmpty() ? null : plan.mapClass(VER, internalName);
            if (moved != null) return moved;
            String r = mapClass(internalName);
            // mc-classes.tsv is keyed by the name after the Forge renames (a NeoForge class that has no counterpart in 1.21.1 maps on to a stand-in)
            String mc = Mc1201Tables.get().classes.get(r);
            return mc != null && !mergesOwnClasses(own, r, mc) ? mc : r;
        }

        @Override
        public String mapMethodName(String owner, String name, String descriptor) {
            // Authlib 1.21.1 changed Property from a JavaBean class to a record.
            // Apply this before the isolated-library fast path so old 1.20.1
            // calls and method handles always target the runtime record accessors.
            String authlibName = AuthlibProperty1201.mapMethodName(owner, name, descriptor);
            if (!authlibName.equals(name)) {
                authlibPropertyMethodReferences++;
                return authlibName;
            }
            if (isForeignIsolated(owner)) return srgOnly(name);
            if (owner != null) {
                String forge = forgeMembers().get(owner + "." + name);
                if (forge != null) return forge;
            }
            if (name.length() > 3 && name.charAt(1) == '_') {
                String m = srg.get(name);
                if (m != null) name = m;
            }
            return Mc1201Tables.get().renamedMember(owner, name, descriptor);
        }

        @Override
        public String mapFieldName(String owner, String name, String descriptor) {
            if (isForeignIsolated(owner)) return srgOnly(name);
            String forge = forgeMembers().get(owner + "." + name);
            if (forge != null) return forge;
            if (name.length() > 3 && name.charAt(1) == '_') {
                String m = srg.get(name);
                if (m != null) name = m;
            }
            return Mc1201Tables.get().renamedMember(owner, name, ":" + descriptor);
        }

        @Override
        public String mapInvokeDynamicMethodName(String name, String descriptor) {
            // ASM also uses this callback for constant-dynamic names, with a field descriptor.
            if (descriptor.charAt(0) != '(') return name;
            // a lambda for a functional interface whose method was renamed (FriendlyByteBuf.Writer.accept is StreamEncoder.encode): the factory returns the interface
            String iface = Type.getReturnType(descriptor).getInternalName();
            String renamed = Mc1201Tables.get().renamedMember(iface, name, "*");
            if (!renamed.equals(name)) return renamed;
            return mapMethodName(null, name, descriptor);
        }
    }

    // ---- the jar --------------------------------------------------------------------------------------------------------------

    /**
     * Structure of a jar's classes for the translation of the OTHER jars of the set ({@link Mc1201Hierarchy#peers}): class names after the Forge renames,
     * supertypes, and the declared methods whose name a migration table mentions (the old-signature overrides a subclass in another jar may call or override).
     * Keep declarations of the entity data field too, to distinguish inherited access from a hiding field. Method bodies are skipped.
     */
    public List<org.kylepitcock.legacyconnector.loader.shim.ClassInfo> scan(LegacyJar jar) throws IOException {
        Set<String> watched = Mc1201Tables.get().watchedMethodNames();
        List<org.kylepitcock.legacyconnector.loader.shim.ClassInfo> out = new ArrayList<>();
        try (ZipFile zip = new ZipFile(jar.existing().toFile())) {
            Set<String> names = new HashSet<>();
            for (Enumeration<? extends ZipEntry> en = zip.entries(); en.hasMoreElements(); ) {
                String n = en.nextElement().getName();
                if (n.endsWith(".class") && !n.startsWith("META-INF/")) names.add(n.substring(0, n.length() - 6));
            }
            Mapper mapper = new Mapper(names);
            for (Enumeration<? extends ZipEntry> en = zip.entries(); en.hasMoreElements(); ) {
                ZipEntry e = en.nextElement();
                String name = e.getName();
                if (e.isDirectory() || !name.endsWith(".class") || name.startsWith("META-INF/")) continue;
                try (InputStream in = zip.getInputStream(e)) {
                    ClassNode node = new ClassNode();
                    new ClassReader(in.readAllBytes()).accept(new ClassRemapper(node, mapper), ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                    var info = new org.kylepitcock.legacyconnector.loader.shim.ClassInfo(node.name, node.superName, List.copyOf(node.interfaces), node.access);
                    for (MethodNode m : node.methods) if (watched.contains(m.name) || m.name.equals("getCapability")) info.methods.put(m.name + m.desc, m.access);
                    for (var f : node.fields) if (f.name.equals("entityData")) info.fields.put(f.name + ":" + f.desc, f.access);
                    out.add(info);
                } catch (RuntimeException ex) {
                    // reported when the jar itself is translated
                }
            }
        }
        return out;
    }

    public LegacyJarTransformer.Result transform(LegacyJar jar, Path output) throws IOException {
        return transform(jar, output, Map.of());
    }

    /** The peers of the jar being translated: a nested jar is translated against them as well (Thermal Core's items extend CoFH Core's). */
    private Map<String, org.kylepitcock.legacyconnector.loader.shim.ClassInfo> currentPeers = Map.of();

    /** @param peers the classes of the other jars of the set (see {@link #scan}), by name */
    public LegacyJarTransformer.Result transform(LegacyJar jar, Path output, Map<String, org.kylepitcock.legacyconnector.loader.shim.ClassInfo> peers) throws IOException {
        LegacyJarTransformer.Result result = new LegacyJarTransformer.Result();
        this.currentPeers = peers;
        Map<String, byte[]> classes = new LinkedHashMap<>();
        Map<String, byte[]> other = new LinkedHashMap<>();
        Manifest manifest = null;
        try (ZipFile zip = new ZipFile(jar.existing().toFile())) {
            for (Enumeration<? extends ZipEntry> en = zip.entries(); en.hasMoreElements(); ) {
                ZipEntry e = en.nextElement();
                if (e.isDirectory()) continue;
                byte[] data;
                try (InputStream in = zip.getInputStream(e)) {
                    data = in.readAllBytes();
                }
                String name = e.getName();
                if (name.equals("META-INF/MANIFEST.MF")) manifest = new Manifest(new ByteArrayInputStream(data));
                else if (name.endsWith(".class") && !name.startsWith("META-INF/")) classes.put(name.substring(0, name.length() - 6), data);
                else other.put(name, data);
            }
        }
        ownClasses = new HashSet<>(classes.keySet());
        ownIds = new HashSet<>();
        for (var m : jar.mods) ownIds.add(m.modernId());
        boolean ownUnit = false;
        for (String id : ownIds) if (plan.unit(VER, id) != null) ownUnit = true;
        Mapper mapper = new Mapper();
        Map<String, byte[]> outClasses = new LinkedHashMap<>();
        int stringsMapped = 0;
        int classStringsMapped = 0;
        int rewrites = 0;
        List<ClassNode> nodes = new ArrayList<>();
        Mc1201Hierarchy hierarchy = new Mc1201Hierarchy().peers(peers);
        java.util.Set<String> serializable = SerialUids.serializable(classes);
        int palladiumLegacyCheckboxClassesDropped = 0;
        for (var e : classes.entrySet()) {
            if (PalladiumAddonPackCheckbox1201.dropLegacyClass(e.getKey())) {
                palladiumLegacyCheckboxClassesDropped++;
                continue;
            }
            ClassNode node = new ClassNode();
            try {
                new ClassReader(e.getValue()).accept(SerialUids.head(serializable, e.getValue(), new ForeignLoaderAnnotations1201(new ClassRemapper(node, mapper))), 0);
            } catch (RuntimeException ex) {
                result.notes.add("Skipped unreadable class " + e.getKey() + ": " + ex);
                continue;
            }
            hierarchy.add(node);
            nodes.add(node);
        }
        Datagen1201.Stats datagen = Datagen1201.apply(nodes);
        if (datagen.classes + datagen.methods > 0) result.notes.add("Data generation code dropped (dead in a running game): " + datagen);
        Mc1201Migration.Counts mc = new Mc1201Migration.Counts();
        Mixin1201.Stats mixinStats = new Mixin1201.Stats();
        mixinStats.refmaps = org.kylepitcock.legacyconnector.loader.transform.mixin1201.Refmaps.parse(other);
        mixinStats.refmapNames = org.kylepitcock.legacyconnector.loader.transform.mixin1201.Refmaps.parseNames(other);
        Set<String> jarClasses = new HashSet<>();
        Set<String> compoundSubclasses = new HashSet<>();
        for (ClassNode node : nodes) {
            jarClasses.add(node.name);
            if (CallRewrites1201.COMPOUND.equals(node.superName)) compoundSubclasses.add(node.name);
        }
        java.util.function.Predicate<String> modEvents = n -> jarClasses.contains(n) && hierarchy.isSubclassOf(n, "net/neoforged/bus/api/Event");
        Map<String, ClassNode> nodeByName = new java.util.HashMap<>();
        for (ClassNode node : nodes) nodeByName.put(node.name, node);
        // super.getCapability(...) naming a class of the jar that does not declare it (nor an ancestor of the jar): Minecraft's parent has none either
        java.util.Set<String> peerNames = peers == null ? java.util.Set.of() : peers.keySet();
        java.util.function.BiPredicate<String, String> baseIsMinecraft = (owner, desc) -> {
            if (!nodeByName.containsKey(owner) && !peerNames.contains(owner)) return false;
            // no class of this jar or of the other jars of the set declares it: Minecraft's parent has none either (an unknown class above is no answer)
            return hierarchy.declaredIn(owner, "getCapability", desc) == Mc1201Hierarchy.Origin.MINECRAFT;
        };
        Map<ClassNode, Integer> migrated = new java.util.IdentityHashMap<>();
        ClassShape1201 shape = new ClassShape1201();
        SoftLink1201 soft = softLinkEnabled() ? new SoftLink1201(nodes, hierarchy) : null;
        int palladiumKubejsChanges = 0;
        int palladiumKubejsClassesDropped = 0;
        int palladiumAddonPackChanges = 0;
        int palladiumWidgetButtonChanges = 0;
        int palladiumMixinChanges = 0;
        int palladiumCrossbowChanges = 0;
        int palladiumCrossbowApiChanges = 0;
        int palladiumLootChanges = 0;
        int palladiumAccessoryScreenChanges = 0;
        int palladiumAddonPackCheckboxChanges = 0;
        int palladiumAdvancementWidgetChanges = 0;
        int palladiumPowersScreenChanges = 0;
        int palladiumSelectionListChanges = 0;
        int palladiumSuitStandChanges = 0;
        int illageAndSpillageRagnoChanges = 0;
        int palladiumRendererRotationChanges = 0;
        int palladiumTailoringScreenChanges = 0;
        int palladiumSheepColorChanges = 0;
        int palladiumRenderLayerChanges = 0;
        int palladiumGeckoAnimationChanges = 0;
        int palladiumGeckoModelAnimationChanges = 0;
        int palladiumCommandFunctionChanges = 0;
        int palladiumPlayerSkinChanges = 0;
        int palladiumPlayerSkinFetcherChanges = 0;
        int palladiumFlightHandlerChanges = 0;
        int palladiumFlightTakeoffGraceChanges = 0;
        int palladiumFlightStateTraceChanges = 0;
        int palladiumFlightInputTraceChanges = 0;
        int palladiumCustomProjectileChanges = 0;
        int palladiumProjectileExplosionChanges = 0;
        int palladiumCustomProjectileRendererChanges = 0;
        int palladiumCoreOverlayChanges = 0;
        int palladiumCoreLightningMixinChanges = 0;
        int alienEvoForgeEventChanges = 0;
        int alienEvoMixinChanges = 0;
        int alienEvoGeckoMixinChanges = 0;
        int alienEvoGeckoRenderLayerChanges = 0;
        int alienEvoGeckoRenderLayerModelChanges = 0;
        int alienEvoGeckoExceptionChanges = 0;
        int alienEvoLegacyMixinChanges = 0;
        int alienEvoStepHeightChanges = 0;
        int alienEvoWorldGenChanges = 0;
        int alienEvoVertexConsumerChanges = 0;
        int alienEvoBufferingGlowConsumerChanges = 0;
        int alienEvoNoopRenderBufferChanges = 0;
        int alienEvoDynamicColorParticleRenderTypeChanges = 0;
        int alienEvoBoneAnchorsChanges = 0;
        int alienEvoBeamAbilityParticlesChanges = 0;
        int alienEvoColoredProjectileRendererChanges = 0;
        int alienEvoSuperheroFlightControllerChanges = 0;
        int alienEvoLateEffectBuffersChanges = 0;
        int alienEvoSlimeDecalMeshChanges = 0;
        int alienEvoMolangCompatChanges = 0;
        int alienEvoMolangMixinDropped = 0;
        for (ClassNode node : nodes) {
            if (PalladiumKubeJS1201.dropLegacyKubejsClass(node.name)) {
                palladiumKubejsClassesDropped++;
                if (PalladiumKubeJS1201.SCRIPT_FILE_INFO_MIXIN.equals(node.name)) {
                    mixinStats.dropped.add(node.name + " (KubeJS 7 moved script metadata from ScriptFileInfo to ScriptFile)");
                    mixinStats.droppedClasses.add(node.name);
                }
                continue;
            }
            stringsMapped += mapSrgStrings(node);
            classStringsMapped += mapClassNameStrings(node, mapper::map);
            int viaCalls = CallRewrites1201.apply(node, compoundSubclasses);
            int palladiumGeckoAnimationChange = PalladiumGeckoRenderLayer1201.apply(node);
            palladiumGeckoAnimationChanges += palladiumGeckoAnimationChange;
            viaCalls += palladiumGeckoAnimationChange;
            int palladiumGeckoModelAnimationChange = PalladiumGeckoRenderLayerModel1201.apply(node);
            palladiumGeckoModelAnimationChanges += palladiumGeckoModelAnimationChange;
            viaCalls += palladiumGeckoModelAnimationChange;
            int alienEvoGeckoRenderLayerChange = AlienEvoGeckoRenderLayer1201.apply(node);
            alienEvoGeckoRenderLayerChanges += alienEvoGeckoRenderLayerChange;
            viaCalls += alienEvoGeckoRenderLayerChange;
            int alienEvoGeckoRenderLayerModelChange = AlienEvoGeckoRenderLayerModel1201.apply(node);
            alienEvoGeckoRenderLayerModelChanges += alienEvoGeckoRenderLayerModelChange;
            viaCalls += alienEvoGeckoRenderLayerModelChange;
            int palladiumSuitStandChange = PalladiumSuitStand1201.apply(node);
            palladiumSuitStandChanges += palladiumSuitStandChange;
            illageAndSpillageRagnoChanges += IllageAndSpillageRagno1201.apply(node);
            int palladiumRendererRotationChange = PalladiumRendererRotation1201.apply(node);
            palladiumRendererRotationChanges += palladiumRendererRotationChange;
            int palladiumTailoringScreenChange = PalladiumTailoringScreen1201.apply(node);
            palladiumTailoringScreenChanges += palladiumTailoringScreenChange;
            int palladiumSheepColorChange = PalladiumColor1201.apply(node);
            palladiumSheepColorChanges += palladiumSheepColorChange;
            int palladiumRenderLayerChange = PalladiumRenderLayer1201.apply(node);
            palladiumRenderLayerChanges += palladiumRenderLayerChange;
            int palladiumChanges = PalladiumKubeJS1201.apply(node);
            palladiumKubejsChanges += palladiumChanges;
            int palladiumAddonPackChange = PalladiumAddonPackManager1201.apply(node);
            palladiumAddonPackChanges += palladiumAddonPackChange;
            viaCalls += ForgeApiRewrites1201.apply(node, modEvents, baseIsMinecraft, hierarchy);
            if (modEvents.test(node.name) && ForgeApiRewrites1201.markCancelable(node)) viaCalls++;
            viaCalls += AttachGuards1201.apply(node, jarClasses);
            if (ForgeApiRewrites1201.markProviders(node)) viaCalls++;
            viaCalls += CapabilityProviderValues1201.apply(node, jarClasses);
            viaCalls += PackPaths1201.apply(node);
            if (ForgeApiRewrites1201.fixBurnTime(node)) viaCalls++;
            rewrites += viaCalls;
            // Replace the removed SkinTextureCallback API before the generic soft-link pass.
            int palladiumPlayerSkinFetcherChange = PalladiumPlayerSkinFetcher1201.apply(node);
            palladiumPlayerSkinFetcherChanges += palladiumPlayerSkinFetcherChange;
            // Adapt before Mc1201Migration redirects AddLayers.getSkin(String) to ClientCompat.getSkin.
            // The PalladiumCore adapter must see and retarget the original lookup before that generic pass.
            int palladiumPlayerSkinChange = PalladiumCorePlayerSkin1201.apply(node);
            palladiumPlayerSkinChanges += palladiumPlayerSkinChange;
            Mc1201Migration.Counts changed = Mc1201Migration.apply(node, hierarchy);
            mc.add(changed);
            viaCalls += shape.apply(node);
            int forgeBusDefaults = ForgeBusDefault1201.apply(node, hierarchy, shim);
            int vertexBridges = VertexConsumerBridge1201.apply(node);
            rewrites += RegistryBufBridge1201.apply(node, hierarchy);
            if (forgeBusDefaults > 0) result.notes.add(node.name.replace('/', '.') + ": " + forgeBusDefaults + " handler(s) of mod bus events on the default (FORGE) bus of @Mod.EventBusSubscriber never ran in Forge 1.20.1 and are inert here too");
            int palladiumAddonPackCheckboxChange = PalladiumAddonPackCheckbox1201.apply(node);
            palladiumAddonPackCheckboxChanges += palladiumAddonPackCheckboxChange;
            int alienEvoMixinChange = AlienEvoMixins1201.apply(node);
            alienEvoMixinChanges += alienEvoMixinChange;
            int alienEvoGeckoMixinChange = AlienEvoGeckoMixins1201.apply(node);
            alienEvoGeckoMixinChanges += alienEvoGeckoMixinChange;
            int alienEvoGeckoExceptionChange = AlienEvoGeckoException1201.apply(node);
            alienEvoGeckoExceptionChanges += alienEvoGeckoExceptionChange;
            int alienEvoLegacyMixinChange = AlienEvoLegacyMixins1201.apply(node);
            alienEvoLegacyMixinChanges += alienEvoLegacyMixinChange;
            int alienEvoWorldGenChange = AlienEvoWorldGen1201.apply(node);
            alienEvoWorldGenChanges += alienEvoWorldGenChange;
            viaCalls += alienEvoWorldGenChange;
            int alienEvoForgeEventChange = AlienEvoForgeEvents1201.apply(node);
            alienEvoForgeEventChanges += alienEvoForgeEventChange;
            int palladiumFlightHandlerChange = PalladiumFlightHandler1201.apply(node);
            palladiumFlightHandlerChanges += palladiumFlightHandlerChange;
            int palladiumFlightTakeoffGraceChange = PalladiumFlightHandler1201.applyGroundTakeoffGrace(node);
            palladiumFlightTakeoffGraceChanges += palladiumFlightTakeoffGraceChange;
            int palladiumFlightStateTraceChange = PalladiumFlightHandler1201.applyDiagnostics(node);
            palladiumFlightStateTraceChanges += palladiumFlightStateTraceChange;
            int palladiumFlightInputTraceChange = PalladiumFlightInputTrace1201.apply(node);
            palladiumFlightInputTraceChanges += palladiumFlightInputTraceChange;
            int palladiumCustomProjectileChange = PalladiumCustomProjectile1201.apply(node);
            palladiumCustomProjectileChanges += palladiumCustomProjectileChange;
            int palladiumProjectileExplosionChange = PalladiumProjectileExplosion1201.apply(node);
            palladiumProjectileExplosionChanges += palladiumProjectileExplosionChange;
            int palladiumCustomProjectileRendererChange = PalladiumCustomProjectileRenderer1201.apply(node);
            palladiumCustomProjectileRendererChanges += palladiumCustomProjectileRendererChange;
            int palladiumCoreOverlayChange = PalladiumCoreOverlay1201.apply(node);
            palladiumCoreOverlayChanges += palladiumCoreOverlayChange;
            // enum-shaped uses of VanillaGuiOverlay that no adapter turned into layer ids: back to the shim enum
            viaCalls += VanillaOverlayLeftovers1201.apply(node);
            int palladiumCoreLightningMixinChange = PalladiumCoreLightningBoltMixin1201.apply(node);
            palladiumCoreLightningMixinChanges += palladiumCoreLightningMixinChange;
            // The generic rule above should cover this call shape. Palladium 4.5.10's command abilities
            // and energy-beam hit handlers are guarded explicitly as well, so a missed site cannot leave
            // its input/action path silently calling the removed synchronous API.
            int palladiumCommandFunctionChange = PalladiumCommandFunction1201.apply(node);
            palladiumCommandFunctionChanges += palladiumCommandFunctionChange;
            // Runs after GuiGraphics.blitNineSliced has been redirected, but before SoftLink1201
            // would replace Palladium's now-missing inherited Button.WIDGETS_LOCATION with null.
            int palladiumWidgetButtonChange = PalladiumWidgetButtons1201.apply(node);
            palladiumWidgetButtonChanges += palladiumWidgetButtonChange;
            int palladiumMixinChange = PalladiumMixinCompat1201.apply(node);
            palladiumMixinChanges += palladiumMixinChange;
            int palladiumCrossbowChange = PalladiumCrossbowItem1201.apply(node);
            palladiumCrossbowChanges += palladiumCrossbowChange;
            int palladiumCrossbowApiChange = PalladiumCrossbowApi1201.apply(node);
            palladiumCrossbowApiChanges += palladiumCrossbowApiChange;
            int palladiumLootChange = PalladiumLootCompat1201.apply(node);
            palladiumLootChanges += palladiumLootChange;
            int palladiumAccessoryScreenChange = PalladiumAccessoryScreen1201.apply(node);
            palladiumAccessoryScreenChanges += palladiumAccessoryScreenChange;
            int palladiumAdvancementWidgetChange = PalladiumAdvancementWidget1201.apply(node);
            palladiumAdvancementWidgetChanges += palladiumAdvancementWidgetChange;
            int palladiumPowersScreenChange = PalladiumPowersScreen1201.apply(node);
            palladiumPowersScreenChanges += palladiumPowersScreenChange;
            int palladiumSelectionListChange = PalladiumSelectionLists1201.apply(node);
            palladiumSelectionListChanges += palladiumSelectionListChange;
            int mixinResigned = 0;
            int alienEvoStepHeightChange = AlienEvoStepHeight1201.apply(node);
            alienEvoStepHeightChanges += alienEvoStepHeightChange;
            int alienEvoVertexConsumerChange = AlienEvoVertexConsumer1201.apply(node);
            alienEvoVertexConsumerChanges += alienEvoVertexConsumerChange;
            int alienEvoBufferingGlowConsumerChange = AlienEvoBufferingGlowConsumer1201.apply(node);
            alienEvoBufferingGlowConsumerChanges += alienEvoBufferingGlowConsumerChange;
            int alienEvoNoopRenderBufferChange = AlienEvoNoopRenderBuffer1201.apply(node);
            alienEvoNoopRenderBufferChanges += alienEvoNoopRenderBufferChange;
            int alienEvoDynamicColorParticleRenderTypeChange = AlienEvoDynamicColorParticleRenderType1201.apply(node);
            alienEvoDynamicColorParticleRenderTypeChanges += alienEvoDynamicColorParticleRenderTypeChange;
            int alienEvoBoneAnchorsChange = AlienEvoBoneAnchors1201.apply(node);
            alienEvoBoneAnchorsChanges += alienEvoBoneAnchorsChange;
            int alienEvoBeamAbilityParticlesChange = AlienEvoBeamAbilityParticles1201.apply(node);
            alienEvoBeamAbilityParticlesChanges += alienEvoBeamAbilityParticlesChange;
            int alienEvoColoredProjectileRendererChange = AlienEvoColoredProjectileRenderer1201.apply(node);
            alienEvoColoredProjectileRendererChanges += alienEvoColoredProjectileRendererChange;
            int alienEvoSuperheroFlightControllerChange = AlienEvoSuperheroFlightController1201.apply(node);
            alienEvoSuperheroFlightControllerChanges += alienEvoSuperheroFlightControllerChange;
            int alienEvoLateEffectBuffersChange = AlienEvoLateEffectBuffers1201.apply(node);
            alienEvoLateEffectBuffersChanges += alienEvoLateEffectBuffersChange;
            viaCalls += alienEvoLateEffectBuffersChange;
            int alienEvoSlimeDecalMeshChange = AlienEvoSlimeDecalMesh1201.apply(node);
            alienEvoSlimeDecalMeshChanges += alienEvoSlimeDecalMeshChange;
            viaCalls += alienEvoSlimeDecalMeshChange;
            int alienEvoMolangChange = AlienEvoMolang1201.apply(node);
            alienEvoMolangCompatChanges += alienEvoMolangChange;
            if (AlienEvoStepHeight1201.isLegacyAccessor(node.name)) {
                mixinStats.mixinClasses++;
                mixinStats.dropped.add(node.name + " (replaced by the 1.21.1 STEP_HEIGHT attribute adapter)");
                mixinStats.droppedClasses.add(node.name);
            } else if (node.name.equals("net/habb/alienevo/mixin/MolangParserThreadSafetyMixin")) {
                // The 1.21.1 runtime in this profile does not provide GeckoLib's old
                // MolangParser package. Keep AlienEvo's other mixins, but don't load
                // this optional wrap-method hook against a class that is absent.
                mixinStats.mixinClasses++;
                mixinStats.dropped.add(node.name + " (optional GeckoLib MolangParser target is absent from the 1.21.1 runtime)");
                mixinStats.droppedClasses.add(node.name);
                alienEvoMolangMixinDropped++;
            } else {
                mixinResigned = Mixin1201.apply(node, srg, hierarchy, Mc1201Tables.get(), mixinStats, this::mapClass);
            }
            migrated.put(node, vertexBridges + mixinResigned + viaCalls + changed.total() + palladiumChanges + palladiumAddonPackChange
                    + palladiumWidgetButtonChange + palladiumMixinChange + palladiumCrossbowChange + palladiumCrossbowApiChange + palladiumLootChange
                    + palladiumAccessoryScreenChange + palladiumAddonPackCheckboxChange
                    + palladiumAdvancementWidgetChange + palladiumPowersScreenChange
                    + palladiumSelectionListChange + palladiumSuitStandChange
                    + palladiumTailoringScreenChange + palladiumSheepColorChange
                    + palladiumRendererRotationChange + palladiumRenderLayerChange + palladiumPlayerSkinChange
                    + palladiumPlayerSkinFetcherChange + palladiumCommandFunctionChange
                    + palladiumFlightHandlerChange + palladiumFlightTakeoffGraceChange + palladiumFlightStateTraceChange
                    + palladiumFlightInputTraceChange + palladiumCustomProjectileChange
                    + palladiumProjectileExplosionChange + palladiumCustomProjectileRendererChange
                    + palladiumCoreOverlayChange + palladiumCoreLightningMixinChange + alienEvoForgeEventChange
                    + alienEvoStepHeightChange + alienEvoMixinChange + alienEvoLegacyMixinChange + alienEvoVertexConsumerChange
                    + alienEvoBufferingGlowConsumerChange + alienEvoNoopRenderBufferChange
                    + alienEvoDynamicColorParticleRenderTypeChange + alienEvoBoneAnchorsChange
                    + alienEvoBeamAbilityParticlesChange + alienEvoSuperheroFlightControllerChange
                    + alienEvoMolangChange + alienEvoGeckoMixinChange + alienEvoGeckoRenderLayerChange + alienEvoGeckoExceptionChange);
        }
        if (mapper.authlibPropertyMethodReferences > 0) {
            result.notes.add("Authlib 1.20.1 Property JavaBean getters migrated to the 1.21.1 record accessors: "
                    + mapper.authlibPropertyMethodReferences + " method reference(s)");
        }
        if (alienEvoMolangMixinDropped > 0) {
            result.notes.add("Optional AlienEvo GeckoLib MolangParser thread-safety mixin skipped because its target class is not present in this 1.21.1 runtime");
        }
        if (alienEvoWorldGenChanges > 0) {
            result.notes.add("AlienEvo CampgroundTrailFeature now samples the candidate block's exact quart biome during feature generation, avoiding BiomeManager's jittered neighboring-chunk lookup: "
                    + alienEvoWorldGenChanges + " biome lookup(s)");
        }
        if (alienEvoVertexConsumerChanges > 0) {
            result.notes.add("AlienEvo flat loot-effect renderer migrated from the removed DefaultedVertexConsumer superclass to 1.21.1 VertexConsumer: "
                    + alienEvoVertexConsumerChanges + " bytecode change(s)");
        }
        if (alienEvoBufferingGlowConsumerChanges > 0) {
            result.notes.add("AlienEvo BufferingGlowConsumer now bridges VertexConsumer.addVertex and flushes recorded glow vertices after setNormal: "
                    + alienEvoBufferingGlowConsumerChanges + " bytecode change(s)");
        }
        if (alienEvoStepHeightChanges > 0) {
            result.notes.add("AlienEvo surf step-height access migrated to the 1.21.1 STEP_HEIGHT attribute; its step-height scaling mixin now targets LivingEntity.maxUpStep(): "
                    + alienEvoStepHeightChanges + " bytecode change(s)");
        }
        if (alienEvoLegacyMixinChanges > 0) {
            result.notes.add("AlienEvo tinted glint shader, RenderBuffers, rifle heat HUD and Whirlpool camera migrated to 1.21.1 renderer APIs: "
                    + alienEvoLegacyMixinChanges + " mixin class(es)");
        }
        if (alienEvoMixinChanges > 0) {
            result.notes.add("AlienEvo Minecraft render/shield mixin handler descriptors adapted for 1.21.1: "
                    + alienEvoMixinChanges + " handler(s)");
        }
        if (alienEvoGeckoRenderLayerChanges > 0) {
            result.notes.add("AlienEvo first-person AlienGeckoRenderLayer adapted to GeckoLib's handleAnimations partial-tick API: "
                    + alienEvoGeckoRenderLayerChanges + " call site(s)");
        }
        if (alienEvoGeckoRenderLayerModelChanges > 0) {
            result.notes.add("AlienEvo AlienGeckoRenderLayerModel.renderToBuffer adapted to GeckoLib's handleAnimations partial-tick API: "
                    + alienEvoGeckoRenderLayerModelChanges + " call site(s)");
        }
        if (alienEvoColoredProjectileRendererChanges > 0) {
            result.notes.add("AlienEvo ColoredProjectileRenderer EntityDimensions.height field access migrated to the public 1.21.1 record accessor: "
                    + alienEvoColoredProjectileRendererChanges + " field read(s)");
        }
        if (alienEvoSuperheroFlightControllerChanges > 0) {
            result.notes.add("AlienEvo SuperheroFlightController EntityDimensions.height field access migrated to the public 1.21.1 record accessor: "
                    + alienEvoSuperheroFlightControllerChanges + " field read(s)");
        }
        if (alienEvoNoopRenderBufferChanges > 0) {
            result.notes.add("AlienEvo NoopRenderBuffer$Noop supplies no-op VertexConsumer.addVertex(float,float,float), setColor(int,int,int,int), setUv(float,float), setUv1(int,int), setUv2(int,int), and setNormal(float,float,float) methods: "
                    + alienEvoNoopRenderBufferChanges + " method change(s)");
        }
        if (alienEvoDynamicColorParticleRenderTypeChanges > 0) {
            result.notes.add("AlienEvo DynamicColorParticleRenderType migrated from the 1.20.1 BufferBuilder-based ParticleRenderType.begin method to the 1.21.1 Tesselator.begin contract: "
                    + alienEvoDynamicColorParticleRenderTypeChanges + " method rewrite(s)");
        }
        if (alienEvoBoneAnchorsChanges > 0) {
            result.notes.add("AlienEvo BoneAnchors inverse-view rotation migrated to the 1.21.1 active camera rotation API: "
                    + alienEvoBoneAnchorsChanges + " call site(s)");
        }
        if (alienEvoBeamAbilityParticlesChanges > 0) {
            result.notes.add("AlienEvo BeamAbility particle parsing redirected through the client RegistryAccess-backed ParticleArgument bridge: "
                    + alienEvoBeamAbilityParticlesChanges + " call site(s)");
        }
        if (alienEvoLateEffectBuffersChanges > 0) {
            result.notes.add("AlienEvo LateEffectBuffers.flush migrated from RenderType.end(BufferBuilder, VertexSorting) to the 1.21.1 MeshData sort-and-draw path: "
                    + alienEvoLateEffectBuffersChanges + " bytecode rewrite(s)");
        }
        if (alienEvoSlimeDecalMeshChanges > 0) {
            result.notes.add("AlienEvo SlimeDecalRenderer.bake now skips an empty 1.21.1 MeshData result before close/upload: "
                    + alienEvoSlimeDecalMeshChanges + " null-result guard(s)");
        }
        if (alienEvoGeckoMixinChanges > 0) {
            result.notes.add("AlienEvo GeckoLib mixin descriptors adapted for GeckoLib 4.9 partial-tick and packed-color renderer signatures: "
                    + alienEvoGeckoMixinChanges + " mixin class(es)");
        }
        if (alienEvoGeckoExceptionChanges > 0) {
            result.notes.add("AlienEvo GeckoLib 4.9 catch migration: replaced the removed GeckoLibException with RuntimeException in AlienGeckoRenderLayer: "
                    + alienEvoGeckoExceptionChanges + " catch handler(s)");
        }
        if (alienEvoForgeEventChanges > 0) {
            result.notes.add("Native Forge event callbacks migrated to NeoForge tick phases and ResourceLocation GUI layers: "
                    + alienEvoForgeEventChanges + " bytecode rewrite(s)");
        }
        if (palladiumKubejsChanges > 0 || palladiumKubejsClassesDropped > 0) {
            result.notes.add("Palladium KubeJS 6 integration adapted for KubeJS 7: "
                    + palladiumKubejsChanges + " bytecode rewrite(s), "
                    + palladiumKubejsClassesDropped + " obsolete KubeJS 6 class(es) removed");
        }
        if (palladiumAddonPackChanges > 0) {
            result.notes.add("Palladium addon-pack repository adapted: FolderRepositorySource uses Minecraft's symlink validator; the discovery callback rebuilds immutable 1.21.1 PackLocationInfo/PackSelectionConfig with the legacy addonpack: ID prefix and required-selection setting: "
                    + palladiumAddonPackChanges + " constructor call(s)");
        }
        if (palladiumAddonPackCheckboxChanges > 0 || palladiumLegacyCheckboxClassesDropped > 0) {
            result.notes.add("Palladium AddonPackLogScreen filter checkboxes migrated to the 1.21.1 Checkbox builder; selection callbacks and log refresh retained: "
                    + palladiumAddonPackCheckboxChanges + " screen rewrite(s), "
                    + palladiumLegacyCheckboxClassesDropped + " obsolete nested CheckboxButton class(es) removed");
        }
        if (palladiumWidgetButtonChanges > 0) {
            result.notes.add("Palladium default button backgrounds migrated to 1.21.1 GUI sprites: "
                    + palladiumWidgetButtonChanges + " button class(es)");
        }
        if (palladiumCrossbowApiChanges > 0) {
            result.notes.add("Palladium AddonCrossbowItem and client charge-progress calls migrated to 1.21.1 ChargedProjectiles and CrossbowItem instance APIs: "
                    + palladiumCrossbowApiChanges + " class(es)");
        }
        if (palladiumCrossbowChanges > 0) {
            result.notes.add("Palladium custom crossbow ammo migrated to the 1.21.1 createProjectile hook; vanilla now handles the subsequent projectile launch: "
                    + palladiumCrossbowChanges + " mixin class(es)");
        }
        if (palladiumMixinChanges > 0) {
            result.notes.add("Palladium 1.21.1 compatibility adapters applied to "
                    + palladiumMixinChanges + " class(es); includes PlayerList scoreboard replay migration to PlayerScoreEntry and the 1.21.1 score packet, plus VibrationListener GameEvent Holder unwrapping; the obsolete Watcher render hook is omitted");
        }
        if (palladiumSuitStandChanges > 0) {
            result.notes.add("Palladium SuitStand migrated to the 1.21.1 SynchedEntityData builder lifecycle: "
                    + palladiumSuitStandChanges + " entity class(es)");
        }
        if (palladiumFlightHandlerChanges > 0) {
            result.notes.add("Palladium FlightHandler EntityDimensions.height field access migrated to the public 1.21.1 record accessor: "
                    + palladiumFlightHandlerChanges + " field read(s)");
        }
        if (palladiumFlightTakeoffGraceChanges > 0) {
            result.notes.add("Palladium FlightHandler now gives a newly activated grounded flyer up to six ticks to lift off, then preserves its original landing cancellation: "
                    + palladiumFlightTakeoffGraceChanges + " FlightHandler class(es)");
        }
        if (palladiumFlightStateTraceChanges > 0) {
            result.notes.add("Optional Palladium FlightHandler state tracing installed at setFlightType/tick/updateMovement: "
                    + palladiumFlightStateTraceChanges + " method(s)");
        }
        if (palladiumFlightInputTraceChanges > 0) {
            result.notes.add("Optional PalladiumCore InputEvent.Key callback tracing installed: "
                    + palladiumFlightInputTraceChanges + " handler method(s)");
        }
        if (palladiumCustomProjectileChanges > 0) {
            result.notes.add("Palladium CustomProjectile EntityDimensions.width field access migrated to the public 1.21.1 record accessor: "
                    + palladiumCustomProjectileChanges + " field read(s)");
        }
        if (palladiumProjectileExplosionChanges > 0) {
            result.notes.add("Palladium CustomProjectile explosion packet migrated to the 1.21.1 constructor using the originating Explosion's block interaction, particles and sound: "
                    + palladiumProjectileExplosionChanges + " constructor call(s)");
        }
        if (palladiumCustomProjectileRendererChanges > 0) {
            result.notes.add("Palladium CustomProjectileRenderer EntityDimensions.height field reads migrated to the public 1.21.1 record accessor: "
                    + palladiumCustomProjectileRendererChanges + " field read(s)");
        }
        if (palladiumCoreOverlayChanges > 0) {
            result.notes.add("PalladiumCore overlay registry verified against the Forge 1.20.1 RegisterGuiOverlaysEvent/ForgeGui shim, which forwards to NeoForge RegisterGuiLayersEvent/LayeredDraw.Layer: "
                    + palladiumCoreOverlayChanges + " overlay registry class(es)");
        }
        if (palladiumCoreLightningMixinChanges > 0) {
            result.notes.add("PalladiumCore LightningBoltMixin declares maxShiftBy=1 for its verified one-instruction "
                    + "INVOKE_ASSIGN shift after the second Level.getEntities call");
        }
        if (palladiumLootChanges > 0) {
            result.notes.add("Palladium loot-pool Gson deserialization migrated to NeoForge 1.21.1 loot codecs: "
                    + palladiumLootChanges + " manager class(es)");
        }
        if (ownUnit) {
            // an isolated library next to its native build registers the same ids as the native one: its deferred registers are not attached to the bus
            for (ClassNode node : nodes) {
                for (MethodNode m : node.methods) {
                    if (m.instructions == null) continue;
                    for (AbstractInsnNode in : m.instructions.toArray()) {
                        if (in instanceof org.objectweb.asm.tree.MethodInsnNode mi && mi.name.equals("register") && mi.desc.equals("(Lnet/neoforged/bus/api/IEventBus;)V")
                                && mi.owner.startsWith("net/neoforged/neoforge/registries/DeferredRegister") && mi.getOpcode() != org.objectweb.asm.Opcodes.INVOKESTATIC) {
                            m.instructions.set(mi, new org.objectweb.asm.tree.MethodInsnNode(org.objectweb.asm.Opcodes.INVOKESTATIC, "legacyconnector/v1_20_1/ForgeApi1201",
                                    "skipIsolatedRegister", "(Lnet/neoforged/neoforge/registries/DeferredRegister;Lnet/neoforged/bus/api/IEventBus;)V", false));
                        }
                    }
                }
            }
        }
        int modConfigSubclasses = ModConfigSubclass1201.apply(nodes);
        if (modConfigSubclasses > 0) result.notes.add("Subclass of ModConfig (final in NeoForge 1.21.1): " + modConfigSubclasses + " class(es) moved to LegacyModConfig; a getHandler override has no effect");
        ModConstructors1201.rememberInstances(nodes);
        int modCtors = ModConstructors1201.apply(nodes);
        if (modCtors > 0) result.notes.add("@Mod constructor taking FMLJavaModLoadingContext: a (IEventBus, ModContainer) constructor was generated for NeoForge");
        int subscribersMoved = Subscribers1201.apply(nodes);
        if (subscribersMoved > 0) result.notes.add("Event subscriber classes with instance handlers: " + subscribersMoved + " registered by the main class for their static handlers (Forge ignored the instance ones)");
        int mixinHelpers = MixinPrivateHelpers1201.apply(nodes);
        if (mixinHelpers > 0) result.notes.add("Mixins: " + mixinHelpers + " private helper method(s) renamed because another mixin of the mod declares the same method non-private (NeoForge's Mixin fails the target class when both merge)");
        Mixin1201.redirectStandIns(nodes, mixinStats);
        for (ClassNode node : nodes) {
            int foreign = ForeignMixinRef1201.apply(node, jarClasses, peerNames, McMembers1201::hasClass);
            if (foreign > 0) {
                migrated.merge(node, foreign, Integer::sum);
                result.notes.add("Mixin " + node.name.replace('/', '.') + " calls a mixin class of another mod that is not installed (Mixin 0.8.7 of NeoForge fails on that, Forge's 0.8.5 did not): " + foreign + " call(s) throw NoClassDefFoundError when run");
            }
        }
        if (!plan.isEmpty()) for (ClassNode node : nodes) isolate(node);
        if (ownUnit) for (ClassNode node : nodes) renameInjectorHandlers(node, VER.id().replaceAll("[^a-z0-9]", ""));
        // the soft link runs when every class of the jar has been migrated: references to the mod's own members are judged by their final declarations
        for (ClassNode node : nodes) {
            org.kylepitcock.legacyconnector.loader.transform.compat.JadeProviderCompat1201.apply(node);
            if (AlienEvoMolang1201.dropLegacyRollSinceClass(node.name)) {
                result.notes.add("Replaced AlienEvo's obsolete McLib roll_since function class with the GeckoLib 4.9 MathFunction.Factory bridge");
                continue;
            }
            if (PalladiumKubeJS1201.dropLegacyKubejsClass(node.name)) continue;
            dropDuplicateBridges(node, result);
            // two classes renamed onto one (TextureStitchEvent and its Post): the inner class entry would name the class as its own outer class, which the JVM rejects
            if (node.innerClasses != null) node.innerClasses.removeIf(ic -> ic.name.equals(ic.outerName));
            int softened = soft == null ? 0 : soft.apply(node);
            byte[] bytes;
            if (migrated.get(node) > 0 || softened == 2) {
                // the stack at branch targets changed: frames are computed again
                try {
                    ClassWriter writer = hierarchy.frameWriter();
                    node.accept(writer);
                    bytes = writer.toByteArray();
                } catch (RuntimeException ex) {
                    result.notes.add("Frames of " + node.name + " could not be recomputed (" + ex + "); the class keeps the old ones and may fail to verify");
                    ClassWriter writer = new ClassWriter(0);
                    node.accept(writer);
                    bytes = writer.toByteArray();
                }
            } else {
                ClassWriter writer = new ClassWriter(0);
                node.accept(writer);
                bytes = writer.toByteArray();
            }
            // a class of the jar that a table renames onto a class of the layer (Architectury's EventBuses): the layer's own copy is used, and a second one in this
            // jar would put the same package in two modules
            if (node.name.startsWith(Mc1201Tables.HELPER_PACKAGE.substring(0, Mc1201Tables.HELPER_PACKAGE.lastIndexOf("migrate/"))) && !ownClasses.contains(node.name)) continue;
            outClasses.put(node.name + ".class", bytes);
            result.classes++;
        }
        for (String standIn : mc.itemPredicateStandIns) {
            if (outClasses.putIfAbsent(standIn + ".class", ItemPredicateStandIn1201.generate(standIn)) == null) result.classes++;
        }
        if (alienEvoMolangCompatChanges > 0) {
            for (var helperClass : AlienEvoMolang1201.generateHelperClasses().entrySet()) {
                outClasses.put(helperClass.getKey(), helperClass.getValue());
                result.classes++;
            }
            result.notes.add("AlienEvo GeckoLib 4.8 MolangParser calls migrated to GeckoLib 4.9 MathParser/Variable, including the roll_since MathFunction factory; the special default/-default animation reset token is pre-registered as a neutral zero transform offset: "
                    + alienEvoMolangCompatChanges + " compatibility rewrite(s)");
        }
        if (soft != null && soft.stats.symbols() > 0) {
            result.notes.add("Soft link: " + soft.stats.summary() + " that 1.21.1 lacks were replaced by stand-ins (the mod loads, only the features using them fail; experimental.forge1201.softlink=false turns this off)");
            result.notes.addAll(soft.stats.lines());
            result.softLinked = soft.stats.symbols();
            result.softSymbols.addAll(soft.stats.symbolList());
            result.softMixinSymbols.addAll(soft.stats.mixinSymbols);
            if (!soft.stats.mixinSymbols.isEmpty()) {
                result.notes.add("Mixin warning: " + soft.stats.mixinSymbols.size() + " reference(s) inside mixin handler bodies do not exist in 1.21.1 and were replaced by stand-ins (that handler misbehaves or throws when it runs): "
                        + String.join(", ", soft.stats.mixinSymbols.stream().limit(12).map(x -> x.replace('/', '.')).toList()));
            }
        }
        if (soft != null) for (String u : soft.unfixable) result.notes.add("Soft link: class " + u.replace('/', '.') + " does not exist in 1.21.1; a mod class extending it cannot be stood in for and will not load");
        if (mc.total() > 0) result.notes.add("Minecraft 1.20.1 to 1.21.1 migration: " + mc);
        if (mc.widgetNarrationOverrides > 0) {
            result.notes.add("Minecraft 1.20.1 AbstractWidget.updateNarration() overrides migrated to the 1.21.1 updateWidgetNarration() hook: "
                    + mc.widgetNarrationOverrides + " widget class(es)");
        }
        if (mixinStats.mixinClasses > 0) result.notes.add("Mixins: " + mixinStats.summary());
        for (String d : mixinStats.dropped) result.notes.add("Mixin dropped, its target no longer exists in Minecraft 1.21.1: " + d);
        result.notes.addAll(mixinStats.repair.notes);
        if (rewrites > 0) result.notes.add(rewrites + " call site(s) rewritten for changed 1.21.1 signatures (ResourceLocation factories, event bus post, PalladiumCore renderer lookup, inventory entity preview)");
        if (stringsMapped > 0) result.notes.add(stringsMapped + " reflection string(s) with SRG names now use Mojang names");
        if (classStringsMapped > 0) result.notes.add(classStringsMapped + " class name string(s) (Class.forName) now name the 1.21.1 class or the layer's facade");

        Map<String, byte[]> outResources = new LinkedHashMap<>();
        Map<String, String> cfgRename = new HashMap<>();
        if (palladiumSuitStandChanges > 0) {
            result.notes.add("Palladium SuitStand migrated to the 1.21.1 SynchedEntityData.Builder lifecycle; DATA_CLIENT_FLAGS setup deferred until after the ArmorStand constructor: "
                    + palladiumSuitStandChanges + " entity class(es)");
        }
        if (illageAndSpillageRagnoChanges > 0) {
            result.notes.add("Illage and Spillage RagnoEntity initial stun health uses the legacy CRAZY=false value during SynchedEntityData builder initialization: "
                    + illageAndSpillageRagnoChanges + " entity class(es)");
        }
        if (palladiumRendererRotationChanges > 0) {
            result.notes.add("Palladium SuitStand/TrailSegment renderer setupRotations overrides and calls migrated to the 1.21.1 four-float signature with the legacy default scale: "
                    + palladiumRendererRotationChanges + " method/call site(s)");
        }
        if (palladiumAccessoryScreenChanges > 0) {
            result.notes.add("Palladium AccessoryScreen keeps its legacy lists/title/Done controls, skips the unused OptionsSubScreen body, passes Minecraft.options, suppresses the modern Screen background/blur hook while preserving super.render() widgets, and removes the legacy dirt-background layer: "
                    + palladiumAccessoryScreenChanges + " screen class(es)");
        }
        if (palladiumAdvancementWidgetChanges > 0) {
            result.notes.add("Palladium TreeAbilityWidget tooltip frame lookup migrated from removed AdvancementWidgetType#getIndex() to the preserved 1.21.1 enum order: "
                    + palladiumAdvancementWidgetChanges + " call site(s)");
        }
        if (palladiumPowersScreenChanges > 0) {
            result.notes.add("Palladium PowersScreen suppresses the modern Screen background/blur hook while preserving its custom contents: "
                    + palladiumPowersScreenChanges + " screen class(es)");
        }
        if (palladiumSelectionListChanges > 0) {
            result.notes.add("Palladium list widgets: " + palladiumSelectionListChanges
                    + " bytecode site(s) migrated (legacy x0 position fields to getX/setX, three legacy render preferences to 1.21.1 hooks, and verified no-op narration overrides)");
        }
        if (palladiumTailoringScreenChanges > 0) {
            result.notes.add("Palladium TailoringScreen removed its obsolete empty updateNarration() override, which conflicts with 1.21.1's final AbstractWidget implementation: "
                    + palladiumTailoringScreenChanges + " recipe-list class(es)");
        }
        if (palladiumSheepColorChanges > 0) {
            result.notes.add("Palladium SuitStand sheep-color calls migrated to 1.21.1 Sheep.getColor(DyeColor), preserving normalized RGB float arrays: "
                    + palladiumSheepColorChanges + " call site(s)");
        }
        if (palladiumRenderLayerChanges > 0) {
            result.notes.add("Palladium SuitStand RenderLayer color-copy call migrated from nine float arguments to the 1.21.1 six-float plus packed ARGB color overload: "
                    + palladiumRenderLayerChanges + " call site(s)");
        }
        if (palladiumGeckoAnimationChanges > 0) {
            result.notes.add("Palladium first-person GeckoRenderLayer adapted to GeckoLib's handleAnimations partial-tick API: "
                    + palladiumGeckoAnimationChanges + " call site(s)");
        }
        if (palladiumGeckoModelAnimationChanges > 0) {
            result.notes.add("Palladium GeckoRenderLayerModel inventory/player-entity preview adapted to GeckoLib's handleAnimations partial-tick API: "
                    + palladiumGeckoModelAnimationChanges + " call site(s)");
        }
        if (palladiumCommandFunctionChanges > 0) {
            result.notes.add("Palladium CommandAbility and EnergyBeamAbility command-function execution migrated to the 1.21.1 queued API: "
                    + palladiumCommandFunctionChanges + " call site(s)");
        }
        if (palladiumPlayerSkinChanges > 0) {
            result.notes.add("PalladiumCore player-skin lambda migrated in place from String to NeoForge PlayerSkin.Model; the original AddLayers callback and per-entity exception handling are preserved: "
                    + palladiumPlayerSkinChanges + " lambda(s)");
        }
        if (palladiumPlayerSkinFetcherChanges > 0) {
            result.notes.add("Palladium PlayerSkinFetcher migrated from the removed SkinTextureCallback to SkinManager.getOrLoad / CompletableFuture.whenComplete: "
                    + palladiumPlayerSkinFetcherChanges + " fetcher class(es)");
        }
        if (ownUnit) {
            String suffix = "_l" + VER.id().replaceAll("[^a-z0-9]", "");
            for (var e : other.entrySet()) {
                String n = e.getKey();
                if (n.indexOf('/') < 0 && n.endsWith(".json") && looksLikeMixinConfig(e.getValue())) cfgRename.put(n, SideBySide.mixinConfigName(n, suffix));
            }
        }
        for (var e : other.entrySet()) {
            String name = e.getKey();
            if (LegacyJarTransformer.isSignatureFile(name)) continue;
            // the config's refmap entry is removed (Mojang names); the file would be found by name for the native copy's config (same name) and break it
            if (ownUnit && name.indexOf('/') < 0 && name.endsWith("refmap.json")) continue;
            // multi-loader jars: Sinytra Connector would load the same jar a second time as a Fabric mod
            if (name.equals("fabric.mod.json") || name.equals("quilt.mod.json")) continue;
            byte[] data = e.getValue();
            if (name.startsWith("META-INF/jarjar/") || (name.startsWith("META-INF/jars/") && name.endsWith(".jar"))) {   // the metadata may name any path (Artifacts: META-INF/jars/)
                if (name.endsWith(".jar")) {
                    byte[] nested = nestedJar(name, data, result);
                    if (nested == null) continue;
                    data = nested;
                } else if (name.equals("META-INF/jarjar/metadata.json")) {
                    data = jarJarMetadata(new String(data, StandardCharsets.UTF_8)).getBytes(StandardCharsets.UTF_8);
                }
            }
            // a jar that ships both files (Terralith) is converted from mods.toml; a data pack with only neoforge.mods.toml pinning 1.20.x goes the same way
            if (name.equals("META-INF/neoforge.mods.toml") && other.containsKey("META-INF/mods.toml")) continue;
            if (name.equals("META-INF/mods.toml") || name.equals("META-INF/neoforge.mods.toml")) {
                // a manifest may list a config that lives in ANOTHER jar (Cataclysm lists the Lionfish API one): registering it here would register it twice
                List<String> ownConfigs = new ArrayList<>(mixinConfigs(manifest));
                ownConfigs.removeIf(c -> !other.containsKey(c));
                String toml = modsToml(new String(data, StandardCharsets.UTF_8), ownConfigs);
                if (!plan.isEmpty()) {
                    for (var c : cfgRename.entrySet()) toml = toml.replace("\"" + c.getKey() + "\"", "\"" + c.getValue() + "\"");
                    // a dependent that lists the library's mixin config in its manifest (Alex's Caves: MixinConfigs=citadel.mixins.json,...) must not register it
                    // a second time under the library's name: configs that are not resources of this jar are not its own
                    Matcher cm = Pattern.compile("\n\\[\\[mixins\\]\\]\\s*\nconfig\\s*=\\s*\"([^\"]+)\"\\s*\n").matcher(toml);
                    StringBuilder cleaned = new StringBuilder();
                    while (cm.find()) {
                        String config = cm.group(1);
                        cm.appendReplacement(cleaned, other.containsKey(config) || cfgRename.containsValue(config) ? Matcher.quoteReplacement(cm.group()) : "\n");
                    }
                    cm.appendTail(cleaned);
                    toml = cleaned.toString();
                    toml = plan.rewriteToml(VER, toml, ownIds);
                }
                outResources.put("META-INF/neoforge.mods.toml", toml.getBytes(StandardCharsets.UTF_8));
                continue;
            }
            if (name.equals("META-INF/accesstransformer.cfg")) data = accessTransformer(new String(data, StandardCharsets.UTF_8)).getBytes(StandardCharsets.UTF_8);
            else if (name.endsWith(".json") && looksLikeMixinConfig(data)) {
                String json = new String(data, StandardCharsets.UTF_8);
                if (!plan.isEmpty()) json = relocateMixinConfig(json, ownUnit);
                data = Mixin1201.config(json, mixinStats.droppedClasses, null).getBytes(StandardCharsets.UTF_8);
                name = cfgRename.getOrDefault(name, name);
            }
            outResources.put(name, data);
        }
        if (!plan.isEmpty()) {
            outResources = new LinkedHashMap<>(plan.rewriteResources(VER, outResources));
            if (ownUnit) dropDanglingProviders(outResources, outClasses.keySet());
            if (ownUnit) result.notes.add("Side-by-side library: mod id(s) " + ownIds + " load as separate unit(s), packages relocated under " + SideBySide.prefix(VER));
            else result.notes.add("Side-by-side: references to isolated libraries " + plan.units().stream().filter(u -> u.version() == VER).map(SideBySide.Unit::modId).toList() + " link to their relocated copies");
        }
        java.util.Set<String> openedMembers = PrivateAccess1201.lines(nodes, hierarchy);
        for (String c : shape.opened) openedMembers.add("public-f " + c);
        if (shape.converted > 0) result.notes.add("Class shape: " + shape.converted + " class(es) implementing BlockSource (a record in 1.21.1) now extend it and answer through their own getters");
        for (String u : shape.unconverted) result.notes.add("Class shape: " + u + " implements BlockSource (a record in 1.21.1) and extends another class; it cannot be converted and will not load");
        if (!openedMembers.isEmpty()) {
            byte[] existing = outResources.get("META-INF/accesstransformer.cfg");
            String text = existing == null ? "" : new String(existing, StandardCharsets.UTF_8);
            StringBuilder at = new StringBuilder(text);
            if (!text.isEmpty() && !text.endsWith("\n")) at.append('\n');
            at.append("# private game members this jar's code uses (Forge 1.20.1 opened them with its own transformers)\n");
            for (String line : openedMembers) at.append(line).append('\n');
            outResources.put("META-INF/accesstransformer.cfg", at.toString().getBytes(StandardCharsets.UTF_8));
            result.notes.add("Access transformer: " + openedMembers.size() + " private game member(s) or final game class(es) used by the code opened");
        }
        int alienEvoResourceChanges = PalladiumResourceCompat1201.apply(outResources);
        if (alienEvoResourceChanges > 0) {
            result.notes.add("AlienEvo compatibility rewrote present legacy script resources and/or inspected data and asset resources: "
                    + alienEvoResourceChanges + " resource file(s)");
        }
        if (PalladiumKubeJS1201.addPluginDiscoveryResource(outResources, outClasses.keySet())) {
            result.notes.add("Palladium KubeJS 7 plugin discovery entry added to kubejs.plugins.txt");
        }
        if (AlienEvoResourceCompat1201.removeUnreferencedHiddenCodePower(outResources, outClasses)) {
            result.notes.add("AlienEvo: removed the unreferenced hidden code_power_test resource; its generate_random/check_code types are not registered, while the real code system is handled by display_code");
        }
        if (AlienEvoResourceCompat1201.makeAdAstraDamageTypeOptional(outResources)) {
            result.notes.add("AlienEvo: made the Ad Astra oxygen damage-type tag optional; it is used when ad_astra:oxygen is registered and skipped when Ad Astra is absent");
        }
        if (AlienEvoResourceCompat1201.repairKineceleranKickStopPositionVector(outResources)) {
            result.notes.add("AlienEvo: removed the single malformed Kineceleran kick_stop armorHead.position channel whose vector contained easing names; valid rotation/easing data is preserved");
        }
        if (AlienEvoResourceCompat1201.repairUnshadedEntityShaderFor121(outResources)) {
            result.notes.add("AlienEvo: unshaded entity shader migrated to the 1.21.1 fog_distance(Position, FogShape) contract; obsolete IViewRotMat uniform removed");
        }
        if (AlienEvoResourceCompat1201.ensureAddonResourceRootMarker(outResources)) {
            result.notes.add("AlienEvo: added the 1.21.1 addon resource-root marker for its nonstandard addon/ asset tree");
        }
        // the data and resource packs: 1.21 folder names, recipe/loot/advancement/tag/model formats, forge: ids, pack.mcmeta (DataConverter1201)
        DataConverter1201.Stats dataStats = new DataConverter1201.Stats();
        outResources = new LinkedHashMap<>(DataConverter1201.convertAll(outResources, dataStats));
        if (dataStats.total() > 0) result.notes.add("Data and resources converted to the 1.21.1 formats: " + dataStats);
        int[] shaderFiles = {0};
        outResources = new LinkedHashMap<>(Shaders1201.convertAll(outResources, shaderFiles));
        if (shaderFiles[0] > 0) result.notes.add("Core shaders given the 1.20.1 fog_distance overload: " + shaderFiles[0] + " file(s)");
        FunctionConverter1201.Stats functionStats = new FunctionConverter1201.Stats();
        outResources = new LinkedHashMap<>(FunctionConverter1201.convertAll(outResources, functionStats));
        if (functionStats.changedFiles > 0) {
            String functionNote = "Legacy 1.20.1 command functions migrated: " + functionStats.changedFiles
                    + " function file(s), " + functionStats.rewrittenCommands + " command line(s)";
            if (functionStats.droppedIncompleteCommands > 0) {
                functionNote += "; " + functionStats.droppedIncompleteCommands + " incomplete actionless command line(s) replaced with explanatory comments";
            }
            result.notes.add(functionNote + ": " + functionStats.categories);
        }

        Manifest outManifest = LegacyJarTransformer.cleanManifest(manifest, jar);
        String originalSha = Provenance.sha256Hex(jar.existing());
        Provenance.addManifest(outManifest.getMainAttributes(), jar, originalSha);
        outResources.put(Provenance.RESOURCE, Provenance.json(jar, originalSha, LegacyJarTransformer.TRANSFORMER_VERSION));
        // dropped mixin injections made visible at run time: the runtime notes one line per mod in the degraded-behaviour summary (LegacyMixinPlugin)
        String droppedMixins = mixinStats.droppedSummary();
        if (droppedMixins != null) outResources.put("META-INF/legacyconnector/mixin-dropped.txt", droppedMixins.getBytes(StandardCharsets.UTF_8));
        LegacyJarTransformer.write(output, outManifest, outClasses, outResources);
        return result;
    }

    // ---- side-by-side libraries ---------------------------------------------------------------------------------------------

    private static final String MOD_DESC = "Lnet/neoforged/fml/common/Mod;";
    private static final String SUBSCRIBER_DESC = "Lnet/neoforged/fml/common/EventBusSubscriber;";

    /** Relocates string constants and annotation values that name isolated classes, and swaps the mod id of an isolated library's own annotations. */
    /**
     * Two classes of the old API that 1.21.1 merged (or a renamed return type) turn covariant bridge methods of a mod class into duplicates
     * ({@code CoreGeoBone getParent()} and {@code GeoBone getParent()} both became {@code GeoBone getParent()}): the JVM rejects the class
     * ("Duplicate method name ... with signature"). A synthetic/bridge duplicate is dropped, the declared method stays.
     */
    private static void dropDuplicateBridges(ClassNode node, LegacyJarTransformer.Result result) {
        int flags = org.objectweb.asm.Opcodes.ACC_BRIDGE | org.objectweb.asm.Opcodes.ACC_SYNTHETIC;
        java.util.Map<String, MethodNode> seen = new java.util.HashMap<>();
        java.util.List<MethodNode> drop = new java.util.ArrayList<>();
        for (MethodNode m : node.methods) {
            MethodNode first = seen.putIfAbsent(m.name + m.desc, m);
            if (first == null) continue;
            if ((m.access & flags) != 0 || (first.access & flags) == 0) {
                drop.add(m);
            } else {
                drop.add(first);
                seen.put(m.name + m.desc, m);
            }
        }
        if (drop.isEmpty()) return;
        node.methods.removeAll(drop);
        result.notes.add("Class " + node.name.replace('/', '.') + ": " + drop.size() + " duplicate bridge method(s) left by a renamed return type were dropped");
    }

    private void isolate(ClassNode node) {
        for (MethodNode m : node.methods) {
            if (m.instructions != null) {
                for (AbstractInsnNode in : m.instructions) {
                    if (in instanceof LdcInsnNode l && l.cst instanceof String s) {
                        String moved = plan.mapString(VER, s);
                        if (!moved.equals(s)) {
                            l.cst = moved;
                            continue;
                        }
                        // ModList.isLoaded("citadel") in a dependent asks about the isolated copy it is linked to
                        SideBySide.Unit u = plan.unit(VER, s.toLowerCase(java.util.Locale.ROOT));
                        AbstractInsnNode next = l.getNext();
                        if (u != null && !ownIds.contains(u.modId()) && next instanceof org.objectweb.asm.tree.MethodInsnNode mi
                                && mi.owner.equals("net/neoforged/fml/ModList")) l.cst = u.newId();
                    }
                }
            }
            annotations(m.visibleAnnotations);
            annotations(m.invisibleAnnotations);
        }
        for (org.objectweb.asm.tree.FieldNode f : node.fields) {
            if (f.value instanceof String s) f.value = plan.mapString(VER, s);
            annotations(f.visibleAnnotations);
            annotations(f.invisibleAnnotations);
        }
        annotations(node.visibleAnnotations);
        annotations(node.invisibleAnnotations);
    }

    private void annotations(List<org.objectweb.asm.tree.AnnotationNode> list) {
        if (list == null) return;
        for (var a : list) {
            String idKey = MOD_DESC.equals(a.desc) ? "value" : SUBSCRIBER_DESC.equals(a.desc) ? "modid" : null;
            annotationValues(a.values, idKey);
        }
    }

    @SuppressWarnings("unchecked")
    private void annotationValues(List<Object> values, String idKey) {
        if (values == null) return;
        for (int i = 0; i + 1 < values.size(); i += 2) {
            Object v = values.get(i + 1);
            if (v instanceof String s) {
                String moved = plan.mapString(VER, s);
                if (idKey != null && idKey.equals(values.get(i)) && ownIds.contains(s.toLowerCase(java.util.Locale.ROOT))) {
                    SideBySide.Unit u = plan.unit(VER, s.toLowerCase(java.util.Locale.ROOT));
                    if (u != null) moved = u.newId();
                }
                values.set(i + 1, moved);
            } else if (v instanceof List<?> l) {
                List<Object> copy = (List<Object>) l;
                for (int k = 0; k < copy.size(); k++) {
                    Object x = copy.get(k);
                    if (x instanceof String s) copy.set(k, plan.mapString(VER, s));
                    else if (x instanceof org.objectweb.asm.tree.AnnotationNode an) annotationValues(an.values, null);
                }
            } else if (v instanceof org.objectweb.asm.tree.AnnotationNode an) {
                annotationValues(an.values, null);
            }
        }
    }

    /**
     * Service files of an isolated library naming providers the jar does not contain (Citadel lists net.sourceforge.jaad..., which only its native
     * build has): the module system adds a provider's package to the automatic module, and the native copy exports the same package.
     */
    private static void dropDanglingProviders(Map<String, byte[]> resources, Set<String> classEntries) {
        for (String name : new ArrayList<>(resources.keySet())) {
            if (!name.startsWith("META-INF/services/")) continue;
            StringBuilder kept = new StringBuilder();
            for (String line : new String(resources.get(name), StandardCharsets.UTF_8).split("\\R")) {
                String t = line.strip();
                int hash = t.indexOf('#');
                if (hash >= 0) t = t.substring(0, hash).strip();
                if (t.isEmpty()) continue;
                if (classEntries.contains(t.replace('.', '/') + ".class")) kept.append(t).append('\n');
            }
            if (kept.length() == 0) resources.remove(name);
            else resources.put(name, kept.toString().getBytes(StandardCharsets.UTF_8));
        }
    }

    private static final String MIXIN_DESC = "Lorg/spongepowered/asm/mixin/Mixin;";

    /**
     * An isolated library's mixins merge into the same vanilla classes as the native copy's: two injector handlers with one name in one target fail the
     * class ("Critical injection failure"). The handlers (injector annotations from Mixin and MixinExtras) get a version suffix.
     */
    private static void renameInjectorHandlers(ClassNode node, String suffix) {
        if (node.invisibleAnnotations == null || node.invisibleAnnotations.stream().noneMatch(a -> MIXIN_DESC.equals(a.desc))) return;
        for (MethodNode m : node.methods) {
            if (m.name.startsWith("<") || !hasInjector(m.visibleAnnotations) && !hasInjector(m.invisibleAnnotations)) continue;
            m.name = m.name + "_l" + suffix;
        }
    }

    private static boolean hasInjector(List<org.objectweb.asm.tree.AnnotationNode> list) {
        if (list == null) return false;
        for (var a : list) {
            String d = a.desc;
            if (d.startsWith("Lorg/spongepowered/asm/mixin/injection/") && !d.contains("/At;") && !d.contains("/Slice;") && !d.contains("/Coerce;") && !d.contains("/Desc;")
                    && !d.contains("/Group;") && !d.contains("/Constant;")) return true;
            if (d.startsWith("Lcom/llamalad7/mixinextras/injector/")) return true;
        }
        return false;
    }

    /** A mixin config of this jar: its package and plugin class follow the relocation. */
    private String relocateMixinConfig(String json, boolean ownUnit) {
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            for (String key : new String[] {"package", "plugin"}) {
                if (root.has(key) && root.get(key).isJsonPrimitive()) root.addProperty(key, plan.mapString(VER, root.get(key).getAsString()));
            }
            // the native copy of the library injects into the same vanilla code: the isolated copy is applied after it (a lost injection is only logged)
            if (ownUnit) root.addProperty("priority", 2000);
            return root.toString();
        } catch (RuntimeException e) {
            return json;
        }
    }

    // ---- jar-in-jar ------------------------------------------------------------------------------------------------------------

    /** Nested libraries NeoForge 1.21.1 ships itself: a second (older) copy would split the module. */
    static boolean providedByHost(String path) {
        String n = path.substring(path.lastIndexOf('/') + 1).toLowerCase();
        return n.startsWith("mixinextras");
    }

    /**
     * A jar inside {@code META-INF/jarjar}: dropped when the host provides it (MixinExtras), translated when it is a Forge 1.20.1 mod of its own (SpectreLib,
     * Registrate...), kept otherwise. Null drops it.
     */
    private byte[] nestedJar(String path, byte[] data, LegacyJarTransformer.Result result) throws IOException {
        if (providedByHost(path)) {
            result.notes.add("Dropped nested " + path.substring(path.lastIndexOf('/') + 1) + " (NeoForge provides it)");
            return null;
        }
        Path in = Files.createTempFile("lc1201-in-", ".jar");
        Path out = Files.createTempFile("lc1201-out-", ".jar");
        try {
            Files.write(in, data);
            LegacyJar nested = LegacyJarInspector.inspect(in);
            if (nested == null || nested.version != LegacyVersion.V1_20_1) return data;
            new Forge1201Transformer(shim).sideBySide(plan).transform(nested, out, currentPeers);
            result.notes.add("Translated nested " + path.substring(path.lastIndexOf('/') + 1));
            return Files.readAllBytes(out);
        } finally {
            Files.deleteIfExists(in);
            Files.deleteIfExists(out);
        }
    }

    /** {@code META-INF/jarjar/metadata.json}: the entries of dropped nested jars go. */
    static String jarJarMetadata(String json) {
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            JsonArray jars = root.getAsJsonArray("jars");
            if (jars == null) return json;
            JsonArray kept = new JsonArray();
            for (JsonElement el : jars) {
                String path = el.getAsJsonObject().has("path") ? el.getAsJsonObject().get("path").getAsString() : "";
                if (!providedByHost(path)) kept.add(el);
            }
            root.add("jars", kept);
            return root.toString();
        } catch (RuntimeException e) {
            return json;
        }
    }

    /** Reflection by SRG name ({@code ObfuscationReflectionHelper.findField(Foo.class, "f_1_")}): the runtime has Mojang names. */
    /**
     * Class names in string constants follow the class renames: a mod that reaches Forge or a library only through reflection
     * ({@code Class.forName("net.minecraftforge.registries.ForgeRegistries")}, a Curios 5 interface 9.x dropped) gets the class the same reference in
     * bytecode would link to (the facade, the renamed library class). Names the renames leave alone are not touched.
     */
    static int mapClassNameStrings(ClassNode node, java.util.function.UnaryOperator<String> map) {
        int n = 0;
        for (MethodNode m : node.methods) {
            if (m.instructions == null) continue;
            for (AbstractInsnNode in : m.instructions) {
                if (!(in instanceof LdcInsnNode l) || !(l.cst instanceof String s) || s.length() < 5 || !DOTTED_CLASS.matcher(s).matches()) continue;
                String internal = s.replace('.', '/');
                String mapped = map.apply(internal);
                if (mapped == null || mapped.equals(internal)) continue;
                l.cst = mapped.replace('/', '.');
                n++;
            }
        }
        return n;
    }

    private int mapSrgStrings(ClassNode node) {
        int n = 0;
        for (MethodNode m : node.methods) {
            if (m.instructions == null) continue;
            for (AbstractInsnNode in : m.instructions) {
                if (in instanceof LdcInsnNode l && l.cst instanceof String s && s.length() > 3 && s.charAt(1) == '_' && SRG.matcher(s).matches()) {
                    String mojang = srg.get(s);
                    if (mojang != null) {
                        l.cst = mojang;
                        n++;
                    }
                }
            }
        }
        return n;
    }

    // ---- metadata and data -------------------------------------------------------------------------------------------------

    private static final Pattern KEY_LINE = Pattern.compile("^(\\s*)([A-Za-z_]+)(\\s*=\\s*)(.*)$");

    /** mods.toml to neoforge.mods.toml: same format; the loader, Minecraft and "forge" dependencies are retargeted, {@code mandatory} became {@code type}. */
    /** The mixin configs a Forge 1.20.1 jar names in its manifest ({@code MixinConfigs: a.mixins.json,b.mixins.json}); NeoForge wants them in the mods.toml. */
    static List<String> mixinConfigs(Manifest manifest) {
        String value = manifest == null ? null : manifest.getMainAttributes().getValue("MixinConfigs");
        List<String> out = new ArrayList<>();
        if (value != null) for (String c : value.split("[,\\s]+")) if (!c.isBlank()) out.add(c.strip());
        return out;
    }

    static String modsToml(String text) {
        return modsToml(text, List.of());
    }

    private static final Pattern INLINE_OWNER = Pattern.compile("^\\s*[\"']?([A-Za-z0-9_.\\-]+)[\"']?\\s*=\\s*\\[(.*)$");

    /**
     * The inline form {@code [dependencies]  "owner" = [ { modId = "forge", ... }, ... ]} (some jars write it) as the usual
     * {@code [[dependencies.owner]]} tables, which the retargeting below understands.
     */
    static String expandInlineDependencies(String text) {
        String[] lines = text.split("\\R", -1);
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < lines.length) {
            String line = lines[i];
            if (!line.strip().equals("[dependencies]")) {
                out.append(line).append('\n');
                i++;
                continue;
            }
            // the section runs to the next table header at the start of a line
            int j = i + 1;
            while (j < lines.length && !lines[j].strip().startsWith("[")) j++;
            StringBuilder body = new StringBuilder();
            for (int k = i + 1; k < j; k++) body.append(lines[k]).append('\n');
            StringBuilder converted = new StringBuilder();
            boolean ok = true;
            String owner = null;
            for (String l : body.toString().split("\n")) {
                String s = l.strip();
                if (s.isEmpty() || s.startsWith("#")) continue;
                Matcher o = INLINE_OWNER.matcher(l);
                if (owner == null && o.matches()) {
                    owner = o.group(1);
                    s = o.group(2).strip();
                }
                if (owner == null) { ok = false; break; }
                Matcher tables = Pattern.compile("\\{([^{}]*)\\}").matcher(s);
                while (tables.find()) {
                    converted.append("[[dependencies.").append(owner).append("]]\n");
                    for (String kv : splitTopLevel(tables.group(1))) if (!kv.isBlank()) converted.append(kv.strip()).append('\n');
                }
                if (s.contains("]") && !s.contains("{") || s.matches(".*}\\s*,?\\s*\\].*")) owner = null;
            }
            if (ok) {
                out.append(converted);
            } else {
                for (int k = i; k < j; k++) out.append(lines[k]).append('\n'); // not the shape we know: untouched
            }
            i = j;
        }
        return out.toString();
    }

    private static List<String> splitTopLevel(String s) {
        List<String> parts = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        char quote = 0;
        for (char c : s.toCharArray()) {
            if (quote != 0) {
                cur.append(c);
                if (c == quote) quote = 0;
            } else if (c == '"' || c == '\'') {
                quote = c;
                cur.append(c);
            } else if (c == ',') {
                parts.add(cur.toString());
                cur.setLength(0);
            } else cur.append(c);
        }
        parts.add(cur.toString());
        return parts;
    }

    static String modsToml(String text, List<String> mixinConfigs) {
        if (text.contains("[dependencies]")) text = expandInlineDependencies(text);
        // Repair dependency table owners for single-mod Forge jars that mistakenly name the owner "examplemod".
        String soleDeclaredModId = soleDeclaredModId(text);
        StringBuilder out = new StringBuilder("# Generated by Legacy Connector from the Forge 1.20.1 mods.toml\n");
        List<String> block = new ArrayList<>();
        boolean inDependency = false;
        boolean multi = false; // inside a ''' or """ string: its lines are text, whatever they look like
        for (String line : text.split("\\R", -1)) {
            boolean wasMulti = multi;
            if ((count(line, "'''") + count(line, "\"\"\"")) % 2 == 1) multi = !multi;
            if (wasMulti) {
                if (inDependency) block.add(line);
                else out.append(line).append('\n');
                continue;
            }
            String t = line.strip();
            if (t.startsWith("[")) {
                flushDependency(out, block, inDependency);
                block.clear();
                inDependency = t.startsWith("[[dependencies.");
                String header = line;
                if (inDependency && soleDeclaredModId != null) {
                    Matcher dependencyHeader = Pattern.compile("^(\\s*)\\[\\[dependencies\\.[^\\]]+\\]\\](\\s*(?:#.*)?)$").matcher(line);
                    if (dependencyHeader.matches()) {
                        header = dependencyHeader.group(1) + "[[dependencies." + soleDeclaredModId + "]]" + dependencyHeader.group(2);
                    }
                }
                out.append(inDependency ? "" : header).append(inDependency ? "" : "\n");
                if (inDependency) block.add(header);
                continue;
            }
            if (inDependency) {
                block.add(line);
                continue;
            }
            Matcher m = KEY_LINE.matcher(line);
            if (m.matches() && m.group(2).equals("displayTest")) continue; // removed in NeoForge
            if (m.matches() && m.group(2).equals("loaderVersion")) {
                out.append(m.group(1)).append("loaderVersion").append(m.group(3)).append("\"[1,)\"\n");
                continue;
            }
            out.append(line).append('\n');
        }
        flushDependency(out, block, inDependency);
        // a Forge mods.toml may already declare its [[mixins]] (NeoForge reads the table too): a second entry fails with "Decoration with key 'fabric-modId' already exists"
        Set<String> declared = new HashSet<>();
        Matcher declaredMixins = Pattern.compile("\\[\\[mixins\\]\\][^\\[]*?config\\s*=\\s*[\"']([^\"']+)[\"']", Pattern.DOTALL).matcher(text);
        while (declaredMixins.find()) declared.add(declaredMixins.group(1));
        for (String config : mixinConfigs) {
            if (!declared.contains(config)) out.append("\n[[mixins]]\nconfig=\"").append(config).append("\"\n");
        }
        return out.toString();
    }

    private static String soleDeclaredModId(String text) {
        List<String> ids = new ArrayList<>();
        boolean inMod = false;
        boolean multi = false;
        for (String line : text.split("\\R", -1)) {
            boolean wasMulti = multi;
            if ((count(line, "'''") + count(line, "\"\"\"")) % 2 == 1) multi = !multi;
            if (wasMulti) continue;
            String t = line.strip();
            if (t.startsWith("[")) {
                inMod = t.equals("[[mods]]");
                continue;
            }
            if (!inMod) continue;
            Matcher m = KEY_LINE.matcher(line);
            if (m.matches() && m.group(2).equals("modId")) {
                String id = m.group(4).trim().replaceAll("^[\\\"']|[\\\"']\\s*(#.*)?$", "");
                if (!id.isBlank()) ids.add(id);
            }
        }
        return ids.size() == 1 ? ids.get(0) : null;
    }

    private static int count(String s, String what) {
        int n = 0;
        for (int i = s.indexOf(what); i >= 0; i = s.indexOf(what, i + what.length())) n++;
        return n;
    }

    private static void flushDependency(StringBuilder out, List<String> block, boolean inDependency) {
        if (!inDependency || block.isEmpty()) return;
        String modId = null;
        for (String l : block) {
            Matcher m = KEY_LINE.matcher(l);
            if (m.matches() && m.group(2).equals("modId")) modId = m.group(4).replaceAll("^[\"']|[\"']\\s*(#.*)?$", "");
        }
        boolean wroteType = false;
        boolean hasType = block.stream().anyMatch(l -> {
            Matcher k = KEY_LINE.matcher(l);
            return k.matches() && k.group(2).equals("type");
        });
        for (String l : block) {
            Matcher m = KEY_LINE.matcher(l);
            if (!m.matches()) {
                out.append(l).append('\n');
                continue;
            }
            String key = m.group(2);
            if (key.equals("modId") && "forge".equals(modId)) out.append(m.group(1)).append("modId").append(m.group(3)).append("\"neoforge\"\n");
            else if (key.equals("versionRange") && "forge".equals(modId)) out.append(m.group(1)).append("versionRange").append(m.group(3)).append("\"[21.1,)\"\n");
            else if (key.equals("versionRange") && "minecraft".equals(modId)) out.append(m.group(1)).append("versionRange").append(m.group(3)).append("\"[1.21.1,1.22)\"\n");
            // other mods' 1.20.1 ranges ([1.20.1-x,1.21)) would reject their 1.21.1 versions: the dependency is kept, the range opened
            else if (key.equals("versionRange") && modId != null && !"minecraft".equals(modId) && !"forge".equals(modId)) out.append(m.group(1)).append("versionRange").append(m.group(3)).append("\"[0,)\"\n");
            else if (key.equals("mandatory") && hasType) continue; // both keys in one table: the file's own type stays (a second one is a TOML error)
            else if (key.equals("mandatory")) {
                out.append(m.group(1)).append("type").append(m.group(3)).append(m.group(4).strip().startsWith("true") ? "\"required\"" : "\"optional\"").append('\n');
                wroteType = true;
            } else out.append(l).append('\n');
        }
        if (!wroteType && block.stream().noneMatch(l -> l.strip().startsWith("type"))) out.append("type=\"required\"\n");
    }

    private static final Pattern AT_LINE = Pattern.compile("^(\\s*(?:public|protected|private|default)(?:[-+]f)?\\s+\\S+\\s+)([mf]_\\d+_)(.*)$");

    /** Forge access transformer: SRG member names to Mojang names (class names and descriptors are the same). */
    String accessTransformer(String text) {
        StringBuilder out = new StringBuilder();
        for (String line : text.split("\\R", -1)) {
            Matcher m = AT_LINE.matcher(line);
            if (m.matches() && srg.containsKey(m.group(2))) line = m.group(1) + srg.get(m.group(2)) + m.group(3);
            String gone = removedMember(line);
            if (gone != null) {
                AT_LOG.info("Dropped access transformer line for a member 1.21.1 no longer has: {}", gone);
                out.append("# dropped (no such member in 1.21.1): ").append(line.strip()).append('\n');
                continue;
            }
            out.append(line).append('\n');
        }
        return out.toString();
    }

    private static final org.slf4j.Logger AT_LOG = org.slf4j.LoggerFactory.getLogger("Legacy Connector");

    private static final Pattern AT_MEMBER = Pattern.compile("^\\s*(?:public|protected|private|default)(?:[-+]f)?\\s+([\\w.$]+)\\s+([^\\s#]+)\\s*(?:#.*)?$");

    /**
     * "class.member" of an access transformer line naming a member that the 1.21.1 class (known to the member index) does not declare, else null.
     * A line for a member the host lacks cannot be applied (NeoForge refuses it), and the mod's code that needed it cannot work either; the
     * code's own references are reported separately. Wildcards, class lines and classes the index does not know are kept.
     */
    static String removedMember(String line) {
        Matcher m = AT_MEMBER.matcher(line);
        if (!m.matches()) return null;
        String owner = m.group(1).replace('.', '/');
        String member = m.group(2);
        if (member.equals("*") || member.equals("*()") || member.startsWith("<")) return null;
        McMembers1201.Members known = McMembers1201.get(owner);
        if (known == null) return null;
        int paren = member.indexOf('(');
        boolean present;
        if (paren >= 0) present = known.methods().contains(member);
        else present = known.fields().stream().anyMatch(f -> f.startsWith(member + ":"));
        return present ? null : m.group(1) + "." + member;
    }

    private static boolean looksLikeMixinConfig(byte[] data) {
        if (data.length > 200_000) return false;
        String s = new String(data, StandardCharsets.UTF_8);
        return s.contains("\"package\"") && (s.contains("\"refmap\"") || s.contains("\"mixins\"") || s.contains("\"client\"") || s.contains("\"server\""));
    }

    /** Mixin refmaps translate Mojang names to SRG for production; 1.21.1 runs with Mojang names, which the annotations already use. */
    static String stripRefmap(String json) {
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            root.remove("refmap");
            return root.toString();
        } catch (RuntimeException e) {
            return json.replaceAll("\"refmap\"\\s*:\\s*\"[^\"]*\"\\s*,?", "");
        }
    }
}
