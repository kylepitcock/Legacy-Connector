package org.kylepitcock.legacyconnector.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/** Registry of every legacy mod loaded through the compatibility layer, in dependency order. */
public final class LegacyMods {
    private static final List<LegacyModRecord> MODS = new ArrayList<>();
    private static final Map<String, LegacyModRecord> BY_LEGACY_ID = new HashMap<>();
    private static final Map<String, LegacyPlatform> PLATFORMS = new LinkedHashMap<>();
    private static final Set<String> REPORTED_ORDER_CYCLES = new HashSet<>();
    private static OrderCache orderCache;

    private record OrderCache(long aliasRevision, String[] dependencies, boolean[] coreMods, List<LegacyModRecord> order) {
        boolean matches() {
            if (aliasRevision != LegacyConfig.modAliasRevision() || dependencies.length != MODS.size()) return false;
            for (int i = 0; i < dependencies.length; i++) {
                LegacyModRecord mod = MODS.get(i);
                if (coreMods[i] != mod.inCoreModJar() || !dependencies[i].equals(mod.dependencies())) return false;
            }
            return true;
        }
    }

    private LegacyMods() {}

    public static synchronized void registerPlatform(LegacyPlatform platform) {
        PLATFORMS.put(platform.version(), platform);
    }

    /**
     * The platform family a legacy version runs on: 1.4.7, 1.5.2 and 1.6.4 mods are linked against the 1.7.10 shim and run on its platform
     * (see the loader's {@code LegacyVersion.forward}); every other version is its own family.
     */
    public static String family(String version) {
        return "1.6.4".equals(version) || "1.5.2".equals(version) || "1.4.7".equals(version) || "1.2.5".equals(version) ? "1.7.10" : version;
    }

    public static synchronized LegacyPlatform platform(String version) {
        LegacyPlatform p = PLATFORMS.get(family(version));
        if (p == null) throw new IllegalStateException("No legacy platform for Minecraft " + version);
        return p;
    }

    public static synchronized Iterable<LegacyPlatform> platforms() {
        return List.copyOf(PLATFORMS.values());
    }

    static synchronized void add(LegacyModRecord mod) {
        if (mod.flag("clientSideOnly") && net.neoforged.fml.loading.FMLEnvironment.dist.isDedicatedServer()) {
            org.apache.logging.log4j.LogManager.getLogger("LegacyConnector").info("Skipping the client-only legacy mod {} on a dedicated server", mod.legacyId);
            return;
        }
        MODS.add(mod);
        orderCache = null;
        BY_LEGACY_ID.put(mod.legacyId.toLowerCase(Locale.ROOT), mod);
    }

    /**
     * All mods in dependency order. {@code after:X} / {@code required-after:X} add an edge from X to this mod;
     * {@code before:X} / {@code required-before:X} add an edge from this mod to X. Unconstrained mods retain the
     * historical order: coremod jars first, then by id.
     */
    public static synchronized List<LegacyModRecord> ordered() {
        if (orderCache != null && orderCache.matches()) return new ArrayList<>(orderCache.order());
        long aliasRevision = LegacyConfig.modAliasRevision();
        Map<String, LegacyModRecord> byId = new LinkedHashMap<>();
        List<LegacyModRecord> stable = MODS.stream().sorted(Comparator.comparing((LegacyModRecord m) -> !m.inCoreModJar())
                        .thenComparing(m -> m.legacyId, String.CASE_INSENSITIVE_ORDER))
                .toList();
        stable.stream()
                .forEach(m -> byId.put(key(m.version, m.legacyId), m));
        // Preserve the old duplicate-key behavior: the last stable entry wins.
        List<LegacyModRecord> nodes = new ArrayList<>(byId.values());
        Map<LegacyModRecord, Integer> stableIndex = new HashMap<>();
        for (int i = 0; i < stable.size(); i++) stableIndex.put(stable.get(i), i);

        Map<LegacyModRecord, Set<LegacyModRecord>> outgoing = new HashMap<>();
        Map<LegacyModRecord, Integer> indegree = new HashMap<>();
        for (LegacyModRecord mod : nodes) {
            outgoing.put(mod, new HashSet<>());
            indegree.put(mod, 0);
        }
        // Forge's wildcard dependencies use before-all / ordinary / after-all groups. Mods in the same
        // wildcard group are peers, not mutually dependent; literal pairwise edges between them create cycles.
        Set<LegacyModRecord> beforeAll = new HashSet<>();
        Set<LegacyModRecord> afterAll = new HashSet<>();
        Map<LegacyModRecord, Boolean> hasNamedBefore = new HashMap<>();
        Map<LegacyModRecord, Boolean> hasNamedAfter = new HashMap<>();
        for (LegacyModRecord mod : nodes) {
            for (String part : mod.dependencies().split(";")) {
                int colon = part.indexOf(':');
                if (colon < 0) continue;
                String kind = part.substring(0, colon).trim();
                boolean after = kind.equals("after") || kind.equals("required-after");
                boolean before = kind.equals("before") || kind.equals("required-before");
                if (!after && !before) continue;
                String target = dependencyTarget(part.substring(colon + 1));
                if ("*".equals(target)) {
                    if (after) afterAll.add(mod);
                    if (before) beforeAll.add(mod);
                } else {
                    if (after) hasNamedAfter.put(mod, true);
                    if (before) hasNamedBefore.put(mod, true);
                }
            }
        }
        for (LegacyModRecord mod : nodes) {
            for (LegacyModRecord other : nodes) {
                if (other == mod || !family(mod.version).equals(family(other.version))) continue;
                if (afterAll.contains(mod) && !afterAll.contains(other) && outgoing.get(other).add(mod))
                    indegree.put(mod, indegree.get(mod) + 1);
                if (beforeAll.contains(mod) && !beforeAll.contains(other) && outgoing.get(mod).add(other))
                    indegree.put(other, indegree.get(other) + 1);
            }
            // Forge's before/after sentinel barriers make these mixed declarations cyclic even if the named mod is absent.
            if ((afterAll.contains(mod) && (beforeAll.contains(mod) || hasNamedBefore.containsKey(mod)))
                    || (beforeAll.contains(mod) && hasNamedAfter.containsKey(mod))) {
                if (outgoing.get(mod).add(mod)) indegree.put(mod, indegree.get(mod) + 1);
            }
        }
        for (LegacyModRecord mod : nodes) {
            for (String part : mod.dependencies().split(";")) {
                int colon = part.indexOf(':');
                if (colon < 0) continue;
                String kind = part.substring(0, colon).trim();
                boolean after = kind.equals("after") || kind.equals("required-after");
                boolean before = kind.equals("before") || kind.equals("required-before");
                if (!after && !before) continue;

                String target = dependencyTarget(part.substring(colon + 1));
                LegacyModRecord other = byId.get(key(mod.version, target));
                if (other == null) other = compatible(nodes, target, mod.version);
                if (other == null || other == mod) continue;

                LegacyModRecord from = after ? other : mod;
                LegacyModRecord to = after ? mod : other;
                if (outgoing.get(from).add(to)) indegree.put(to, indegree.get(to) + 1);
            }
        }

        PriorityQueue<LegacyModRecord> ready = new PriorityQueue<>(Comparator.comparingInt(stableIndex::get));
        for (LegacyModRecord mod : nodes) if (indegree.get(mod) == 0) ready.add(mod);
        List<LegacyModRecord> out = new ArrayList<>(nodes.size());
        while (!ready.isEmpty()) {
            LegacyModRecord mod = ready.remove();
            out.add(mod);
            for (LegacyModRecord next : outgoing.get(mod)) {
                int remaining = indegree.compute(next, (ignored, count) -> count - 1);
                if (remaining == 0) ready.add(next);
            }
        }

        // Do not discard valid edges downstream of a cycle: collapse strongly connected components, then sort
        // that DAG. Only ordering inside a genuinely cyclic component is unknowable, so keep its stable order.
        if (out.size() != nodes.size()) appendCyclicRemainder(nodes, indegree, outgoing, stableIndex, out);
        String[] dependencies = new String[MODS.size()];
        boolean[] coreMods = new boolean[MODS.size()];
        for (int i = 0; i < MODS.size(); i++) {
            dependencies[i] = MODS.get(i).dependencies();
            coreMods[i] = MODS.get(i).inCoreModJar();
        }
        orderCache = new OrderCache(aliasRevision, dependencies, coreMods, List.copyOf(out));
        return out;
    }

    private static void appendCyclicRemainder(List<LegacyModRecord> nodes, Map<LegacyModRecord, Integer> indegree,
            Map<LegacyModRecord, Set<LegacyModRecord>> outgoing, Map<LegacyModRecord, Integer> stableIndex,
            List<LegacyModRecord> out) {
        List<LegacyModRecord> remaining = nodes.stream().filter(mod -> indegree.get(mod) > 0)
                .sorted(Comparator.comparingInt(stableIndex::get)).toList();
        Set<LegacyModRecord> members = new HashSet<>(remaining);
        // Iterative Kosaraju traversal: mod collections can be large, so do not recurse on the host stack.
        Map<LegacyModRecord, List<LegacyModRecord>> incomingNodes = new HashMap<>();
        for (LegacyModRecord mod : remaining) incomingNodes.put(mod, new ArrayList<>());
        for (LegacyModRecord mod : remaining) {
            for (LegacyModRecord next : outgoing.get(mod)) if (members.contains(next)) incomingNodes.get(next).add(mod);
        }
        Set<LegacyModRecord> visited = new HashSet<>();
        List<LegacyModRecord> finished = new ArrayList<>(remaining.size());
        java.util.ArrayDeque<WalkFrame> walk = new java.util.ArrayDeque<>();
        for (LegacyModRecord mod : remaining) {
            if (!visited.add(mod)) continue;
            walk.push(new WalkFrame(mod, outgoing.get(mod).iterator()));
            while (!walk.isEmpty()) {
                WalkFrame frame = walk.peek();
                if (!frame.edges().hasNext()) {
                    finished.add(walk.pop().mod());
                    continue;
                }
                LegacyModRecord next = frame.edges().next();
                if (members.contains(next) && visited.add(next)) walk.push(new WalkFrame(next, outgoing.get(next).iterator()));
            }
        }
        visited.clear();
        List<List<LegacyModRecord>> components = new ArrayList<>();
        java.util.ArrayDeque<LegacyModRecord> stack = new java.util.ArrayDeque<>();
        for (int i = finished.size() - 1; i >= 0; i--) {
            LegacyModRecord mod = finished.get(i);
            if (!visited.add(mod)) continue;
            List<LegacyModRecord> component = new ArrayList<>();
            stack.push(mod);
            while (!stack.isEmpty()) {
                LegacyModRecord entry = stack.pop();
                component.add(entry);
                for (LegacyModRecord next : incomingNodes.get(entry)) if (visited.add(next)) stack.push(next);
            }
            components.add(component);
        }
        Map<LegacyModRecord, Integer> componentOf = new HashMap<>();
        int[] first = new int[components.size()];
        int[] incoming = new int[components.size()];
        List<Set<Integer>> edges = new ArrayList<>(components.size());
        for (int i = 0; i < components.size(); i++) {
            List<LegacyModRecord> component = components.get(i);
            component.sort(Comparator.comparingInt(stableIndex::get));
            first[i] = stableIndex.get(component.get(0));
            edges.add(new HashSet<>());
            for (LegacyModRecord mod : component) componentOf.put(mod, i);
            if (component.size() > 1 || outgoing.get(component.get(0)).contains(component.get(0))) {
                String cycleIds = component.stream().map(mod -> mod.legacyId.toLowerCase(Locale.ROOT)).sorted()
                        .collect(java.util.stream.Collectors.joining(","));
                if (REPORTED_ORDER_CYCLES.add(cycleIds)) {
                    org.apache.logging.log4j.LogManager.getLogger("LegacyConnector")
                            .warn("Ignoring cyclic legacy mod dependency ordering among: {}",
                                    component.stream().map(mod -> mod.legacyId).toList());
                }
            }
        }
        for (LegacyModRecord from : remaining) {
            int source = componentOf.get(from);
            for (LegacyModRecord target : outgoing.get(from)) {
                Integer dest = componentOf.get(target);
                if (dest != null && source != dest && edges.get(source).add(dest)) incoming[dest]++;
            }
        }
        PriorityQueue<Integer> ready = new PriorityQueue<>(Comparator.comparingInt(i -> first[i]));
        for (int i = 0; i < incoming.length; i++) if (incoming[i] == 0) ready.add(i);
        while (!ready.isEmpty()) {
            int source = ready.remove();
            out.addAll(components.get(source));
            for (int dest : edges.get(source)) if (--incoming[dest] == 0) ready.add(dest);
        }
    }

    private record WalkFrame(LegacyModRecord mod, java.util.Iterator<LegacyModRecord> edges) {}

    private static String dependencyTarget(String target) {
        String id = target.trim();
        int at = id.indexOf('@');
        if (at >= 0) id = id.substring(0, at).trim();
        return LegacyConfig.modAlias(id);
    }

    private static String key(String version, String id) {
        return version + ":" + id.toLowerCase(Locale.ROOT);
    }

    /** Match within the caller's runtime family, preferring the exact Minecraft version. */
    private static LegacyModRecord compatible(Iterable<LegacyModRecord> mods, String id, String version) {
        if (id == null) return null;
        LegacyModRecord fallback = null;
        for (LegacyModRecord mod : mods) {
            if (!mod.legacyId.equalsIgnoreCase(id) && !mod.modernId.equalsIgnoreCase(id)) continue;
            if (mod.version.equals(version)) return mod;
            if (family(mod.version).equals(family(version))) fallback = mod;
        }
        return fallback;
    }

    public static synchronized LegacyModRecord byLegacyId(String id, String version) {
        return compatible(MODS, id, version);
    }

    public static synchronized List<LegacyModRecord> all() {
        return Collections.unmodifiableList(new ArrayList<>(MODS));
    }

    public static synchronized LegacyModRecord byLegacyId(String id) {
        return id == null ? null : BY_LEGACY_ID.get(id.toLowerCase(Locale.ROOT));
    }

    /** Resolves either a legacy id ({@code BuildCraft|Core}) or a modern id ({@code buildcraft_core}). */
    public static synchronized LegacyModRecord find(String id) {
        if (id == null) return null;
        // The isolated FML id identifies one copy even when registry namespaces remain shared.
        for (LegacyModRecord m : MODS) if (m.container != null && m.container.getModId().equals(id)) return m;
        LegacyModRecord r = byLegacyId(id);
        if (r != null) return r;
        for (LegacyModRecord m : MODS) if (m.modernId.equals(id)) return m;
        return null;
    }

    /**
     * Whether {@code id} (legacy or modern id) names only legacy mods of versions other than {@code version}. A mod's
     * integration with another version of a mod cannot work (1.12.2 Botania's Thaumcraft 6 support crashed on 1.7.10's
     * Thaumcraft 4), so for its isModLoaded such a mod is absent.
     */
    public static synchronized boolean onlyOtherVersions(String id, String version) {
        boolean other = false;
        for (LegacyModRecord m : MODS) {
            if (!m.legacyId.equalsIgnoreCase(id) && !m.modernId.equalsIgnoreCase(id)) continue;
            if (family(m.version).equals(family(version))) return false;
            other = true;
        }
        return other;
    }

    /** True when at least one loaded legacy mod runs on the platform family of {@code version} (see {@link #family}). */
    public static synchronized boolean hasFamily(String version) {
        String wanted = family(version);
        for (LegacyModRecord mod : MODS) if (family(mod.version).equals(wanted)) return true;
        return false;
    }

    /**
     * True when {@code id} is the id of a modern (non-legacy) mod that is loaded: a legacy mod of the same name (TerraFirmaCraft 1.12.2 next to
     * TerraFirmaCraft 4.x; the legacy one loads as {@code tfc_legacy}) must not register things in a registry both of them write to under that
     * name (saved data files, Patchouli multiblocks).
     */
    public static synchronized boolean sharedWithModernMod(String id) {
        try {
            var list = net.neoforged.fml.ModList.get();
            if (list == null || !list.isLoaded(id)) return false;
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
        for (var m : MODS) if (id.equals(m.container.getModId())) return false;
        return true;
    }

    public static synchronized boolean isEmpty() {
        return MODS.isEmpty();
    }
}
