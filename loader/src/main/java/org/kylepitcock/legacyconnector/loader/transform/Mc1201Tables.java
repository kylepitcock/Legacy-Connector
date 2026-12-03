package org.kylepitcock.legacyconnector.loader.transform;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Map;

/**
 * The Minecraft 1.20.1 to 1.21.1 migration tables ({@code legacyconnector/forward/1.20.1/mc-*.tsv}, formats in each file's header):
 * <ul>
 *   <li>{@code mc-classes.tsv}: class renames;</li>
 *   <li>{@code mc-members.tsv}: method and field renames;</li>
 *   <li>{@code mc-calls.tsv}: calls (and constructors) redirected to a static helper in {@link #HELPER_PACKAGE};</li>
 *   <li>{@code mc-fields.tsv}: static fields whose name or type changed;</li>
 *   <li>{@code mc-bridges.tsv}: methods a mod overrides whose signature changed (bridge method generation).</li>
 * </ul>
 */
public final class Mc1201Tables {
    /** The stage whose tables this engine instance reads (stage D, 1.20.1 to 1.21.1, until more stages are enabled). */
    static final ForwardStage STAGE = ForwardStage.D_1201;
    static final String HELPER_PACKAGE = STAGE.helperPackage();

    /** A call redirected to {@code helper.helperName helperDesc} (the receiver is the first parameter of an instance method). */
    record Call(String owner, String name, String desc, String helper, String helperName, String helperDesc) {}
    // helperDesc null: derived at the call site (receiver first for instance calls, the constructed object returned for constructors)

    /** A static field read: {@code GETSTATIC owner.newName:newDesc}, then {@code post}: none, {@code value} (Holder.value + cast) or a helper method. */
    record Field(String owner, String name, String desc, String newName, String newDesc, String post) {}

    /** A changed override; argument tokens: index into the new parameters, {@code this}, {@code Helper.method@index}, or {@code Helper.method@this}. */
    record Bridge(String owner, String oldName, String oldDesc, String newName, String newDesc, List<String> args, String ret, int remember) {}

    final Map<String, String> classes = new HashMap<>();
    /** key: owner.name+desc (desc "*" for any) to the new name. */
    final Map<String, String> members = new HashMap<>();
    final Map<String, Call> calls = new HashMap<>();
    final Map<String, Field> fields = new HashMap<>();
    final List<Bridge> bridges = new ArrayList<>();
    /** Overrides of methods that became final in 1.21.1: owner, name, descriptor, new name ({@code -}: no replacement, the override is disabled). */
    final List<String[]> overrides = new ArrayList<>();
    /** lib-lambdas.tsv: functional interface + sam name + old descriptor to its row (interface, sam, old descriptor, new descriptor, converters). */
    final java.util.Map<String, String[]> lambdas = new java.util.HashMap<>();

    private Map<String, Call> specialByDesc;

    /** The {@code @special} (super call) rule for a method name and descriptor whatever its owner, if exactly one owner has one; else null. */
    synchronized Call specialRuleFor(String name, String desc) {
        if (specialByDesc == null) {
            Map<String, Call> m = new HashMap<>();
            Set<String> ambiguous = new HashSet<>();
            for (Map.Entry<String, Call> e : calls.entrySet()) {
                String k = e.getKey();
                if (!k.endsWith("@special") || e.getValue().helper().startsWith("=")) continue;
                String key = k.substring(k.indexOf('.') + 1, k.length() - "@special".length());
                if (m.putIfAbsent(key, e.getValue()) != null) ambiguous.add(key);
            }
            for (String a : ambiguous) m.remove(a);
            specialByDesc = m;
        }
        return specialByDesc.get(name + desc);
    }

    private Set<String> watched;

    /** Names of methods the tables mention (calls, overrides and bridges): what another jar's class must say about itself so subclasses can be judged. */
    synchronized Set<String> watchedMethodNames() {
        if (watched != null) return watched;
        Set<String> out = new HashSet<>();
        for (String k : calls.keySet()) {
            int dot = k.indexOf('.');
            int paren = k.indexOf('(');
            if (dot > 0 && paren > dot) out.add(k.substring(dot + 1, paren));
        }
        for (Bridge b : bridges) {
            out.add(b.oldName());
            out.add(b.newName());
        }
        for (String[] o : overrides) out.add(o[1]);
        return watched = out;
    }

    private static volatile Mc1201Tables instance;
    /** Package roots (internal names, trailing slash) of libraries whose 1.20.1 jar is translated as the fallback: their {@code lib-*.tsv} rows are off. */
    private static volatile Set<String> fallbackRoots = Set.of();

    /**
     * The 1.20.1 build of a library (GeckoLib 4.8) that the pack carries instead of the native 1.21.1 one is the API its callers link against: the
     * {@code lib-*.tsv} rows that reshape calls to the NATIVE build's API (GeckoLib 4.9) must not apply to it or to the mods calling it, or those
     * call sites would reference members the jar does not have. Set once per launch by the locator, before any jar is translated.
     */
    public static synchronized void setFallbackRoots(Set<String> roots) {
        if (roots.equals(fallbackRoots)) return;
        fallbackRoots = Set.copyOf(roots);
        instance = null;
    }

    public static String fallbackRootsKey() {
        return new java.util.TreeSet<>(fallbackRoots).toString();
    }

    private static boolean ofFallbackLibrary(String name) {
        if (name.startsWith("L")) name = name.substring(1);
        for (String r : fallbackRoots) if (name.startsWith(r)) return true;
        return false;
    }

    static Mc1201Tables get() {
        Mc1201Tables t = instance;
        if (t == null) {
            synchronized (Mc1201Tables.class) {
                if ((t = instance) == null) instance = t = loadChain(ForwardStage.chainFrom(ForwardStage.sourceVersion()));
            }
        }
        return t;
    }

    static Mc1201Tables load() {
        return load(STAGE);
    }

    /**
     * The tables of a chain of stages (oldest first), for a jar that goes through several of them. Class renames are composed (a rename of stage 1 followed
     * by a rename of stage 2 is one row); every other table keeps the rows of all stages, later ones winning on the same key, and stays per stage in
     * meaning: calls and bridges are written against the names of their own stage, so a table that reshapes a call must be authored with that in mind.
     * One stage: its own tables, untouched.
     */
    static Mc1201Tables loadChain(List<ForwardStage> chain) {
        if (chain.size() == 1) return load(chain.get(0));
        Mc1201Tables t = new Mc1201Tables();
        List<Map<String, String>> classMaps = new ArrayList<>();
        for (ForwardStage s : chain) {
            Mc1201Tables one = load(s);
            classMaps.add(one.classes);
            t.members.putAll(one.members);
            t.calls.putAll(one.calls);
            t.fields.putAll(one.fields);
            t.bridges.addAll(one.bridges);
            t.overrides.addAll(one.overrides);
            t.lambdas.putAll(one.lambdas);
        }
        t.classes.putAll(ForwardStage.composeRenames(classMaps));
        return t;
    }

    /** The tables of one stage (engine entry point: the stage is the only thing that differs between 1.20.1 and later stages). */
    static Mc1201Tables load(ForwardStage stage) {
        Mc1201Tables t = new Mc1201Tables();
        for (String[] f : rows(stage, "mc-classes.tsv", 2)) t.classes.put(f[0], f[1]);
        for (String[] f : rows(stage, "mc-members.tsv", 4)) t.members.put(f[0] + "." + f[1] + f[2], f[3]);
        for (String[] f : rows(stage, "mc-calls.tsv", 5)) {
            String helper = f[3].contains("/") || f[3].startsWith("=") ? f[3] : stage.helperPackage() + f[3];
            String hdesc = f.length > 5 && !f[5].equals("-") ? f[5] : null;
            t.calls.put(f[0] + "." + f[1] + f[2], new Call(f[0], f[1], f[2], helper, f[4], hdesc));
        }
        for (String[] f : rows(stage, "mc-fields.tsv", 6)) t.fields.put(f[0] + "." + f[1] + ":" + f[2], new Field(f[0], f[1], f[2], f[3], f[4], f[5]));
        t.overrides.addAll(rows(stage, "mc-overrides.tsv", 4));
        for (String[] f : rows(stage, "lib-lambdas.tsv", 4)) t.lambdas.put(f[0] + "." + f[1] + f[2], f);
        for (String[] f : rows(stage, "mc-bridges.tsv", 8)) {
            List<String> args = f[5].equals("-") ? List.of() : List.of(f[5].split(","));
            t.bridges.add(new Bridge(f[0], f[1], f[2], f[3], f[4], args, f[6].equals("-") ? null : f[6], f[7].equals("-") ? -1 : Integer.parseInt(f[7])));
        }
        return t;
    }

    private java.util.Set<String> superRisk;

    /**
     * True when a bridge exists for the old method {@code name+desc} and a call rule sends calls of it (super calls included) to a static helper: the helper
     * calls the 1.21.1 method virtually, which the bridge answers with the old method again, so super calls need to be marked ({@code SuperCalls}).
     */
    boolean superCallNeedsMark(String name, String desc) {
        if (superRisk == null) {
            java.util.Set<String> redirected = new java.util.HashSet<>();
            for (var e : calls.entrySet()) {
                Call r = e.getValue();
                if (!e.getKey().endsWith("@special") && !r.helper().startsWith("=")) redirected.add(r.name() + r.desc().replace("@virtual", ""));
            }
            java.util.Set<String> out = new java.util.HashSet<>();
            for (Bridge b : bridges) if (redirected.contains(b.oldName() + b.oldDesc())) out.add(b.oldName() + b.oldDesc());
            superRisk = out;
        }
        return superRisk.contains(name + desc);
    }

    /**
     * The 1.21.1 name of a method or field (owner in the 1.20.1 class name, name already Mojang's). A field is looked up with ":" and its descriptor,
     * a method with its descriptor; the descriptor {@code *} (fields {@code :*}) matches any.
     */
    String renamedMember(String owner, String name, String desc) {
        if (members.isEmpty()) return name;
        String r = members.get(owner + "." + name + desc);
        if (r == null) r = members.get(owner + "." + name + (desc.startsWith(":") ? ":*" : "*"));
        return r != null ? r : name;
    }

    /** The rows of {@code mc-X.tsv} followed by those of {@code lib-X.tsv} (the 1.20.1 library bridges: same formats, kept in their own files). */
    private static List<String[]> rows(ForwardStage stage, String file, int min) {
        List<String[]> out = rows1(stage, file, min);
        if (file.startsWith("mc-")) {
            for (String[] f : rows1(stage, "lib-" + file.substring(3), min)) {
                if (!fallbackRoots.isEmpty() && (ofFallbackLibrary(f[0]) || file.equals("mc-classes.tsv") && ofFallbackLibrary(f[1]))) continue;
                out.add(f);
            }
        }
        return out;
    }

    private static List<String[]> rows1(ForwardStage stage, String file, int min) {
        List<String[]> out = new ArrayList<>();
        try (InputStream in = stage.open(file)) {
            if (in == null) return out;
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String l = r.readLine(); l != null; l = r.readLine()) {
                if (l.isBlank() || l.startsWith("#")) continue;
                String[] f = l.strip().split("\t", -1);
                if (f.length < min) throw new IllegalStateException("Corrupt row in " + file + ": " + l);
                out.add(f);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Corrupt table " + file, e);
        }
        return out;
    }
}
