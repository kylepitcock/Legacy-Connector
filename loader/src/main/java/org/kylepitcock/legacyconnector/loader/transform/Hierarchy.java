package org.kylepitcock.legacyconnector.loader.transform;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.kylepitcock.legacyconnector.loader.shim.ClassInfo;
import org.kylepitcock.legacyconnector.loader.shim.ShimIndex;
import org.kylepitcock.legacyconnector.loader.shim.ShimIndexGenerator;
import org.kylepitcock.legacyconnector.loader.LegacyVersion;
import org.kylepitcock.legacyconnector.loader.mapping.ForwardRenames;
import org.kylepitcock.legacyconnector.loader.synth.LegacyHierarchyData;
import org.objectweb.asm.ClassReader;

/**
 * Class lookup across the three worlds a transformed legacy class can link against:
 * the mod's own jar, the shim, and libraries/JDK visible to the loader.
 */
public final class Hierarchy {
    /** Library/JDK classes are immutable for the process lifetime, so the cache is shared between jars. */
    private static final Map<String, Optional<ClassInfo>> LIBRARY_CACHE = new ConcurrentHashMap<>();

    /** Drops the library class cache (perf.releaseLoaderData: after discovery; classes are read again if needed). */
    public static void releaseCaches() {
        LIBRARY_CACHE.clear();
    }

    private final Map<String, ClassInfo> local = new HashMap<>();
    private final ShimIndex shim;
    private final ClassLoader libraries;
    /** Classes of the other legacy jars being loaded alongside (mods extend each other's classes). */
    private final Map<String, ClassInfo> peers;
    private final LegacyVersion version;
    private final Map<String, ClassInfo> synth = new HashMap<>();

    public Hierarchy(ShimIndex shim, ClassLoader libraries) {
        this(shim, libraries, Map.of(), null);
    }

    public Hierarchy(ShimIndex shim, ClassLoader libraries, Map<String, ClassInfo> peers, LegacyVersion version) {
        this.shim = shim;
        this.libraries = libraries;
        this.peers = peers;
        this.version = version;
    }

    /** Library namespaces present at runtime but possibly invisible to the loader's class loader (game layer). */
    private static final String[] RUNTIME_LIBRARIES = {"java/", "javax/", "jdk/", "sun/", "com/google/", "io/netty/", "org/apache/",
            "com/mojang/", "org/lwjgl/", "gnu/trove/", "it/unimi/", "org/slf4j/", "com/typesafe/", "org/objectweb/", "net/minecraft/",
            "net/neoforged/", "org/joml/", "paulscode/", "com/ibm/icu/", "org/openjdk/nashorn/", "oshi/", "org/kylepitcock/",
            "scala/", "akka/", "javax/vecmath/", "LZMA/", "argo/"};

    /**
     * True only for a class that cannot exist at runtime: not in any legacy jar, the shim, the synthesized API or a
     * runtime library. Used to detect integrations with mods that are not installed.
     */
    public boolean isAbsent(String name) {
        if (name.startsWith("legacyconnector") || isLocal(name) || isPeer(name) || isShim(name) || isSynth(name) || bundledElsewhere.contains(name)) return false;
        // Bundled copies are removed because NeoForge provides them in another module layer.
        if (LegacyJarTransformer.isPlatformLibrary(name)) return false;
        for (String p : RUNTIME_LIBRARIES) if (name.startsWith(p)) return false;
        return find(name) == null;
    }

    private java.util.Set<String> bundledElsewhere = java.util.Set.of();

    /** Classes jars of other legacy versions hold: not absent at run time (see {@link LegacyJarTransformer#bundledByOtherVersions}). */
    public void bundledElsewhere(java.util.Set<String> names) {
        this.bundledElsewhere = names;
    }

    private ModernLibraries requiredLibs = ModernLibraries.NONE;
    private final Map<String, Optional<ClassInfo>> requiredLibCache = new HashMap<>();

    /** Modern mods this jar's mods list as required dependencies: a class in their packages must exist there (with the member) to link. */
    public void requiredLibraries(ModernLibraries libs) {
        this.requiredLibs = libs;
    }

    /** The id of the required modern mod whose package {@code name} is in, or null. */
    public String requiredLibrary(String name) {
        ModernLibraries.Lib l = requiredLibs.ownerOfPackage(name);
        return l == null ? null : l.id();
    }

    boolean missingFromRequiredLibrary(String name) {
        return requiredLibrary(name) != null && modernRequired(name) == null;
    }

    private ClassInfo modernRequired(String name) {
        if (requiredLibs.isEmpty()) return null;
        return requiredLibCache.computeIfAbsent(name, n -> {
            byte[] b = requiredLibs.read(n);
            if (b == null) return Optional.empty();
            try {
                return Optional.of(ShimIndexGenerator.read(new ClassReader(b)));
            } catch (RuntimeException e) {
                return Optional.empty();
            }
        }).orElse(null);
    }

    public boolean isPeer(String name) {
        return peers.containsKey(name);
    }

    public String synthPrefix() {
        return version.synthPrefix();
    }

    public boolean isSynth(String name) {
        return version != null && name.startsWith(version.synthPrefix());
    }

    /** Maps an unrelocated legacy name the way {@link LegacyRemapper} does. */
    public String relocate(String legacyName) {
        if (legacyName == null) return null;
        if (!LegacyVersion.isRelocatedRoot(legacyName)) return legacyName;
        if (version.forward() != null) {
            String own = version.shimPrefix() + ForwardRenames.map(version, legacyName);
            if (shim.contains(own)) return own;
        }
        String s = version.linkPrefix() + ForwardRenames.map(version, legacyName);
        return shim.contains(s) || shim.size() == 0 ? s : version.synthPrefix() + legacyName;
    }

    /**
     * Structural view of a synthesized class: legacy supertypes (relocated), no members. Members are what the
     * mods demand, so lookups that reach a synthesized class without finding a member must demand it there.
     */
    private ClassInfo synthInfo(String name) {
        return synth.computeIfAbsent(name, n -> {
            String legacy = n.substring(version.synthPrefix().length());
            LegacyHierarchyData.Entry e = LegacyHierarchyData.forVersion(version).get(legacy);
            if (e == null) return new ClassInfo(n, "java/lang/Object", java.util.List.of(), org.objectweb.asm.Opcodes.ACC_PUBLIC);
            java.util.List<String> ifaces = new java.util.ArrayList<>();
            for (String i : e.interfaces()) ifaces.add(relocate(i));
            return new ClassInfo(n, relocate(e.superName()), ifaces, e.access() | org.objectweb.asm.Opcodes.ACC_PUBLIC);
        });
    }

    /** Legacy hierarchy entry for a synthesized class, or null when the data does not know it. */
    public LegacyHierarchyData.Entry legacyEntry(String synthName) {
        return LegacyHierarchyData.forVersion(version).get(synthName.substring(version.synthPrefix().length()));
    }

    public void addLocal(ClassInfo info) {
        local.put(info.name, info);
    }

    public boolean isLocal(String name) {
        return local.containsKey(name);
    }

    public boolean isShim(String name) {
        return shim.contains(name);
    }

    public ShimIndex shim() {
        return shim;
    }

    /** Null when the class cannot be found anywhere (typically an optional dependency on another mod). */
    public ClassInfo find(String name) {
        ClassInfo info = local.get(name);
        if (info != null) return info;
        info = shim.get(name);
        if (info != null) return info;
        if (isSynth(name)) return synthInfo(name);
        info = peers.get(name);
        if (info != null) {
            // A mod that shades a (often minimized, method-stripped) copy of a common library must not hide the real one from the other mods:
            // at runtime the game's own library is the one that loads (see SplitPackageResolver).
            if (isRuntimeLibrary(name)) {
                ClassInfo real = LIBRARY_CACHE.computeIfAbsent(name, this::loadLibrary).orElse(null);
                if (real != null) return real;
            }
            return info;
        }
        if (name.startsWith("[")) return null;
        info = LIBRARY_CACHE.computeIfAbsent(name, this::loadLibrary).orElse(null);
        return info != null ? info : modernRequired(name);
    }

    /** Packages of libraries the game itself ships, which mods commonly bundle (shaded or not). */
    private static boolean isRuntimeLibrary(String internalName) {
        return internalName.startsWith("org/apache/") || internalName.startsWith("com/google/") || internalName.startsWith("org/objectweb/asm/")
                || internalName.startsWith("io/netty/") || internalName.startsWith("org/slf4j/") || internalName.startsWith("it/unimi/")
                || internalName.startsWith("com/mojang/");
    }

    private Optional<ClassInfo> loadLibrary(String name) {
        if (libraries == null) return Optional.empty();
        try (InputStream in = libraries.getResourceAsStream(name + ".class")) {
            if (in == null) return Optional.empty();
            return Optional.of(ShimIndexGenerator.read(new ClassReader(in)));
        } catch (IOException | RuntimeException e) {
            return Optional.empty();
        }
    }

    public enum Lookup { FOUND, MISSING_MEMBER, MISSING_CLASS, UNKNOWN }

    /**
     * Resolves a method following JVM rules loosely (superclasses, then superinterfaces).
     * {@code UNKNOWN} means some ancestor could not be inspected, so absence is not proven.
     */
    public Lookup resolveMethod(String owner, String name, String desc) {
        ClassInfo start = find(owner);
        if (start == null) return Lookup.MISSING_CLASS;
        if (name.equals("<init>")) return start.hasMethod(name, desc) ? Lookup.FOUND : Lookup.MISSING_MEMBER;
        return searchMethod(start, name, desc, new java.util.HashSet<>());
    }

    /** Access flags of the method a call resolves to (the nearest declaration), or null when it does not resolve. */
    public Integer resolvedMethodAccess(String owner, String name, String desc) {
        java.util.ArrayDeque<String> todo = new java.util.ArrayDeque<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        todo.add(owner);
        while (!todo.isEmpty()) {
            String n = todo.poll();
            if (!seen.add(n)) continue;
            ClassInfo c = find(n);
            if (c == null) continue;
            Integer access = c.methods.get(name + desc);
            if (access != null) return access;
            if (c.superName != null) todo.add(c.superName);
            todo.addAll(c.interfaces);
        }
        return null;
    }

    private Lookup searchMethod(ClassInfo c, String name, String desc, java.util.Set<String> seen) {
        if (!seen.add(c.name)) return Lookup.MISSING_MEMBER;
        if (c.hasMethod(name, desc)) return Lookup.FOUND;
        // Signature-polymorphic methods (MethodHandle.invoke*, VarHandle.*) accept any descriptor.
        if ((c.name.equals("java/lang/invoke/MethodHandle") || c.name.equals("java/lang/invoke/VarHandle"))
                && c.methods.keySet().stream().anyMatch(k -> k.startsWith(name + "("))) {
            return Lookup.FOUND;
        }
        boolean unknown = false;
        if (c.superName != null) {
            ClassInfo sup = find(c.superName);
            if (sup == null) unknown = true;
            else {
                Lookup l = searchMethod(sup, name, desc, seen);
                if (l == Lookup.FOUND) return l;
                if (l == Lookup.UNKNOWN) unknown = true;
            }
        }
        for (String iface : c.interfaces) {
            ClassInfo i = find(iface);
            if (i == null) unknown = true;
            else {
                Lookup l = searchMethod(i, name, desc, seen);
                if (l == Lookup.FOUND) return l;
                if (l == Lookup.UNKNOWN) unknown = true;
            }
        }
        // Interfaces implicitly inherit Object's public methods.
        if ((c.access & org.objectweb.asm.Opcodes.ACC_INTERFACE) != 0 && !seen.contains("java/lang/Object")) {
            ClassInfo obj = find("java/lang/Object");
            if (obj != null && obj.hasMethod(name, desc)) return Lookup.FOUND;
        }
        return unknown ? Lookup.UNKNOWN : Lookup.MISSING_MEMBER;
    }

    public Lookup resolveField(String owner, String name, String desc) {
        ClassInfo start = find(owner);
        if (start == null) return Lookup.MISSING_CLASS;
        java.util.ArrayDeque<ClassInfo> queue = new java.util.ArrayDeque<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        queue.add(start);
        boolean unknown = false;
        while (!queue.isEmpty()) {
            ClassInfo c = queue.poll();
            if (!seen.add(c.name)) continue;
            if (c.hasField(name, desc)) return Lookup.FOUND;
            for (String parent : parents(c)) {
                ClassInfo p = find(parent);
                if (p == null) unknown = true;
                else queue.add(p);
            }
        }
        return unknown ? Lookup.UNKNOWN : Lookup.MISSING_MEMBER;
    }

    /**
     * Finds the shim class that offers a static virtual-field accessor for {@code owner.name}, i.e. a method
     * {@code mcc$get$name(LDeclaring;)desc} (or {@code ()desc} for static fields). Returns null if the field
     * is real, belongs to the mod, or no accessor exists.
     */
    public String findVirtualFieldOwner(String owner, String name, String desc, boolean isStatic) {
        VirtualField f = findVirtualField(owner, name, desc, isStatic);
        return f == null ? null : f.host();
    }

    /** Where a virtual-field accessor lives ({@code host}) and the shim class it takes as its receiver ({@code self}); they differ for facades. */
    public record VirtualField(String host, String self, String getterDesc) {
        public VirtualField(String host, String self) {
            this(host, self, null);
        }
    }

    /**
     * Like {@link #findVirtualFieldOwner}, and for a forward version also looks into the facade of each shim class on the chain
     * ({@link #facadeOf}), where the version's own accessors live (1.6.4's {@code blockID} is an id-table lookup, not state of the 1.7.10 shim).
     */
    public VirtualField findVirtualField(String owner, String name, String desc, boolean isStatic) {
        ClassInfo c = find(owner);
        java.util.Set<String> seen = new java.util.HashSet<>();
        while (c != null && seen.add(c.name)) {
            if (shim.contains(c.name)) {
                // Shim classes declare the phantom field (so legacy code links) *and* the accessor; accessor wins.
                String getterDesc = isStatic ? "()" + desc : "(L" + c.name + ";)" + desc;
                if (c.hasMethod(ShimIndex.GETTER_PREFIX + name, getterDesc)) return new VirtualField(c.name, c.name);
                String facade = facadeOf(c.name);
                if (facade != null && find(facade).hasMethod(ShimIndex.GETTER_PREFIX + name, getterDesc)) return new VirtualField(facade, c.name);
                if (facade != null && isStatic && desc.startsWith("L")) {
                    // a static the facade types more narrowly than the legacy version did (1.4.7 declares Block.chest as a Block, the facade as the BlockChest 1.6.4 had): any subtype serves
                    String prefix = ShimIndex.GETTER_PREFIX + name + "()L";
                    for (String key : find(facade).methods.keySet()) {
                        if (!key.startsWith(prefix)) continue;
                        String ret = key.substring(prefix.length() - 1);
                        if (isSubclassOf(ret.substring(1, ret.length() - 1), desc.substring(1, desc.length() - 1))) return new VirtualField(facade, c.name, ret);
                    }
                }
            }
            if (c.hasField(name, desc)) return null; // a real field (e.g. declared by the mod) shadows inherited accessors
            c = c.superName == null ? null : find(c.superName);
        }
        return null;
    }

    /**
     * The facade of a shim class for a forward version: the class of the same name under the version's own shim prefix
     * ({@code legacyconnector/v1_6_4/net/minecraft/block/Block} for the 1.7.10 {@code Block}), holding static members that give
     * the forwarded shim class the legacy members it lacks (virtual-field accessors, methods taking the receiver first). Null if there is none.
     */
    public String facadeOf(String shimClass) {
        if (version == null || version.forward() == null || !shimClass.startsWith(version.linkPrefix())) return null;
        String facade = version.shimPrefix() + "facade/" + shimClass.substring(version.linkPrefix().length());
        return shim.contains(facade) ? facade : null;
    }

    /**
     * A facade static method standing in for a legacy method the shim lacks: {@code owner.name desc} (instance call, receiver first in the
     * facade's descriptor) or the static method itself. Returns {host, desc} or null.
     */
    public String[] findFacadeMethod(String owner, String name, String desc, boolean isStatic) {
        java.util.ArrayDeque<String> todo = new java.util.ArrayDeque<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        todo.add(owner);
        while (!todo.isEmpty()) {
            String n = todo.poll();
            if (!seen.add(n)) continue;
            ClassInfo c = find(n);
            if (c == null) continue;
            if (shim.contains(n)) {
                String facade = facadeOf(n);
                if (facade != null) {
                    String d = isStatic ? desc : "(L" + n + ";" + desc.substring(1);
                    if (find(facade).hasMethod(name, d)) return new String[] {facade, d};
                }
            }
            if (c.superName != null) todo.add(c.superName);
            todo.addAll(c.interfaces);
        }
        return null;
    }

    /** True when {@code cls} is {@code ancestor} or has it on its superclass/interface chain. */
    public boolean isSubclassOf(String cls, String ancestor) {
        java.util.ArrayDeque<String> todo = new java.util.ArrayDeque<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        todo.add(cls);
        while (!todo.isEmpty()) {
            String n = todo.poll();
            if (n.equals(ancestor)) return true;
            if (!seen.add(n)) continue;
            ClassInfo c = find(n);
            if (c == null) continue;
            if (c.superName != null) todo.add(c.superName);
            todo.addAll(c.interfaces);
        }
        return false;
    }

    public LegacyVersion version() {
        return version;
    }

    private static java.util.List<String> parents(ClassInfo c) {
        java.util.List<String> out = new java.util.ArrayList<>(c.interfaces);
        if (c.superName != null) out.add(0, c.superName);
        return out;
    }
}
