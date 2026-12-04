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
        BY_LEGACY_ID.put(mod.legacyId.toLowerCase(Locale.ROOT), mod);
    }

    /**
     * All mods in dependency order. {@code after:X} / {@code required-after:X} add an edge from X to this mod;
     * {@code before:X} / {@code required-before:X} add an edge from this mod to X. Unconstrained mods retain the
     * historical order: coremod jars first, then by id.
     */
    public static synchronized List<LegacyModRecord> ordered() {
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

        // FML tolerates dependency cycles. Keep deterministic startup rather than dropping mods, and make the
        // unresolved ordering visible so the author can fix the declarations.
        if (out.size() != nodes.size()) {
            List<LegacyModRecord> cycle = nodes.stream().filter(mod -> indegree.get(mod) > 0)
                    .sorted(Comparator.comparingInt(stableIndex::get)).toList();
            String cycleIds = cycle.stream().map(mod -> mod.legacyId.toLowerCase(Locale.ROOT)).sorted()
                    .collect(java.util.stream.Collectors.joining(","));
            if (REPORTED_ORDER_CYCLES.add(cycleIds)) {
                org.apache.logging.log4j.LogManager.getLogger("LegacyConnector")
                        .warn("Ignoring cyclic legacy mod dependency ordering among: {}",
                                cycle.stream().map(mod -> mod.legacyId).toList());
            }
            out.addAll(cycle);
        }
        return out;
    }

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
