package org.kylepitcock.legacyconnector.compat.thaumcraft;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.zip.ZipFile;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.extensibility.IMixinConfig;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Preparation evidence for the original 1.1.11 callback set; never implies injector application. */
public final class ThaumcraftFixMixinEvidence {
    private ThaumcraftFixMixinEvidence() {}
    public static final Set<String> ORIGINAL_CONFIGS = Set.of("mixin/vanilla.json", "mixin/aura.json", "mixin/block.json",
            "mixin/client.json", "mixin/entities.json", "mixin/event.json", "mixin/focus.json", "mixin/golem.json",
            "mixin/inventory.json", "mixin/item.json", "mixin/network.json", "mixin/render.json", "mixin/tile.json", "mixin/util.json");

    /** Values map original callback names to the exact owner-bound host names. */
    public static boolean prepared(Map<String, String> requested, String owner, Path originalJar) {
        if (owner == null || requested == null || !requested.keySet().equals(ORIGINAL_CONFIGS)
                || new HashSet<>(requested.values()).size() != ORIGINAL_CONFIGS.size()) return false;
        try {
            var environment = MixinEnvironment.getCurrentEnvironment();
            Object transformer = environment.getActiveTransformer();
            if (transformer == null) return false;
            Object processor = field(transformer, "processor");
            Object active = field(processor, "configs");
            if (!(active instanceof Collection<?> configs)) return false;
            var original = readOriginal(originalJar, environment.getSide());
            return verify(requested, owner, environment.getSide(), configs, original);
        } catch (ReflectiveOperationException | java.io.IOException | RuntimeException | LinkageError failure) {
            return false;
        }
    }

    static boolean verify(Map<String, String> requested, String owner, MixinEnvironment.Side side, Collection<?> configs,
            Map<String, Set<String>> originalClasses) throws ReflectiveOperationException {
        if (owner == null || requested == null || !requested.keySet().equals(ORIGINAL_CONFIGS)
                || requested.values().stream().anyMatch(v -> v == null || v.isBlank())
                || new HashSet<>(requested.values()).size() != ORIGINAL_CONFIGS.size()
                || originalClasses == null || !originalClasses.keySet().equals(ORIGINAL_CONFIGS)
                || (side != MixinEnvironment.Side.CLIENT && side != MixinEnvironment.Side.SERVER)) return false;
        Map<String, IMixinConfig> byName = new HashMap<>();
        for (Object entry : configs) {
            if (!(entry instanceof IMixinConfig config) || !requested.containsValue(config.getName())) continue;
            if (byName.putIfAbsent(config.getName(), config) != null) return false;
        }
        if (byName.size() != requested.size()) return false;
        for (var entry : requested.entrySet()) {
            IMixinConfig config = byName.get(entry.getValue());
            if (config == null || !config.hasDecoration(org.spongepowered.asm.mixin.FabricUtil.KEY_MOD_ID)
                    || !owner.equals(config.<String>getDecoration(org.spongepowered.asm.mixin.FabricUtil.KEY_MOD_ID))
                    || config.getPlugin() != null || !Boolean.TRUE.equals(field(config, "prepared"))
                    || !staticMixinsValidated(config, side, originalClasses.get(entry.getKey()))) return false;
        }
        return true;
    }

    private static boolean staticMixinsValidated(IMixinConfig config, MixinEnvironment.Side side, Set<String> original)
            throws ReflectiveOperationException {
        Object rawPackage = field(config, "mixinPackage");
        if (!(rawPackage instanceof String pkg) || pkg.isBlank()) return false;
        if (!pkg.endsWith(".")) pkg += ".";
        Set<String> expected = new LinkedHashSet<>();
        if (!add(expected, pkg, field(config, "mixinClasses"))
                || !add(expected, pkg, field(config, side == MixinEnvironment.Side.CLIENT ? "mixinClassesClient" : "mixinClassesServer"))) return false;
        if (original == null || !expected.equals(original)) return false;
        Object raw = field(config, "mixins");
        if (!(raw instanceof Collection<?> actual)) return false;
        Set<String> validated = new HashSet<>();
        for (Object entry : actual) {
            if (!(entry instanceof IMixinInfo mixin) || field(entry, "state") == null || field(entry, "pendingState") != null) return false;
            validated.add(mixin.getClassName());
        }
        return validated.equals(expected);
    }
    /** Parse the original mod jar, not the rewritten configs being audited. */
    static Map<String, Set<String>> readOriginal(Path jar, MixinEnvironment.Side side) throws java.io.IOException {
        if (jar == null || (side != MixinEnvironment.Side.CLIENT && side != MixinEnvironment.Side.SERVER))
            throw new java.io.IOException("Missing original mod jar or unknown side");
        Map<String, Set<String>> result = new HashMap<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (String name : ORIGINAL_CONFIGS) {
                var entry = zip.getEntry(name);
                if (entry == null || entry.getSize() > 512 * 1024) throw new java.io.IOException("Missing or oversized config " + name);
                JsonObject json;
                try (var reader = new InputStreamReader(zip.getInputStream(entry), StandardCharsets.UTF_8)) {
                    json = JsonParser.parseReader(reader).getAsJsonObject();
                }
                if (!json.has("package") || json.has("plugin")) throw new java.io.IOException("Unsupported config " + name);
                String pkg = json.get("package").getAsString() + ".";
                Set<String> classes = new LinkedHashSet<>();
                for (String key : List.of("mixins", side == MixinEnvironment.Side.CLIENT ? "client" : "server")) {
                    if (!json.has(key)) continue;
                    for (var value : json.getAsJsonArray(key)) {
                        String mixin = value.getAsString();
                        if (mixin.isBlank() || !classes.add(pkg + mixin)) throw new java.io.IOException("Invalid or duplicate mixin in " + name);
                    }
                }
                result.put(name, Set.copyOf(classes));
            }
        }
        return Map.copyOf(result);
    }

    private static boolean add(Set<String> result, String pkg, Object value) {
        if (value == null) return true;
        if (!(value instanceof List<?> list)) return false;
        for (Object item : list) {
            if (!(item instanceof String name) || name.isBlank()) return false;
            result.add(pkg + name);
        }
        return true;
    }
    private static Object field(Object object, String name) throws ReflectiveOperationException {
        for (Class<?> c = object.getClass(); c != null; c = c.getSuperclass()) {
            try { Field f = c.getDeclaredField(name); f.setAccessible(true); return f.get(object); }
            catch (NoSuchFieldException ignored) { }
        }
        throw new NoSuchFieldException(name);
    }
}
