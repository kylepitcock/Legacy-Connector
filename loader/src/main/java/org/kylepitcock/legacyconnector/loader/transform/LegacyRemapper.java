package org.kylepitcock.legacyconnector.loader.transform;

import java.util.HashMap;
import java.util.Map;
import org.kylepitcock.legacyconnector.loader.LegacyVersion;
import org.kylepitcock.legacyconnector.loader.mapping.ForwardMembers;
import org.kylepitcock.legacyconnector.loader.mapping.ForwardRenames;
import org.kylepitcock.legacyconnector.loader.mapping.NotchNames;
import org.kylepitcock.legacyconnector.loader.mapping.McpMappings;
import org.kylepitcock.legacyconnector.loader.shim.ShimIndex;
import org.kylepitcock.legacyconnector.loader.synth.SynthDemand;
import org.objectweb.asm.commons.Remapper;

/**
 * Renames everything a legacy class references so that it links against the NeoForge 1.21.1 world:
 * <ul>
 *     <li>Minecraft / Forge / FML / LWJGL2 classes move under the version's shim prefix, or under its synth
 *     prefix when the hand-written shim lacks them (they are then generated, see {@code SynthJarBuilder});</li>
 *     <li>SRG member names become MCP names (the names the shim is written with);</li>
 *     <li>JDK and library classes removed since Java 8 are pointed at compat replacements;</li>
 *     <li>string constants that spell relocated class names or SRG ids are rewritten, so reflection keeps working.</li>
 * </ul>
 */
public final class LegacyRemapper extends Remapper {
    /** Classes removed from the JDK (or moved) since Java 8, mapped to replacements. Applies to every version. */
    static final Map<String, String> JDK_RELOCATIONS = Map.ofEntries(
            Map.entry("javax/xml/bind/DatatypeConverter", "org/kylepitcock/legacyconnector/compat/jdk/DatatypeConverter"),
            Map.entry("javax/xml/bind/annotation/adapters/HexBinaryAdapter", "org/kylepitcock/legacyconnector/compat/jdk/HexBinaryAdapter"),
            Map.entry("sun/misc/BASE64Encoder", "org/kylepitcock/legacyconnector/compat/jdk/BASE64Encoder"),
            Map.entry("sun/misc/BASE64Decoder", "org/kylepitcock/legacyconnector/compat/jdk/BASE64Decoder"),
            Map.entry("sun/reflect/Reflection", "org/kylepitcock/legacyconnector/compat/jdk/Reflection"),
            // JDK 9+: only the serialization constructors are left; mods built enum constants through newConstructorAccessor (Constructor.newInstance rejects enums)
            Map.entry("sun/reflect/ReflectionFactory", "org/kylepitcock/legacyconnector/compat/jdk/ReflectionFactory"),
            Map.entry("sun/reflect/ConstructorAccessor", "org/kylepitcock/legacyconnector/compat/jdk/ConstructorAccessor"),
            Map.entry("sun/reflect/FieldAccessor", "org/kylepitcock/legacyconnector/compat/jdk/FieldAccessor"),
            Map.entry("java/lang/Compiler", "org/kylepitcock/legacyconnector/compat/jdk/Compiler"),
            // Not exported since Java 9; mods constructed it instead of asking ImageIO.
            Map.entry("com/sun/imageio/plugins/png/PNGImageReader", "org/kylepitcock/legacyconnector/compat/jdk/PNGImageReader"),
            // ASM 5 -> 9: the Remapping*Adapter classes were replaced by *Remapper with the same constructors.
            Map.entry("org/objectweb/asm/commons/RemappingClassAdapter", "org/objectweb/asm/commons/ClassRemapper"),
            Map.entry("org/objectweb/asm/commons/RemappingMethodAdapter", "org/objectweb/asm/commons/MethodRemapper"),
            Map.entry("org/objectweb/asm/commons/RemappingFieldAdapter", "org/objectweb/asm/commons/FieldRemapper"),
            Map.entry("org/objectweb/asm/commons/RemappingAnnotationAdapter", "org/objectweb/asm/commons/AnnotationRemapper"),
            Map.entry("org/objectweb/asm/commons/RemappingSignatureAdapter", "org/objectweb/asm/commons/SignatureRemapper"),
            // JOML renamed its float matrix stack; legacy jars can bundle the old class but the host supplies JOML.
            Map.entry("org/joml/MatrixStackf", "org/kylepitcock/legacyconnector/compat/joml/MatrixStackf"),
            // Guava 17-21 -> 32: Objects.ToStringHelper moved to MoreObjects.
            Map.entry("com/google/common/base/Objects$ToStringHelper", "com/google/common/base/MoreObjects$ToStringHelper"),
            // commons-lang 2 was bundled with 1.7.10; only commons-lang3 ships today.
            // Scala's repackaged copy of the JDK's Arrays, which Java mods import by mistake (IDE completion); the Scala actors jar is gone
            Map.entry("scala/actors/threadpool/Arrays", "java/util/Arrays"),
            Map.entry("org/apache/commons/lang/WordUtils", "org/apache/commons/lang3/text/WordUtils"),
            // log4j's string helpers moved to the API jar (JourneyMap's version check)
            Map.entry("org/apache/logging/log4j/core/helpers/Strings", "org/apache/logging/log4j/util/Strings"),
            Map.entry("org/apache/logging/log4j/core/util/Strings", "org/apache/logging/log4j/util/Strings"),
            // commons-codec's Charsets constants are the JDK's StandardCharsets (same field names); not on every runtime.
            Map.entry("org/apache/commons/codec/Charsets", "java/nio/charset/StandardCharsets"));

    static final Map<String, String> JDK_PACKAGE_RELOCATIONS = Map.of(
            "jdk/nashorn/", "org/openjdk/nashorn/",
            "org/apache/commons/lang/", "org/apache/commons/lang3/",
            // log4j 2.0-beta9 (1.7.10) -> 2.x: the core helpers package became core.util.
            "org/apache/logging/log4j/core/helpers/", "org/apache/logging/log4j/core/util/");

    /** The package relocations as an array: {@link #map} runs for every type reference of every class, and iterating the map allocated an iterator each time. */
    private static final Map.Entry<String, String>[] JDK_PACKAGE_RELOCATION_LIST = JDK_PACKAGE_RELOCATIONS.entrySet().toArray(new Map.Entry[0]);

    private final LegacyVersion version;
    private final McpMappings mcp;
    /** Per-jar overrides, e.g. classes a mod bundles inside {@code net/minecraft/} that the shim does not own. */
    private final Map<String, String> overrides = new HashMap<>();
    /** {@code owner.srgName(.desc)} members left unrenamed because the readable name would collide in that class. */
    private final java.util.Set<String> keep = new java.util.HashSet<>();
    /** {@code owner.readableName+desc} of a mod's own method that shares its name with a mapped vanilla one. */
    private final java.util.Set<String> renameLocal = new java.util.HashSet<>();
    /** Declarations (owner.name+desc as written in the jar) renamed to {@code name$mod} because an inherited method the class calls ends up with the same final name. */
    private final java.util.Set<String> renameLocalRaw = new java.util.HashSet<>();

    private final ShimIndex shim;
    private final SynthDemand demand;
    private java.util.Set<String> localClasses = java.util.Set.of();
    private boolean recording = true;

    /** {@code shim} null disables synthesis (every legacy class is assumed to be hand-written). */
    public LegacyRemapper(LegacyVersion version, McpMappings mcp, ShimIndex shim, SynthDemand demand) {
        this.version = version;
        this.mcp = mcp;
        this.shim = shim;
        this.demand = demand;
        this.notch = version.numericIds() ? NotchNames.get(version.id()) : null;
        ForwardMembers table = version.forward() == null ? null : ForwardMembers.forVersion(version);
        this.members = table == null || table.isEmpty() ? null : table;
    }

    /** Names owned by this legacy jar set take precedence over an optional shim with the same binary name. */
    public void localClasses(java.util.Collection<String> classes) {
        this.localClasses = java.util.Set.copyOf(classes);
    }

    /** Member renames of a forward version (1.6.4 to 1.7.10 names), null for the others. */
    private final ForwardMembers members;

    /** The MCP name of a (possibly notch-named) legacy class, as the forward tables and the 1.6.4 hierarchy data use them. */
    private String legacyClass(String name) {
        if (notch != null && name.indexOf('/') < 0 && !notchLocals.containsKey(name)) {
            String mcpName = notch.mcpClass(name);
            if (mcpName != null) return mcpName;
        }
        return name;
    }

    /** Supertypes of a class the 1.6.4 hierarchy data does not know: the jar's own classes. */
    private String[] localSupers(String name) {
        String[] up = notchLocals.get(name);
        if (up == null) return null;
        String[] out = new String[up.length];
        for (int i = 0; i < up.length; i++) out[i] = up[i] == null ? null : legacyClass(up[i]);
        return out;
    }

    /** A descriptor with notch class names replaced by MCP names, the form the forward tables use. */
    private String legacyDesc(String desc) {
        String d = notchDesc(desc);
        return version.flatNames() && d.contains("net/minecraft/src/") ? flatDesc(d) : d;
    }

    private String notchDesc(String desc) {
        if (notch == null || !hasBareClass(desc)) return desc;
        StringBuilder out = new StringBuilder(desc.length() + 16);
        for (int i = 0; i < desc.length(); i++) {
            char ch = desc.charAt(i);
            out.append(ch);
            if (ch == 'L') {
                int end = desc.indexOf(';', i);
                if (end < 0) break;
                out.append(legacyClass(desc.substring(i + 1, end))).append(';');
                i = end;
            }
        }
        return out.toString();
    }

    /** A descriptor with flat {@code net/minecraft/src} names (1.4.7) replaced by the packaged names the forward tables use. */
    private String flatDesc(String desc) {
        StringBuilder out = new StringBuilder(desc.length() + 16);
        for (int i = 0; i < desc.length(); i++) {
            char ch = desc.charAt(i);
            out.append(ch);
            if (ch == 'L') {
                int end = desc.indexOf(';', i);
                if (end < 0) break;
                out.append(ForwardRenames.flat(version, desc.substring(i + 1, end))).append(';');
                i = end;
            }
        }
        return out.toString();
    }

    private static boolean hasBareClass(String desc) {
        for (int i = 0; i < desc.length(); i++) {
            if (desc.charAt(i) == 'L') {
                int end = desc.indexOf(';', i);
                if (end < 0) return false;
                int slash = desc.indexOf('/', i);
                if (slash < 0 || slash > end) return true;
                i = end;
            }
        }
        return false;
    }

    /**
     * Supertypes ({@code [super, interfaces...]}) of the jar's own classes, so a notch-named member inherited through a mod class is found.
     * Only 1.6.4 uses it (see {@link NotchNames}); a jar's own default-package class named like a notch class is not renamed.
     */
    private java.util.Map<String, String[]> notchLocals = java.util.Map.of();
    private final NotchNames notch;

    public void notchLocals(java.util.Map<String, String[]> locals) {
        this.notchLocals = locals;
        this.localMethods = java.util.Map.of();
        this.inheritedRenames.clear();
    }

    /** Overridable methods ({@code name+desc}, not private/static/constructors) each of the jar's own classes declares, for {@link #notchMethod}. */
    private java.util.Map<String, java.util.Set<String>> localMethods = java.util.Map.of();
    private final java.util.Map<String, String> inheritedRenames = new java.util.concurrent.ConcurrentHashMap<>();

    public void localMethods(java.util.Map<String, java.util.Set<String>> methods) {
        this.localMethods = methods;
        this.inheritedRenames.clear();
    }

    /**
     * The final name of a method of a notch-named jar. A jar's own base class can declare the method a subclass overrides from Minecraft
     * (Thermal Expansion's abstract TileTeleportRoot.b() returns null; TileTeleportItem.b() is IInventory.getInvName, forwarded to
     * getInventoryName): the subclass's declaration gets the new name, so the base class's declaration and every call through it must get it
     * too, or the call reaches the base method (null name, NPE in the GUI). Resolved through the declaring class's local subclasses.
     */
    private String methodName(String owner, String name, String desc) {
        String direct = methodNameOf(owner, name, desc);
        if (!direct.equals(name) || localMethods.isEmpty() || name.startsWith("<") || name.startsWith("func_")) return direct;
        String key = owner + "." + name + desc;
        String cached = inheritedRenames.get(key);
        if (cached != null) return cached.isEmpty() ? direct : cached;
        String found = inheritedRename(owner, name, desc);
        inheritedRenames.put(key, found == null ? "" : found);
        return found == null ? direct : found;
    }

    private String methodNameOf(String owner, String name, String descriptor) {
        if (notch != null && !name.startsWith("func_")) {
            String srg = notch.method(owner, name, descriptor, notchLocals);
            if (srg != null) name = srg;
        }
        String readable = mcp.method(name);
        if (members != null) return members.method(legacyClass(owner), readable, legacyDesc(descriptor), this::localSupers);
        return readable;
    }

    private String inheritedRename(String owner, String name, String desc) {
        String member = name + desc;
        String top = declaringLocal(owner, member, 0);
        if (top == null) return null;
        // the topmost local declaration: every class below it that declares the method overrides it, siblings included
        for (int guard = 0; guard < 24; guard++) {
            String above = null;
            String[] up = notchLocals.get(top);
            if (up != null) for (String s : up) if ((above = declaringLocal(s, member, 0)) != null) break;
            if (above == null) break;
            top = above;
        }
        for (String candidate : notchLocals.keySet()) {
            java.util.Set<String> declared = localMethods.get(candidate);
            boolean declares = declared != null && declared.contains(member);
            if (!candidate.equals(top) && !isLocalSubtype(candidate, top, 0)) continue;
            // a subclass that declares nothing still implements the Minecraft interface through the method it inherits (Railcraft's
            // RailcraftTileEntity.a_(EntityPlayer) is IInventory.isUseableByPlayer of TileMultiBlockInventory, which inherits it)
            if (!declares && candidate.equals(top)) continue;
            String renamed = methodNameOf(candidate, name, desc);
            if (!renamed.equals(name)) return renamed;
        }
        return null;
    }

    private String declaringLocal(String cls, String member, int depth) {
        if (cls == null || depth > 24) return null;
        java.util.Set<String> declared = localMethods.get(cls);
        if (declared != null && declared.contains(member)) return cls;
        String[] up = notchLocals.get(cls);
        if (up == null) return null;
        for (String s : up) {
            String r = declaringLocal(s, member, depth + 1);
            if (r != null) return r;
        }
        return null;
    }

    private boolean isLocalSubtype(String cls, String ancestor, int depth) {
        if (cls == null || depth > 24) return false;
        String[] up = notchLocals.get(cls);
        if (up == null) return false;
        for (String s : up) {
            if (ancestor.equals(s) || isLocalSubtype(s, ancestor, depth + 1)) return true;
        }
        return false;
    }

    public void override(String from, String to) {
        overrides.put(from, to);
    }

    /** Maps a jar-owned class into the shared synth namespace without asking the synth jar to generate a duplicate. */
    public void provideSynthClass(String from, String to) {
        overrides.put(from, to);
        if (demand != null) demand.provideClass(to);
    }

    /** A default-package class of another jar, which that jar moved to {@code to}; vanilla (notch) and ModLoader names are not taken for it. */
    public void peerDefaultPackage(String from, String to) {
        if (MODLOADER_CLASSES.contains(from) || (notch != null && notch.mcpClass(from) != null)) return;
        overrides.putIfAbsent(from, to);
    }

    /** Packages that jars of several legacy versions define (see {@link CrossVersionPackages}). */
    private CrossVersionPackages crossVersion = CrossVersionPackages.NONE;

    public void crossVersion(CrossVersionPackages crossVersion) {
        this.crossVersion = crossVersion;
    }

    /**
     * Mods that copied Minecraft code can declare both {@code field_70925_g} and their own {@code isShaking}; renaming
     * the SRG member would produce a duplicate (ClassFormatError). Such members keep their SRG name in that class.
     */
    public void preventCollisions(org.objectweb.asm.tree.ClassNode original) {
        preventInheritedCallCollisions(original);
        java.util.Map<String, java.util.List<String>> fields = new HashMap<>();
        for (var f : original.fields) fields.computeIfAbsent(readableField(original.name, f.name) + ":" + f.desc, k -> new java.util.ArrayList<>()).add(f.name);
        fields.values().forEach(names -> {
            if (names.size() > 1) for (String n : names) if (!readableField(original.name, n).equals(n)) keep.add(original.name + "." + n);
        });
        if (members != null) {
            // A forward rename (1.5.2 Entity.getEntityName to 1.7.10 getCommandSenderName) must not collide with a method the class declares under
            // the new name already (1.5.2 mods implement both; the two merged in 1.7.10): the class keeps its old name, calls through it too.
            java.util.Set<String> declaredReadable = new java.util.HashSet<>();
            for (var m : original.methods) declaredReadable.add(readable(original.name, m.name, m.desc) + m.desc);
            for (var m : original.methods) {
                String readable = readable(original.name, m.name, m.desc);
                if (readable.startsWith("func_") || readable.startsWith("<")) continue;
                String forwarded = members.method(legacyClass(original.name), readable, legacyDesc(m.desc), this::localSupers);
                if (!forwarded.equals(readable) && declaredReadable.contains(forwarded + m.desc)) keep.add(original.name + "." + m.name + m.desc);
            }
        }
        java.util.Map<String, java.util.List<String>> methods = new HashMap<>();
        for (var m : original.methods) methods.computeIfAbsent(readable(original.name, m.name, m.desc) + m.desc, k -> new java.util.ArrayList<>()).add(m.name);
        methods.forEach((key, names) -> {
            if (names.size() > 1) for (String n : names) if (!readable(original.name, n, key.substring(key.indexOf('('))).equals(n)) keep.add(original.name + "." + n + key.substring(key.indexOf('(')));
        });
        if (members != null) {
            // a forward rename (getEntityName -> getCommandSenderName) onto a method the class declares itself, or two renames onto one name, would duplicate it
            java.util.Map<String, java.util.List<org.objectweb.asm.tree.MethodNode>> byTarget = new HashMap<>();
            for (var m : original.methods) {
                String readable = readable(original.name, m.name, m.desc);
                String mapped = members.method(legacyClass(original.name), readable, legacyDesc(m.desc), this::localSupers);
                byTarget.computeIfAbsent(mapped + m.desc, k -> new java.util.ArrayList<>()).add(m);
            }
            byTarget.forEach((key, list) -> {
                if (list.size() < 2) return;
                String target = key.substring(0, key.indexOf('('));
                boolean declaresTarget = list.stream().anyMatch(m -> readable(original.name, m.name, m.desc).equals(target));
                boolean first = true;
                for (var m : list) {
                    if (readable(original.name, m.name, m.desc).equals(target)) continue; // the declaration that already has the target name stays
                    if (!declaresTarget && first) { first = false; continue; } // one of the renamed ones may take the name
                    keep.add(original.name + "." + m.name + m.desc);
                }
            });
        }
    }

    /**
     * A class that declares {@code getMaximumHomeDistance()} under its readable name (a mod compiled partly with MCP
     * names) and calls the inherited vanilla method through its SRG name {@code func_110174_bM} means two different
     * methods; renaming the SRG call would make it call itself. The class's own method is renamed instead (declaration
     * and the references the jar makes to it), so the SRG call still reaches the vanilla method.
     */
    private void preventInheritedCallCollisions(org.objectweb.asm.tree.ClassNode original) {
        preventForwardedCallCollisions(original);
        java.util.Set<String> declared = new java.util.HashSet<>();
        for (var m : original.methods) if (mcp.method(m.name).equals(m.name)) declared.add(m.name + m.desc);
        if (declared.isEmpty()) return;
        for (var m : original.methods) {
            if (m.instructions == null) continue;
            for (var insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof org.objectweb.asm.tree.MethodInsnNode call && call.owner.equals(original.name) && call.name.startsWith("func_")) {
                    String readable = mcp.method(call.name);
                    // a forward version renames some SRG names itself (1.6.4 func_110174_bM -> getMaximumHomeDistance): the final name counts
                    if (members != null) readable = members.method(legacyClass(original.name), readable, legacyDesc(call.desc), this::localSupers);
                    if (!readable.equals(call.name) && declared.contains(readable + call.desc)) {
                        renameLocal.add(original.name + "." + readable + call.desc);
                    }
                }
            }
        }
    }

    /**
     * A class that declares a method AND calls an inherited method of another name on itself, where both end up with the same name once the
     * notch/SRG/forward renames are applied, would call itself (The Lion King's quiver: {@code e()} = IInventory.onInventoryChanged calls
     * {@code c()} = WorldSavedData.markDirty, both {@code markDirty()} in the 1.7.10 shim: StackOverflowError). The declaration is renamed
     * locally ({@code $mod}) so the call reaches the inherited method.
     */
    private void preventForwardedCallCollisions(org.objectweb.asm.tree.ClassNode original) {
        java.util.Set<String> declaredRaw = new java.util.HashSet<>();
        for (var m : original.methods) declaredRaw.add(m.name + m.desc);
        for (var m : original.methods) {
            if (m.instructions == null) continue;
            for (var insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (!(insn instanceof org.objectweb.asm.tree.MethodInsnNode call) || !call.owner.equals(original.name)
                        || call.getOpcode() == org.objectweb.asm.Opcodes.INVOKESPECIAL || call.name.startsWith("<")
                        || declaredRaw.contains(call.name + call.desc)) continue;
                String callFinal = finalMethodName(original.name, call.name, call.desc);
                for (var d : original.methods) {
                    if (d.name.startsWith("<") || !d.desc.equals(call.desc) || d.name.equals(call.name)) continue;
                    if (finalMethodName(original.name, d.name, d.desc).equals(callFinal)) renameLocalRaw.add(original.name + "." + d.name + d.desc);
                }
            }
        }
    }

    private String finalMethodName(String owner, String name, String desc) {
        String readable = readable(owner, name, desc);
        return members == null ? readable : members.method(legacyClass(owner), readable, legacyDesc(desc), this::localSupers);
    }

    /** The readable (MCP) name of a method a class declares, as {@link #mapMethodName} will produce it (a notch-named jar's declarations go through the notch table first). */
    private String readable(String owner, String name, String desc) {
        if (notch != null && !name.startsWith("func_")) {
            String srg = notch.method(owner, name, desc, notchLocals);
            if (srg != null) name = srg;
        }
        return mcp.method(name);
    }

    private String readableField(String owner, String name) {
        if (notch != null && !name.startsWith("field_")) {
            String srg = notch.field(owner, name, notchLocals);
            if (srg != null) name = srg;
        }
        return mcp.field(name);
    }

    public LegacyVersion version() {
        return version;
    }

    /**
     * Suffix {@link Living152ClassRemapper} puts on an {@code EntityLiving} reference that must stay the real 1.7.10 {@code EntityLiving} in a 1.5.2 jar
     * (the superclass of a mod entity, {@code super.} calls); every other use of it becomes {@code EntityLivingBase} (see {@link LivingCasts152}).
     */
    static final String LIVING_KEEP = "$mcc152keep";

    /** True for the class a 1.5.2 jar calls {@code EntityLiving} (also under its obfuscated name). */
    boolean isLiving152(String internalName) {
        return (version == LegacyVersion.V1_5_2 || version == LegacyVersion.V1_4_7) && internalName != null && "net/minecraft/entity/EntityLiving".equals(ForwardRenames.flat(version, legacyClass(internalName)));
    }

    @Override
    public String map(String internalName) {
        if (internalName.endsWith(LIVING_KEEP)) return version.linkPrefix() + "net/minecraft/entity/EntityLiving";
        String o = overrides.get(internalName);
        if (o != null) return o;
        if (notch != null && internalName.indexOf('/') < 0 && !notchLocals.containsKey(internalName)) {
            String mcp = notch.mcpClass(internalName);
            if (mcp != null) return map(mcp);
        }
        if (version == LegacyVersion.V1_12_2 && !mappingString && internalName.indexOf('/') < 0 && !bareLocals.contains(internalName)) {
            // FML's runtime remapper also renamed obfuscated class names a mod's bytecode used (Mouse Tweaks' "bmg.class" is GuiContainer)
            String mcp = NotchNames.get(version.id()).mcpClass(internalName);
            if (mcp != null) return map(mcp);
        }
        if (internalName.indexOf('/') < 0 && MODLOADER_CLASSES.contains(internalName) && !notchLocals.containsKey(internalName)) {
            // ModLoader's classes are not obfuscated; a reobfuscated jar names them in the default package (mod_X extends BaseMod)
            return map("net/minecraft/src/" + internalName);
        }
        String jdk = JDK_RELOCATIONS.get(internalName);
        if (jdk != null) return jdk;
        for (Map.Entry<String, String> e : JDK_PACKAGE_RELOCATION_LIST) {
            if (internalName.startsWith(e.getKey())) return e.getValue() + internalName.substring(e.getKey().length());
        }
        // Optional legacy APIs outside Minecraft/Forge can still have a connector-owned side-by-side shim
        // (for example, Patchouli's 1.12 API). Keep those classes version-isolated and link legacy callers to
        // the shim instead of an absent or incompatible class in the modern dependency.
        if (!localClasses.contains(internalName) && shim != null && shim.contains(version.shimPrefix() + internalName)) {
            return version.shimPrefix() + internalName;
        }
        if (LegacyVersion.isRelocatedRoot(internalName) || relocatedForVersion(internalName)) return relocate(internalName);
        if (version == LegacyVersion.V1_12_2) {
            String sideBySide = org.kylepitcock.legacyconnector.loader.SideBySide.current().mapClass(version, internalName);
            if (sideBySide != null) return sideBySide;
        }
        String moved = crossVersion.map(version, internalName);
        if (moved != null) return moved;
        // String literals keep keyword segments: "class.insecta" (Forestry) is an id, not a package.
        return mappingString ? internalName : renameKeywordPackages(internalName);
    }

    private boolean mappingString;

    /** The default-package classes of a 1.12.2 jar and its peers: they are the mods' own, whatever their names. */
    private java.util.Set<String> bareLocals = java.util.Set.of();

    public void bareLocals(java.util.Set<String> names) {
        this.bareLocals = names;
    }

    /** Map a Scala package owner without treating the package itself as a required class. */
    String mapScalaPackage(String internalName) {
        if (localClasses.contains(internalName) || localClasses.contains(internalName + "$")
                || !org.kylepitcock.legacyconnector.loader.synth.LegacyHierarchyData.forVersion(version).isPackageOnly(internalName)) {
            return map(internalName);
        }
        boolean wasRecording = recording;
        recording = false;
        try {
            return map(internalName);
        } finally {
            recording = wasRecording;
        }
    }

    /** The ModLoader emulation classes a reobfuscated 1.4.x jar references by their bare names (see {@code legacyconnector/v1_6_4/net/minecraft/src}). */
    private static final java.util.Set<String> MODLOADER_CLASSES = java.util.Set.of("BaseMod", "ModLoader", "MLProp", "TradeEntry", "ModTextureStatic",
            "ModTextureAnimation", "EntityRendererProxy");

    private static final java.util.Set<String> JAVA_KEYWORDS = java.util.Set.of(
            "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class", "const", "continue",
            "default", "do", "double", "else", "enum", "extends", "final", "finally", "float", "for", "goto", "if",
            "implements", "import", "instanceof", "int", "interface", "long", "native", "new", "package", "private",
            "protected", "public", "return", "short", "static", "strictfp", "super", "switch", "synchronized", "this",
            "throw", "throws", "transient", "try", "void", "volatile", "while", "true", "false", "null", "_");

    /**
     * Kotlin and Scala mods can use Java keywords as package names ({@code ejektaflex.bountiful.api.enum}); the JVM
     * accepts them but module resolution rejects the whole jar ("enum is not a Java identifier"), which stops the
     * launch. Such segments get a {@code _} suffix; every legacy jar is remapped the same way, so references between
     * mods stay consistent.
     */
    static String renameKeywordPackages(String internalName) {
        String known = KEYWORD_RENAMES.get(internalName);
        if (known != null) return known;
        String renamed = renameKeywordPackagesUncached(internalName);
        KEYWORD_RENAMES.put(internalName, renamed);
        return renamed;
    }

    /** The answer is a function of the name, which comes up once per reference (substrings per segment each time): kept. */
    private static final java.util.concurrent.ConcurrentHashMap<String, String> KEYWORD_RENAMES = new java.util.concurrent.ConcurrentHashMap<>();

    private static String renameKeywordPackagesUncached(String internalName) {
        int end = internalName.lastIndexOf('/');
        if (end < 0) return internalName;
        StringBuilder out = null;
        int start = 0;
        while (start < end) {
            int slash = internalName.indexOf('/', start);
            String segment = internalName.substring(start, slash);
            if (JAVA_KEYWORDS.contains(segment)) {
                if (out == null) out = new StringBuilder(internalName.length() + 4).append(internalName, 0, start);
                out.append(segment).append("_/");
            } else if (out != null) {
                out.append(segment).append('/');
            }
            start = slash + 1;
        }
        return out == null ? internalName : out.append(internalName, end + 1, internalName.length()).toString();
    }

    /**
     * Names relocated into the shim (or the synthesized API) for this version only, on top of {@link LegacyVersion#isRelocatedRoot}.
     * A jar that bundles such a class itself (a Beta library shipping TWL) keeps its copy under its private root unless the shim has
     * the class (see {@code LegacyJarTransformer.relocateBundled}); otherwise the jar and the synthesized-API jar would both export the
     * package and the module layer refuses to boot (#220).
     */
    boolean relocatedForVersion(String internalName) {
        // 1.12.2 mods enable GL debug output with LWJGL 2's callback object (OpenModsLib, RenderLib); the shim adapts it onto LWJGL 3's
        if (version == LegacyVersion.V1_12_2 && internalName.startsWith("org/lwjgl/opengl/")) {
            String n = internalName.indexOf('$') < 0 ? internalName : internalName.substring(0, internalName.indexOf('$'));
            if (n.equals("org/lwjgl/opengl/KHRDebug") || n.equals("org/lwjgl/opengl/KHRDebugCallback") || n.equals("org/lwjgl/opengl/GL43")) return true;
        }
        // LWJGL 2's GLSync-typed sync objects (MCHeli): LWJGL 3 uses long handles, the shim wraps them (1.4.7 to 1.7.10 only)
        if ((version == LegacyVersion.V1_7_10 || version == LegacyVersion.V1_6_4 || version == LegacyVersion.V1_5_2 || version == LegacyVersion.V1_4_7)
                && internalName.startsWith("org/lwjgl/opengl/")) {
            String n = internalName.indexOf('$') < 0 ? internalName : internalName.substring(0, internalName.indexOf('$'));
            if (n.equals("org/lwjgl/opengl/GL32") || n.equals("org/lwjgl/opengl/ARBSync") || n.equals("org/lwjgl/opengl/GLSync")) return true;
        }
        if (version != LegacyVersion.VB1_7_3) return false;
        // Beta GuiAPI uses TWL model/widget types; preserve their hierarchy through the versioned shims.
        if (internalName.startsWith("de/matthiasmann/twl/")) return true;
        // InfSprites (a Beta sprite-sheet extension): mods built against it (a BuildCraft Transport build) call its API; the layer has no sheet limit
        if (internalName.startsWith("net/mine_diver/infsprites/")) return true;
        // b1.7.3 mods call LWJGL's OpenAL directly while they load (IndustrialCraft 2's audio): the real AL classes initialised on the
        // mod-loading thread, before the sound engine made a context, fail for good and the client's resource reload then never ends.
        // Their OpenAL goes to the synthesized API (silent) until the layer emulates it.
        if (internalName.startsWith("org/lwjgl/openal/")) return true;
        // LWJGL 2's BufferUtils (direct NIO buffers): the shim's works without LWJGL, so client builds of mods load on a dedicated server
        return internalName.equals("org/lwjgl/BufferUtils");
    }

    private String relocate(String legacyName) {
        String shimName = version.linkPrefix() + ForwardRenames.map(version, legacyName);
        // A forward version's own classes (1.6.4's network/tick API, which 1.7.10 lacks or shapes differently) win over the forwarded shim.
        if (shim != null && version.forward() != null) {
            String own = version.shimPrefix() + ForwardRenames.map(version, legacyName);
            if (shim.contains(own)) return own;
        }
        if (shim == null || shim.contains(shimName) || shim.size() == 0) return shimName;
        // one name per class: a flat 1.4.7 name (reached through the notch table) and its packaged name (reached through a Forge class's supertypes) are the same class
        String synth = version.synthPrefix() + ForwardRenames.flat(version, legacyName);
        if (recording && demand != null) demand.addClass(synth);
        return synth;
    }

    @Override
    public String mapMethodName(String owner, String name, String descriptor) {
        if (owner.endsWith(LIVING_KEEP)) owner = owner.substring(0, owner.length() - LIVING_KEEP.length());
        if (!keep.isEmpty() && keep.contains(owner + "." + name + descriptor)) return name;
        if (!renameLocalRaw.isEmpty() && renameLocalRaw.contains(owner + "." + name + descriptor)) return methodName(owner, name, descriptor) + "$mod";
        if (!renameLocal.isEmpty() && !name.startsWith("func_")) {
            String srg = notchSrg(owner, name, descriptor);
            if (!srg.startsWith("func_") && renameLocal.contains(owner + "." + srg + descriptor)) return srg + "$mod";
        }
        return methodName(owner, name, descriptor);
    }

    private String notchSrg(String owner, String name, String descriptor) {
        if (notch != null && !name.startsWith("func_")) {
            String srg = notch.method(owner, name, descriptor, notchLocals);
            if (srg != null) return srg;
        }
        return name;
    }

    @Override
    public String mapInvokeDynamicMethodName(String name, String descriptor) {
        return mcp.method(name);
    }

    @Override
    public String mapFieldName(String owner, String name, String descriptor) {
        if (owner.endsWith(LIVING_KEEP)) owner = owner.substring(0, owner.length() - LIVING_KEEP.length());
        if (!keep.isEmpty() && keep.contains(owner + "." + name)) return name;
        if (notch != null && !name.startsWith("field_")) {
            String srg = notch.field(owner, name, notchLocals);
            if (srg != null) name = srg;
        }
        String readable = mcp.field(name);
        if (members != null) return members.field(legacyClass(owner), readable, this::localSupers);
        return readable;
    }

    @Override
    public Object mapValue(Object value) {
        if (value instanceof String s) return mapString(s);
        return super.mapValue(value);
    }

    private final java.util.Map<String, String> resourceRedirects = new java.util.HashMap<>();

    /** A resource the jar moved (service files the JDK would reject): string literals naming it, with or without a leading slash, follow it. */
    public void redirectResource(String from, String to) {
        resourceRedirects.put(from, to);
    }

    /** Rewrites reflected names (class names, dotted or slashed, and SRG ids) and string-valued method selectors such as those in Mixin annotations. */
    public String mapString(String s) {
        if (s.isEmpty() || s.length() > 512) return s;
        if (!resourceRedirects.isEmpty()) {
            String moved = resourceRedirects.get(s);
            if (moved != null) return moved;
            if (s.charAt(0) == '/') {
                moved = resourceRedirects.get(s.substring(1));
                if (moved != null) return "/" + moved;
            }
        }
        if (s.startsWith("field_")) recordReflectedField(s);
        String member = mcp.anyMember(s);
        if (member != s) return member;
        String selector = mapMixinMethodSelector(s);
        if (selector != null) return selector;
        // Class.toString() / getName() forms compared against literals: "class X", "interface X", "[LX;".
        for (String prefix : new String[] {"class ", "interface "}) {
            if (s.startsWith(prefix) && s.length() > prefix.length()) return prefix + mapString(s.substring(prefix.length()));
        }
        if (s.startsWith("[") && s.endsWith(";")) {
            int dims = 0;
            while (dims < s.length() && s.charAt(dims) == '[') dims++;
            if (dims < s.length() - 2 && s.charAt(dims) == 'L') return s.substring(0, dims + 1) + mapString(s.substring(dims + 1, s.length() - 1)) + ";";
        }
        if (s.charAt(0) == '(' && DESCRIPTOR.matcher(s).matches()) {
            // A method descriptor can appear directly in reflection strings and inside Mixin selectors.
            return mapStringDescriptor(s);
        }
        if (!looksLikeClassName(s)) return s;
        boolean dotted = s.indexOf('.') >= 0;
        String internal = dotted ? s.replace('.', '/') : s;
        String mapped = mapStringClass(internal);
        if (mapped.equals(internal)) {
            // Prefix checks such as name.startsWith("net.minecraft.") are relocated as well.
            if (internal.endsWith("/") && LegacyVersion.isRelocatedRoot(internal)) mapped = version.linkPrefix() + internal;
            else return s;
        }
        return dotted ? mapped.replace('/', '.') : mapped;
    }

    private String mapMixinMethodSelector(String selector) {
        int descriptorStart = selector.indexOf('(');
        if (descriptorStart <= 0) return null;
        String owner = null;
        int methodStart = 0;
        if (selector.charAt(0) == 'L') {
            int ownerEnd = selector.indexOf(';');
            if (ownerEnd < 2 || ownerEnd >= descriptorStart) return null;
            owner = selector.substring(1, ownerEnd);
            methodStart = ownerEnd + 1;
        }
        String name = selector.substring(methodStart, descriptorStart);
        String descriptor = selector.substring(descriptorStart);
        if (name.isEmpty() || !DESCRIPTOR.matcher(descriptor).matches()) return null;
        String mappedName = owner == null ? mcp.method(name) : mapMethodName(owner, name, descriptor);
        String mappedDescriptor = mapStringDescriptor(descriptor);
        if (owner == null) return mappedName + mappedDescriptor;
        return "L" + mapStringClass(owner) + ";" + mappedName + mappedDescriptor;
    }

    private String mapStringDescriptor(String descriptor) {
        java.util.regex.Matcher m = CLASS_IN_DESCRIPTOR.matcher(descriptor);
        StringBuilder out = new StringBuilder(descriptor.length() + 24);
        while (m.find()) m.appendReplacement(out, java.util.regex.Matcher.quoteReplacement("L" + mapStringClass(m.group(1)) + ";"));
        m.appendTail(out);
        return out.toString();
    }

    private static final java.util.regex.Pattern DESCRIPTOR =
            java.util.regex.Pattern.compile("\\((\\[*([BCDFIJSZ]|L[\\w/$]+;))*\\)(V|\\[*([BCDFIJSZ]|L[\\w/$]+;))");
    private static final java.util.regex.Pattern CLASS_IN_DESCRIPTOR = java.util.regex.Pattern.compile("L([\\w/$]+);");

    /** The relocated internal name of a class named by a string (unchanged when it is not a class of the legacy API). */
    private String mapStringClass(String internal) {
        // Strings only create synthetic classes the legacy version really had (reflection on Forge internals);
        // Class.forName probes for APIs that never existed there (e.g. ModLoader) must keep failing.
        recording = shim != null && LegacyVersion.isRelocatedRoot(internal)
                && org.kylepitcock.legacyconnector.loader.synth.LegacyHierarchyData.forVersion(version).get(internal) != null;
        mappingString = true;
        try {
            return map(internal);
        } finally {
            recording = true;
            mappingString = false;
        }
    }

    /**
     * A field named by its SRG id in a string is looked up by reflection; when its legacy owner is synthesized, the
     * field must be generated too (e.g. EntityBoat.isBoatEmpty, which IC2 reflects on).
     */
    private void recordReflectedField(String srg) {
        if (demand == null || shim == null || shim.size() == 0) return;
        org.kylepitcock.legacyconnector.loader.synth.LegacyFields.Field f = org.kylepitcock.legacyconnector.loader.synth.LegacyFields.bySrg(version, srg);
        if (f == null || shim.contains(version.linkPrefix() + ForwardRenames.map(version, f.owner()))) return;
        String owner = map(f.owner());
        if (owner.equals(f.owner())) return;
        demand.add(owner, f.isStatic() ? SynthDemand.Kind.STATIC_FIELD : SynthDemand.Kind.FIELD, f.name(), mapDesc(f.desc()));
    }

    private static boolean looksLikeClassName(String s) {
        if (s.indexOf('/') < 0 && s.indexOf('.') < 0) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!(Character.isJavaIdentifierPart(c) || c == '.' || c == '/')) return false;
        }
        return true;
    }
}
