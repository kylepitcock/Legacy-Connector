package org.kylepitcock.legacyconnector.v1_20_1.migrate;

import java.io.InputStream;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.IoSupplier;

/**
 * A {@code PackResources} written for 1.20.1 serves data under the 1.20.1 directory names ({@code recipes}, {@code tags/items}, {@code loot_tables} ...);
 * 1.21.1 asks for and lists the singular ones. The loader renames the pack's {@code getResource}/{@code listResources} and puts bridges calling these
 * helpers in front of them: requests are translated to the 1.20.1 names and listed locations back to the 1.21.1 ones.
 */
public final class PackPaths1201 {
    private static final Map<String, String> DIRS = Map.of("recipe", "recipes", "loot_table", "loot_tables", "advancement", "advancements",
            "structure", "structures", "function", "functions", "item_modifier", "item_modifiers", "predicate", "predicates");
    private static final Map<String, String> TAGS = Map.of("block", "blocks", "item", "items", "fluid", "fluids", "entity_type", "entity_types",
            "game_event", "game_events", "function", "functions");

    private PackPaths1201() {}

    /** A 1.21.1 data path in the 1.20.1 spelling. */
    static String toLegacy(String path) {
        int s = path.indexOf('/');
        String head = s < 0 ? path : path.substring(0, s);
        String rest = s < 0 ? "" : path.substring(s);
        if (head.equals("tags")) {
            if (rest.isEmpty()) return path;
            int e = rest.indexOf('/', 1);
            String type = e < 0 ? rest.substring(1) : rest.substring(1, e);
            String plural = TAGS.get(type);
            return plural == null ? path : "tags/" + plural + (e < 0 ? "" : rest.substring(e));
        }
        String plural = DIRS.get(head);
        return plural == null ? path : plural + rest;
    }

    /** A 1.20.1 data path in the 1.21.1 spelling. */
    static String toModern(String path) {
        int s = path.indexOf('/');
        String head = s < 0 ? path : path.substring(0, s);
        String rest = s < 0 ? "" : path.substring(s);
        if (head.equals("tags")) {
            if (rest.isEmpty()) return path;
            int e = rest.indexOf('/', 1);
            String type = e < 0 ? rest.substring(1) : rest.substring(1, e);
            for (Map.Entry<String, String> en : TAGS.entrySet()) {
                if (en.getValue().equals(type)) return "tags/" + en.getKey() + (e < 0 ? "" : rest.substring(e));
            }
            return path;
        }
        for (Map.Entry<String, String> en : DIRS.entrySet()) {
            if (en.getValue().equals(head)) return en.getKey() + rest;
        }
        return path;
    }

    public static ResourceLocation location(PackType type, ResourceLocation loc) {
        return type == PackType.SERVER_DATA ? ResourceLocation.fromNamespaceAndPath(loc.getNamespace(), toLegacy(loc.getPath())) : loc;
    }

    public static String path(PackType type, String path) {
        return type == PackType.SERVER_DATA ? toLegacy(path) : path;
    }

    public static PackResources.ResourceOutput output(PackType type, PackResources.ResourceOutput out) {
        if (type != PackType.SERVER_DATA) return out;
        return (ResourceLocation loc, IoSupplier<InputStream> in) ->
                out.accept(ResourceLocation.fromNamespaceAndPath(loc.getNamespace(), toModern(loc.getPath())), in);
    }
}
