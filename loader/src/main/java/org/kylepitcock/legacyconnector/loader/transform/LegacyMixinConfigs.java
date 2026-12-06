package org.kylepitcock.legacyconnector.loader.transform;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.kylepitcock.legacyconnector.loader.LegacyJar;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

/**
 * Mixin configs shipped by a 1.12.2 mod (MixinBooter / Mixin 0.7 style: {@code MixinConfigs} manifest attribute, early and late
 * mixin loaders; all of them leave the config json in the jar). They are registered with NeoForge through {@code [[mixins]]} in the
 * generated {@code neoforge.mods.toml}, so Mixin applies them like any modern mod's.
 *
 * <p>Only mixins that target a class of a translated legacy jar survive: mixins aimed at vanilla Minecraft or Forge classes cannot
 * apply (the 1.12 classes are shim classes here, with other members). The config is rewritten to be harmless: renamed to
 * {@code legacyconnector.legacy.*} (the name the runtime mixin guard recognizes as ours), not required, no refmap (the names in
 * the annotations are the mod's own deobfuscated ones) and no config plugin (it runs legacy launcher code).
 */
final class LegacyMixinConfigs {
    static final String PREFIX = "legacyconnector.legacy.";
    private static final String MIXIN_DESC = "Lorg/spongepowered/asm/mixin/Mixin;";
    private static final Gson GSON = new Gson();

    private LegacyMixinConfigs() {}

    /**
     * Moves the mixin configs found in {@code other} to their rewritten form, returning the notes to report. The resource names of
     * the rewritten configs are added to {@code jar.mixinConfigResources}.
     */
    static List<String> apply(LegacyJar jar, Map<String, byte[]> other, Map<String, ClassNode> nodes, Hierarchy hierarchy) {
        return apply(jar, other, nodes, hierarchy, null);
    }

    /** As {@link #apply(LegacyJar, Map, Map, Hierarchy)}; every mixin class that is not applied is added to {@code droppedOut} (dotted names), when given. */
    static List<String> apply(LegacyJar jar, Map<String, byte[]> other, Map<String, ClassNode> nodes, Hierarchy hierarchy, java.util.Set<String> droppedOut) {
        List<String> notes = new ArrayList<>();
        List<String> candidates = new ArrayList<>();
        for (var e : other.entrySet()) {
            String name = e.getKey();
            if (!name.endsWith(".json") || name.startsWith("assets/") || name.startsWith("data/") || name.startsWith("META-INF/")) continue;
            if (e.getValue().length > 512 * 1024 || !contains(e.getValue(), "\"package\"")) continue;
            candidates.add(name);
        }
        String jarKey = jar.fileName().replaceAll("(?i)\\.jar$", "").replaceAll("[^A-Za-z0-9_-]", "_");
        for (String name : candidates) {
            try {
                JsonElement parsed = GSON.fromJson(new String(other.get(name), StandardCharsets.UTF_8), JsonElement.class);
                if (parsed == null || !parsed.isJsonObject()) continue;
                JsonObject cfg = parsed.getAsJsonObject();
                if (!cfg.has("package") || !cfg.get("package").isJsonPrimitive()) continue;
                if (!org.kylepitcock.legacyconnector.loader.transform.compat.MixinAdmissionPolicy.admit(jar, name)) {
                    notes.add("Mixin config " + name + ": disabled by its legacy configuration or the configuration could not be read; not applied");
                    continue;
                }
                String pkg = cfg.get("package").getAsString().replace('.', '/') + "/";
                int total = 0, kept = 0;
                List<String> dropped = new ArrayList<>();
                // which mixin classes of the jar apply: a mixin whose superclass is a mixin that does not apply cannot apply either (Mixin
                // fails the whole target class, and a failed super call is a fatal transformer error)
                java.util.Set<String> mixinClasses = new java.util.HashSet<>(), ok = new java.util.HashSet<>();
                for (String section : new String[] {"mixins", "client", "server"}) {
                    if (!cfg.has(section) || !cfg.get(section).isJsonArray()) continue;
                    for (JsonElement m : cfg.getAsJsonArray(section)) {
                        String cls = pkg + m.getAsString().replace('.', '/');
                        mixinClasses.add(cls);
                        ClassNode node = nodes.get(cls);
                        if (node != null && !missingSpongeListenerType(node, hierarchy) && targetsLegacy(node, nodes, hierarchy)) ok.add(cls);
                    }
                }
                for (boolean changed = true; changed; ) {
                    changed = false;
                    for (var it = ok.iterator(); it.hasNext(); ) {
                        String cls = it.next();
                        for (String sup = nodes.get(cls).superName; sup != null && mixinClasses.contains(sup); sup = nodes.containsKey(sup) ? nodes.get(sup).superName : null) {
                            if (!ok.contains(sup)) {
                                it.remove();
                                changed = true;
                                break;
                            }
                        }
                    }
                }
                for (String section : new String[] {"mixins", "client", "server"}) {
                    if (!cfg.has(section) || !cfg.get(section).isJsonArray()) continue;
                    JsonArray in = cfg.getAsJsonArray(section);
                    JsonArray out = new JsonArray();
                    for (JsonElement m : in) {
                        total++;
                        if (ok.contains(pkg + m.getAsString().replace('.', '/'))) {
                            out.add(m);
                            kept++;
                        } else {
                            dropped.add(m.getAsString());
                            if (droppedOut != null) droppedOut.add((pkg + m.getAsString().replace('.', '/')).replace('/', '.'));
                        }
                    }
                    cfg.add(section, out);
                }
                if (total == 0) continue; // not a mixin config after all
                if (kept == 0) {
                    notes.add("Mixin config " + name + ": none of its " + total + " mixin(s) target a translated mod class; not applied");
                    continue;
                }
                cfg.addProperty("required", false);
                // LaunchWrapper selected these phases before mod construction. NeoForge registers translated configs
                // in DEFAULT; retaining the old selector prevents even a valid mixin on a translated class from running.
                if (cfg.has("target") && cfg.get("target").isJsonPrimitive()) {
                    String phase = cfg.get("target").getAsString();
                    if ("@env(INIT)".equalsIgnoreCase(phase) || "@env(PREINIT)".equalsIgnoreCase(phase)) cfg.remove("target");
                }
                cfg.remove("refmap");
                if (!org.kylepitcock.legacyconnector.loader.transform.compat.ZenUtilsPlugin1122.admit(jar, name, cfg)) cfg.remove("plugin");
                JsonObject injectors = cfg.has("injectors") && cfg.get("injectors").isJsonObject() ? cfg.getAsJsonObject("injectors") : new JsonObject();
                injectors.addProperty("defaultRequire", 0);
                cfg.add("injectors", injectors);
                String out = PREFIX + jarKey + "." + name;
                other.remove(name);
                other.put(out, GSON.toJson(cfg).getBytes(StandardCharsets.UTF_8));
                jar.mixinConfigResources.add(out);
                notes.add("Mixin config " + name + ": " + kept + " of " + total + " mixin(s) target translated mod classes or legacy API classes that have their members and are applied"
                        + (dropped.isEmpty() ? "" : "; not applied: " + String.join(", ", dropped.subList(0, Math.min(8, dropped.size()))) + (dropped.size() > 8 ? ", ..." : "")));
            } catch (RuntimeException ex) {
                notes.add("Mixin config " + name + " could not be read: " + ex);
            }
        }
        return notes;
    }

    /** A Sponge event listener merged into an otherwise usable target cannot be reflected when
     * its event API is absent.  Sponge platform mixins are optional on the Forge host: keep them
     * when the listener and event classes are available, and do not invent Sponge event classes. */
    private static boolean missingSpongeListenerType(ClassNode mixin, Hierarchy hierarchy) {
        for (var method : mixin.methods) {
            if (!hasAnnotation(method.visibleAnnotations, "Lorg/spongepowered/api/event/Listener;")
                    && !hasAnnotation(method.invisibleAnnotations, "Lorg/spongepowered/api/event/Listener;")) continue;
            for (org.objectweb.asm.Type type : org.objectweb.asm.Type.getArgumentTypes(method.desc)) {
                while (type.getSort() == org.objectweb.asm.Type.ARRAY) type = type.getElementType();
                if (type.getSort() == org.objectweb.asm.Type.OBJECT
                        && type.getInternalName().startsWith("org/spongepowered/api/")
                        && hierarchy.isAbsent(type.getInternalName())) return true;
            }
        }
        return false;
    }

    private static final String LOCAL_CAPTURE = "Lorg/spongepowered/asm/mixin/injection/callback/LocalCapture;";

    /**
     * Makes the injectors of a legacy mixin class soft: one that cannot apply to the translated or shim class is skipped. The config's
     * {@code defaultRequire: 0} does not reach an injector with its own {@code require}, nor a local capture that fails hard; either made
     * Mixin fail the whole target class (MalisisCore's mixins took CodeChickenLib and every mod after it down, #393). Returns the number
     * of annotation values changed.
     */
    static int relaxInjectors(ClassNode mixin) {
        if (mixin.invisibleAnnotations == null || mixin.invisibleAnnotations.stream().noneMatch(a -> MIXIN_DESC.equals(a.desc))) return 0;
        int changed = 0;
        for (var m : mixin.methods) {
            for (AnnotationNode a : anns(m.visibleAnnotations, m.invisibleAnnotations)) {
                if (!a.desc.startsWith("Lorg/spongepowered/asm/mixin/injection/") && !a.desc.startsWith("Lcom/llamalad7/mixinextras/injector/")) continue;
                if (a.values == null) continue;
                for (int i = 0; i + 1 < a.values.size(); i += 2) {
                    Object key = a.values.get(i), value = a.values.get(i + 1);
                    if ("require".equals(key) && value instanceof Integer n && n > 0) {
                        a.values.set(i + 1, 0);
                        changed++;
                    } else if ("locals".equals(key) && value instanceof String[] e && e.length == 2 && LOCAL_CAPTURE.equals(e[0])
                            && !"CAPTURE_FAILSOFT".equals(e[1]) && !"NO_CAPTURE".equals(e[1])) {
                        a.values.set(i + 1, new String[] {LOCAL_CAPTURE, "CAPTURE_FAILSOFT"});
                        changed++;
                    }
                }
            }
        }
        return changed;
    }

    static void redirectRegistration(ClassNode node) {
        for (var method : node.methods) {
            for (var insn : method.instructions) {
                if (!(insn instanceof MethodInsnNode call) || call.getOpcode() != Opcodes.INVOKESTATIC
                        || !call.owner.equals("org/spongepowered/asm/mixin/Mixins")) continue;
                String argument;
                if (call.name.equals("addConfiguration")) argument = "Ljava/lang/String;";
                else if (call.name.equals("addConfigurations")) argument = "[Ljava/lang/String;";
                else continue;
                if (call.desc.equals("(" + argument + ")V")
                        || call.desc.equals("(" + argument + "Lorg/spongepowered/asm/mixin/extensibility/IMixinConfigSource;)V")) {
                    call.owner = "org/kylepitcock/legacyconnector/mixinplugin/LegacyMixinRegistration";
                }
            }
        }
    }

    /** ASM relocates annotation class literals, but member selectors store JVM descriptors as ordinary strings. */
    static void relocateSelectors(ClassNode node, LegacyRemapper remapper) {
        if (!hasAnnotation(node.invisibleAnnotations, MIXIN_DESC)) return;
        for (var method : node.methods) {
            for (var annotation : anns(method.visibleAnnotations, method.invisibleAnnotations)) {
                if (annotation.desc.startsWith("Lorg/spongepowered/asm/mixin/injection/") || annotation.desc.startsWith("Lcom/llamalad7/mixinextras/injector/")) {
                    relocateSelectorValues(annotation, remapper);
                }
            }
        }
    }

    private static final java.util.regex.Pattern JVM_OBJECT = java.util.regex.Pattern.compile("L([\\w$/]+);");

    private static void relocateSelectorValues(AnnotationNode annotation, LegacyRemapper remapper) {
        if (annotation.values == null) return;
        for (int i = 0; i < annotation.values.size(); i += 2) {
            String key = (String) annotation.values.get(i);
            Object value = annotation.values.get(i + 1);
            if (value instanceof List<?> list) {
                List<Object> replacements = new ArrayList<>(list.size());
                for (Object item : list) replacements.add(relocateSelectorValue(key, item, remapper));
                annotation.values.set(i + 1, replacements);
            } else {
                annotation.values.set(i + 1, relocateSelectorValue(key, value, remapper));
            }
        }
    }

    private static Object relocateSelectorValue(String key, Object value, LegacyRemapper remapper) {
        if (value instanceof AnnotationNode nested) relocateSelectorValues(nested, remapper);
        if (!(value instanceof String text) || !("method".equals(key) || "target".equals(key)) || text.startsWith("/") || text.startsWith("@")) return value;
        return JVM_OBJECT.matcher(text).replaceAll(match -> java.util.regex.Matcher.quoteReplacement("L" + remapper.mapType(match.group(1)) + ";"));
    }

    /**
     * A shim implements the same member with different bytecode. Mixin itself compares the locals at the injection site:
     * matching captures still run, while a mismatch must not prevent the entire target class from loading.
     */
    static int softenShimLocalCapture(ClassNode mixin, Hierarchy hierarchy) {
        if (!targetsOnlyShims(mixin, hierarchy)) return 0;
        int changed = 0;
        for (var method : mixin.methods) {
            for (AnnotationNode a : anns(method.visibleAnnotations, method.invisibleAnnotations)) {
                if (!"Lorg/spongepowered/asm/mixin/injection/Inject;".equals(a.desc) || a.values == null) continue;
                int locals = -1, require = -1;
                for (int i = 0; i < a.values.size(); i += 2) {
                    if ("locals".equals(a.values.get(i))) locals = i + 1;
                    if ("require".equals(a.values.get(i))) require = i + 1;
                }
                if (locals < 0 || !(a.values.get(locals) instanceof String[] capture) || capture.length != 2
                        || !"Lorg/spongepowered/asm/mixin/injection/callback/LocalCapture;".equals(capture[0])
                        || !capture[1].startsWith("CAPTURE_")) continue;
                boolean required = require >= 0 && a.values.get(require) instanceof Integer n && n > 0;
                if ("CAPTURE_FAILSOFT".equals(capture[1]) && !required) continue;
                a.values.set(locals, new String[] {capture[0], "CAPTURE_FAILSOFT"});
                if (required) a.values.set(require, 0);
                changed++;
            }
        }
        return changed;
    }

    private static boolean targetsOnlyShims(ClassNode mixin, Hierarchy hierarchy) {
        if (mixin.invisibleAnnotations == null) return false;
        for (AnnotationNode a : mixin.invisibleAnnotations) {
            if (!MIXIN_DESC.equals(a.desc) || a.values == null) continue;
            boolean found = false;
            for (int i = 0; i < a.values.size(); i += 2) {
                if (!("value".equals(a.values.get(i)) || "targets".equals(a.values.get(i)))) continue;
                if (!(a.values.get(i + 1) instanceof List<?> targets)) return false;
                for (Object target : targets) {
                    String name = target instanceof Type t ? t.getInternalName() : String.valueOf(target).replace('.', '/');
                    if (!hierarchy.isShim(name)) return false;
                    found = true;
                }
            }
            return found;
        }
        return false;
    }

    private static boolean targetsLegacy(ClassNode mixin, Map<String, ClassNode> nodes, Hierarchy hierarchy) {
        List<AnnotationNode> annotations = mixin.invisibleAnnotations;
        if (annotations == null) return false;
        for (AnnotationNode a : annotations) {
            if (!MIXIN_DESC.equals(a.desc) || a.values == null) continue;
            for (int i = 0; i + 1 < a.values.size(); i += 2) {
                String key = (String) a.values.get(i);
                Object value = a.values.get(i + 1);
                if (!(value instanceof List<?> list)) continue;
                for (Object o : list) {
                    String target = o instanceof Type t ? t.getInternalName() : key.equals("targets") ? String.valueOf(o).replace('.', '/') : null;
                    if (target == null) continue;
                    if (nodes.containsKey(target) || hierarchy.isLocal(target) || hierarchy.isPeer(target)) return true;
                    // a mixin on a vanilla class the shim has (EntityWolf: Wolf Armor and Storage makes it implement its IArmoredWolf):
                    // the shim class is what the mod sees at run time, so the mixin applies there when its @Shadow/@Accessor members exist
                    if (hierarchy.isShim(target) && shadowsExist(mixin, target, hierarchy) && injectorsResolve(mixin, target, hierarchy)) return true;
                }
            }
        }
        return false;
    }

    /**
     * Before translation (legacy names): a mixin on a vanilla class reads and writes that class's fields through {@code @Shadow} copies
     * ({@code this.isDead}, {@code this.motionX}). Most of those are virtual on the shim class (a view of a vanilla wolf answers the
     * modern wolf's position, not a field), so the copies would read stale values. Every access of a shadowed field in the jar's mixin
     * classes is made an access of the target class instead, which the translation turns into the shim's accessor like any mod code,
     * and the {@code @Shadow} field declarations are dropped (no shadow is left for Mixin to look up). Mixins on the jar's own classes are
     * left alone. Returns the notes for the report.
     */
    static List<String> retargetShadowFields(Map<String, byte[]> classes) {
        Map<String, ClassNode> mixins = new java.util.HashMap<>();
        Map<String, String> target = new java.util.HashMap<>();
        for (var e : classes.entrySet()) {
            byte[] b = e.getValue();
            if (!contains(b, MIXIN_DESC) || !contains(b, SHADOW_DESC)) {
                if (contains(b, MIXIN_DESC)) {
                    // a mixin without shadows of its own can still inherit some from a mixin superclass: keep it for the chain walk
                    ClassNode n = read(b);
                    String t = n == null ? null : vanillaTarget(n, classes);
                    if (t != null) {
                        mixins.put(n.name, n);
                        target.put(n.name, t);
                    }
                }
                continue;
            }
            ClassNode n = read(b);
            if (n == null) continue;
            String t = vanillaTarget(n, classes);
            if (t == null) continue;
            mixins.put(n.name, n);
            target.put(n.name, t);
        }
        if (mixins.isEmpty()) return List.of();
        // the shadow fields each mixin sees: its own and its mixin superclasses'
        Map<String, java.util.Set<String>> shadows = new java.util.HashMap<>();
        for (ClassNode n : mixins.values()) {
            java.util.Set<String> names = new java.util.HashSet<>();
            for (ClassNode c = n; c != null; c = mixins.get(c.superName)) {
                for (var f : c.fields) if (hasAnnotation(anns(f.visibleAnnotations, f.invisibleAnnotations), SHADOW_DESC)) names.add(f.name);
            }
            shadows.put(n.name, names);
        }
        int moved = 0;
        java.util.Set<String> changed = new java.util.HashSet<>();
        for (ClassNode n : mixins.values()) {
            for (var m : n.methods) {
                for (var insn : m.instructions) {
                    if (!(insn instanceof org.objectweb.asm.tree.FieldInsnNode f)) continue;
                    var seen = shadows.get(f.owner);
                    if (seen == null || !seen.contains(f.name)) continue;
                    f.owner = target.get(f.owner);
                    moved++;
                    changed.add(n.name);
                }
            }
        }
        for (ClassNode n : mixins.values()) {
            if (n.fields.removeIf(f -> hasAnnotation(anns(f.visibleAnnotations, f.invisibleAnnotations), SHADOW_DESC))) changed.add(n.name);
        }
        for (String name : changed) {
            org.objectweb.asm.ClassWriter w = new org.objectweb.asm.ClassWriter(0);
            mixins.get(name).accept(w);
            classes.put(name, w.toByteArray());
        }
        return moved == 0 ? List.of() : List.of("Mixins on vanilla classes: " + moved + " access(es) of @Shadow fields in " + changed.size()
                + " mixin class(es) go to the vanilla class's fields (translated like the mod's own code)");
    }

    private static ClassNode read(byte[] b) {
        try {
            ClassNode n = new ClassNode();
            new org.objectweb.asm.ClassReader(b).accept(n, 0);
            return n;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** The single vanilla Minecraft/Forge class a mixin targets (not one of the jar's own classes), or null. */
    private static String vanillaTarget(ClassNode mixin, Map<String, byte[]> classes) {
        if (mixin.invisibleAnnotations == null) return null;
        String found = null;
        for (AnnotationNode a : mixin.invisibleAnnotations) {
            if (!MIXIN_DESC.equals(a.desc) || a.values == null) continue;
            for (int i = 0; i + 1 < a.values.size(); i += 2) {
                String key = (String) a.values.get(i);
                if (!(a.values.get(i + 1) instanceof List<?> list)) continue;
                for (Object o : list) {
                    String t = o instanceof Type type ? type.getInternalName() : key.equals("targets") ? String.valueOf(o).replace('.', '/') : null;
                    if (t == null) continue;
                    if (classes.containsKey(t) || !(t.startsWith("net/minecraft/") || t.startsWith("net/minecraftforge/"))) return null;
                    if (found != null && !found.equals(t)) return null; // several targets: a shadow access has no single owner
                    found = t;
                }
            }
        }
        return found;
    }

    private static final String SHADOW_DESC = "Lorg/spongepowered/asm/mixin/Shadow;";
    private static final String ACCESSOR_DESC = "Lorg/spongepowered/asm/mixin/gen/Accessor;";
    private static final String INVOKER_DESC = "Lorg/spongepowered/asm/mixin/gen/Invoker;";

    /**
     * An accessor of a virtual shim field must call its live instance bridge, not the phantom
     * storage field. Keep the original accessor interface and callers: Mixin adds it to the
     * actual shim class, including when another jar casts a value to that interface.
     */
    static int bridgeVirtualAccessors(ClassNode mixin, Hierarchy hierarchy) {
        if (mixin.invisibleAnnotations == null) return 0;
        String target = null;
        for (AnnotationNode a : mixin.invisibleAnnotations) {
            if (!MIXIN_DESC.equals(a.desc) || a.values == null) continue;
            for (int i = 0; i + 1 < a.values.size(); i += 2) {
                String key = (String) a.values.get(i);
                if (!("value".equals(key) || "targets".equals(key)) || !(a.values.get(i + 1) instanceof List<?> list)) continue;
                for (Object value : list) {
                    String name = value instanceof Type t ? t.getInternalName() : String.valueOf(value).replace('.', '/');
                    if (target != null && !target.equals(name)) return 0;
                    target = name;
                }
            }
        }
        if (target == null || !hierarchy.isShim(target)) return 0;
        var targetInfo = hierarchy.find(target);
        if (targetInfo == null) return 0;
        int changed = 0;
        for (var method : mixin.methods) {
            if ((method.access & Opcodes.ACC_STATIC) != 0) continue;
            AnnotationNode accessor = null;
            for (AnnotationNode a : anns(method.visibleAnnotations, method.invisibleAnnotations)) {
                if (ACCESSOR_DESC.equals(a.desc)) { accessor = a; break; }
            }
            if (accessor == null) continue;
            Type[] args = Type.getArgumentTypes(method.desc);
            Type ret = Type.getReturnType(method.desc);
            String operation;
            if (args.length == 0 && ret.getSort() != Type.VOID) operation = "get";
            else if (args.length == 1 && ret.getSort() == Type.VOID) operation = "set";
            else continue;
            String field = annotationValue(List.of(accessor));
            if (field == null || field.isEmpty()) field = accessorName(method.name);
            if (field == null) continue;
            String bridge = "mcc$" + operation + "$" + field;
            Integer access = targetInfo.methods.get(bridge + method.desc);
            if (access == null || (access & (Opcodes.ACC_STATIC | Opcodes.ACC_ABSTRACT)) != 0) continue;
            accessor.desc = INVOKER_DESC;
            if (accessor.values == null) accessor.values = new ArrayList<>();
            boolean named = false;
            for (int i = 0; i + 1 < accessor.values.size(); i += 2) {
                if ("value".equals(accessor.values.get(i))) { accessor.values.set(i + 1, bridge); named = true; break; }
            }
            if (!named) { accessor.values.add("value"); accessor.values.add(bridge); }
            changed++;
        }
        return changed;
    }

    /** Match Mixin's inflection: an entirely uppercase target, such as getHASH, stays uppercase. */
    private static String accessorName(String method) {
        for (String prefix : new String[] {"get", "set", "is", "call", "invoke"}) {
            if (!method.startsWith(prefix) || method.length() <= prefix.length()) continue;
            String suffix = method.substring(prefix.length());
            return suffix.equals(suffix.toUpperCase(java.util.Locale.ROOT)) ? suffix
                    : Character.toLowerCase(suffix.charAt(0)) + suffix.substring(1);
        }
        return null;
    }

    /** True when every @Shadow, @Accessor and @Invoker of the mixin names a member the shim class (or a shim supertype) has. */
    static boolean shadowsExist(ClassNode mixin, String target, Hierarchy hierarchy) {
        for (var f : mixin.fields) {
            if (hasAnnotation(anns(f.visibleAnnotations, f.invisibleAnnotations), SHADOW_DESC) && !hasField(target, f.name, hierarchy)) return false;
        }
        for (var m : mixin.methods) {
            if (hasAnnotation(anns(m.visibleAnnotations, m.invisibleAnnotations), SHADOW_DESC)) {
                if (!hasMethod(target, m.name, hierarchy)) return false;
            } else if (hasAnnotation(anns(m.visibleAnnotations, m.invisibleAnnotations), ACCESSOR_DESC) || hasAnnotation(anns(m.visibleAnnotations, m.invisibleAnnotations), INVOKER_DESC)) {
                String name = annotationValue(anns(m.visibleAnnotations, m.invisibleAnnotations));
                if (name == null) {
                    name = accessorName(m.name);
                    if (name == null) return false;
                }
                boolean invoker = hasAnnotation(anns(m.visibleAnnotations, m.invisibleAnnotations), INVOKER_DESC);
                if (invoker ? !hasMethod(target, name, hierarchy) : !hasField(target, name, hierarchy)) return false;
            }
        }
        return true;
    }

    private static final String OVERWRITE_DESC = "Lorg/spongepowered/asm/mixin/Overwrite;";

    /**
     * True when every injector of the mixin (Mixin's own, and MixinExtras') names methods the shim class declares itself, and every
     * {@code @Overwrite} overwrites one: Mixin only injects into methods the target class declares, not inherited ones. The names in
     * the annotations are the mod's deobfuscated (MCP) ones, as the shim uses them. A mixin that fails this stays dropped.
     */
    static boolean injectorsResolve(ClassNode mixin, String target, Hierarchy hierarchy) {
        var info = hierarchy.find(target);
        if (info == null) return false;
        for (var m : mixin.methods) {
            for (AnnotationNode a : anns(m.visibleAnnotations, m.invisibleAnnotations)) {
                if (OVERWRITE_DESC.equals(a.desc)) {
                    if (!declares(info, m.name)) return false;
                    continue;
                }
                if (!a.desc.startsWith("Lorg/spongepowered/asm/mixin/injection/") && !a.desc.startsWith("Lcom/llamalad7/mixinextras/injector/")) continue;
                if (a.values == null) continue;
                for (int i = 0; i + 1 < a.values.size(); i += 2) {
                    if (!"method".equals(a.values.get(i))) continue;
                    Object v = a.values.get(i + 1);
                    if (!(v instanceof List<?> list) || list.isEmpty()) return false;
                    for (Object o : list) {
                        String name = methodName(String.valueOf(o));
                        if (name.isEmpty() || !declares(info, name)) return false;
                    }
                }
            }
        }
        return true;
    }

    private static boolean declares(org.kylepitcock.legacyconnector.loader.shim.ClassInfo info, String name) {
        for (String k : info.methods.keySet()) if (k.startsWith(name + "(")) return true;
        return false;
    }

    /** The bare method name of a Mixin selector: {@code Lowner;name(desc)ret}, {@code name(desc)ret}, {@code name}. */
    private static String methodName(String selector) {
        String s = selector.trim();
        if (s.startsWith("L")) {
            int semi = s.indexOf(';');
            if (semi > 0 && semi < s.length() - 1) s = s.substring(semi + 1);
        }
        int paren = s.indexOf('(');
        if (paren >= 0) s = s.substring(0, paren);
        return s;
    }

    /** Both annotation lists of a member (Mixin's @Shadow, @Inject, @Accessor are runtime-visible, @Mixin is not). */
    private static List<AnnotationNode> anns(List<AnnotationNode> visible, List<AnnotationNode> invisible) {
        if (visible == null) return invisible == null ? List.of() : invisible;
        if (invisible == null) return visible;
        List<AnnotationNode> all = new ArrayList<>(visible);
        all.addAll(invisible);
        return all;
    }

    private static boolean hasAnnotation(List<AnnotationNode> list, String desc) {
        if (list == null) return false;
        for (AnnotationNode a : list) if (desc.equals(a.desc)) return true;
        return false;
    }

    private static String annotationValue(List<AnnotationNode> list) {
        if (list == null) return null;
        for (AnnotationNode a : list) {
            if (!ACCESSOR_DESC.equals(a.desc) && !INVOKER_DESC.equals(a.desc)) continue;
            if (a.values == null) return null;
            for (int i = 0; i + 1 < a.values.size(); i += 2) {
                if ("value".equals(a.values.get(i)) && a.values.get(i + 1) instanceof String s) return s;
            }
        }
        return null;
    }

    private static boolean hasField(String owner, String name, Hierarchy hierarchy) {
        for (String c = owner; c != null && c.startsWith("legacyconnector/"); ) {
            var info = hierarchy.find(c);
            if (info == null) return false;
            if (info.hasFieldNamed(name)) return true;
            if (hierarchy.shim().contains(c) && info.methods.keySet().stream().anyMatch(k -> k.startsWith("mcc$get$" + name + "("))) return true;
            c = info.superName;
        }
        return false;
    }

    private static boolean hasMethod(String owner, String name, Hierarchy hierarchy) {
        for (String c = owner; c != null && c.startsWith("legacyconnector/"); ) {
            var info = hierarchy.find(c);
            if (info == null) return false;
            for (String k : info.methods.keySet()) if (k.startsWith(name + "(")) return true;
            c = info.superName;
        }
        return false;
    }

    private static boolean contains(byte[] data, String needle) {
        return new String(data, StandardCharsets.ISO_8859_1).contains(needle);
    }
}
