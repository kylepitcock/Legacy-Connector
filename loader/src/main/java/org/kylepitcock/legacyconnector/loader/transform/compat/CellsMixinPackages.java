package org.kylepitcock.legacyconnector.loader.transform.compat;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.kylepitcock.legacyconnector.loader.LegacyJar;
import org.kylepitcock.legacyconnector.loader.Provenance;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

/** Preserve ordinary classes in the mixin packages of the verified Cells 0.6.7-beta2 jar. */
public final class CellsMixinPackages {
    private static final String ORIGINAL_SHA256 = "e5616f7e379a302d71717d57edb7c14660689903f285bc49be9baedb280c1fe1";
    private static final Map<String, String> PACKAGES = Map.of(
            "com.cells.mixin", "com.cells.legacyconnector_cells_mixins",
            "com.cells.mixin.jei", "com.cells.legacyconnector_cells_jei_mixins");
    private static final Map<String, String> MIXINS = Map.of(
            "com/cells/mixin/MixinTileChest", "com/cells/legacyconnector_cells_mixins/MixinTileChest",
            "com/cells/mixin/MixinTileCellWorkbench", "com/cells/legacyconnector_cells_mixins/MixinTileCellWorkbench",
            "com/cells/mixin/jei/MixinRecipeLayout", "com/cells/legacyconnector_cells_jei_mixins/MixinRecipeLayout");

    private CellsMixinPackages() {}

    public static int apply(LegacyJar jar, Map<String, byte[]> resources, Map<String, byte[]> classes) {
        try {
            if (!ORIGINAL_SHA256.equals(Provenance.sha256Hex(jar.existing()))) return 0;
        } catch (IOException e) {
            return 0;
        }
        Map<String, byte[]> changedConfigs = new LinkedHashMap<>();
        Map<String, String> moves = new LinkedHashMap<>();
        try {
            for (String name : jar.mixinConfigResources) {
                if (!name.endsWith(".mixins.cells.json") && !name.endsWith(".mixins.cells.jei.json")) continue;
                byte[] original = resources.get(name);
                if (original == null) return 0;
                JsonObject json = JsonParser.parseString(new String(original, StandardCharsets.UTF_8)).getAsJsonObject();
                String from = json.get("package").getAsString();
                String to = PACKAGES.get(from);
                if (to == null) return 0;
                for (String section : List.of("mixins", "client", "server")) {
                    if (!json.has(section)) continue;
                    for (var entry : json.getAsJsonArray(section)) {
                        String oldName = (from + "." + entry.getAsString()).replace('.', '/');
                        String newName = MIXINS.get(oldName);
                        if (newName == null || !classes.containsKey(oldName + ".class") || classes.containsKey(newName + ".class")) return 0;
                        moves.put(oldName, newName);
                    }
                }
                json.addProperty("package", to);
                changedConfigs.put(name, json.toString().getBytes(StandardCharsets.UTF_8));
            }
            if (moves.isEmpty()) return 0;
            Remapper remapper = new Remapper() {
                @Override public String map(String name) { return moves.getOrDefault(name, name); }
                @Override public Object mapValue(Object value) {
                    if (value instanceof String text) {
                        String mapped = moves.get(text.replace('.', '/'));
                        if (mapped != null) return text.indexOf('.') >= 0 ? mapped.replace('/', '.') : mapped;
                    }
                    return super.mapValue(value);
                }
            };
            Map<String, byte[]> rewritten = new LinkedHashMap<>();
            for (var entry : classes.entrySet()) {
                if (!entry.getKey().endsWith(".class")) { rewritten.put(entry.getKey(), entry.getValue()); continue; }
                ClassReader reader = new ClassReader(entry.getValue());
                ClassWriter writer = new ClassWriter(0);
                reader.accept(new ClassRemapper(writer, remapper), 0);
                rewritten.put(remapper.map(reader.getClassName()) + ".class", writer.toByteArray());
            }
            classes.clear();
            classes.putAll(rewritten);
            resources.putAll(changedConfigs);
            return moves.size();
        } catch (RuntimeException e) {
            // Unexpected config or bytecode leaves the original translation unchanged.
            return 0;
        }
    }
}
