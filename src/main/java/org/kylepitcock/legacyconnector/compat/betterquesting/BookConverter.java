package org.kylepitcock.legacyconnector.compat.betterquesting;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.IntFunction;

/**
 * Compat label: Better Questing (mod id {@code betterquesting}, 1.7.10 and 1.12.2) to FTB Quests 2101. A Java port of the reference converter
 * {@code tools/compat/betterquesting/convert.py} (+ {@code convert_1710.py}); the object IDs, slot layout and files are the same, so a book converted
 * here and one converted offline agree. Pure: item lookup is an {@link Items} callback, so the logic is unit tested without a game.
 *
 * <p>Differences from the offline tool, all degradations instead of aborts: an unsupported task or reward type becomes a custom task or a
 * non-claimable placeholder reward with a row in the gap report; items are resolved through the layer's registries at runtime (no TSV tables);
 * stacks with NBT are unresolved (no component selectors).
 */
public final class BookConverter {
    /** Resolves a legacy stack ({@code id:2}/{@code id:8}, {@code Damage:2}, ...) to a native item id. */
    public interface Items {
        /** @return the native item id, or null (and the reason in {@code why[0]}) */
        String resolve(JsonObject stack, boolean ignoreNbt, String[] why);

        /** The native item tag for an ore dictionary name, or null when there is none (or it has no members). */
        default String oreTag(String ore) { return null; }
    }

    public record Output(Map<String, String> files, List<String[]> gaps, List<String[]> objects, int chapters, int quests, int unresolvedItems) {}

    private static final String TASK_GROUPS_SCRIPT = "legacyconnector/bq/task_groups.js";

    private final JsonObject data;
    private final Map<String, String> strings;
    private final Items items;
    private final IntFunction<String> dimensions;

    private final Map<Integer, JsonObject> sourceQuests = new LinkedHashMap<>();
    private final Map<String, Object> translations = new TreeMap<>();
    private final List<String[]> gaps = new ArrayList<>();
    private final List<String[]> objectRows = new ArrayList<>();
    private final Map<String, List<List<String>>> groups = new LinkedHashMap<>();
    private final Map<String, JsonObject> oreTasks = new LinkedHashMap<>();
    private final List<String> dependencyTasks = new ArrayList<>();
    private int unresolved;

    /**
     * @param strings    language entries ({@code key -> text}); a missing key is shown as itself
     * @param dimensions legacy dimension id to native dimension id, or null
     */
    public BookConverter(JsonObject data, Map<String, String> strings, Items items, IntFunction<String> dimensions) {
        this.data = data;
        this.strings = strings;
        this.items = items;
        this.dimensions = dimensions;
        for (var e : entries(data.getAsJsonObject("questDatabase:9"))) {
            JsonObject quest = e.getValue();
            if (sourceQuests.put(quest.get("questID:3").getAsInt(), quest) != null) throw new IllegalArgumentException("Duplicate quest IDs");
        }
    }

    // ---- ids and layout --------------------------------------------------------------------------------------------

    public static String objectId(long kind, long number) {
        if (number < 0 || number >= (1L << 32)) throw new IllegalArgumentException("Unsupported legacy ID " + number);
        return String.format("%016X", (kind << 48) | number);
    }

    public static String slotId(long kind, long qid, long slot, long sub) {
        if (qid < 0 || qid >= (1 << 24) || slot < 0 || slot >= 256 || sub < 0 || sub >= 256) {
            throw new IllegalArgumentException("Unrepresentable quest object " + qid + "/" + slot + "/" + sub);
        }
        if (kind == 3 && slot == 0 && sub == 0) return objectId(3, qid);
        return String.format("%016X", (kind << 48) | (qid << 16) | (slot << 8) | sub);
    }

    public static String slotId(long kind, long qid) { return slotId(kind, qid, 0, 0); }

    /** Entries of a BQ keyed list ({@code "0:10": {...}}) ordered by their numeric index. */
    static List<Map.Entry<Integer, JsonObject>> entries(JsonObject value) {
        TreeMap<Integer, JsonObject> sorted = new TreeMap<>();
        if (value != null) {
            for (var e : value.entrySet()) {
                if (e.getValue().isJsonObject()) sorted.put(Integer.parseInt(e.getKey().split(":")[0]), e.getValue().getAsJsonObject());
            }
        }
        return new ArrayList<>(sorted.entrySet());
    }

    private static JsonObject props(JsonObject entry) {
        return entry.getAsJsonObject("properties:10").getAsJsonObject("betterquesting:10");
    }

    private static JsonObject position(JsonObject placement) {
        double width = placement.has("sizeX:3") ? placement.get("sizeX:3").getAsDouble() : 24;
        double height = placement.has("sizeY:3") ? placement.get("sizeY:3").getAsDouble() : 24;
        JsonObject out = new JsonObject();
        out.addProperty("x", (placement.get("x:3").getAsDouble() + width / 2) / 24);
        out.addProperty("y", (placement.get("y:3").getAsDouble() + height / 2) / 24);
        out.addProperty("size", width / 24);
        return out;
    }

    private static int count(JsonObject raw) {
        if (raw.has("Count:3")) return raw.get("Count:3").getAsInt();
        if (raw.has("Count:1")) return raw.get("Count:1").getAsInt();
        return 1;
    }

    private String localized(String key) { return strings.getOrDefault(key, key); }

    private void label(String kind, String code, String name) { translations.put(kind + "." + code + ".title", name); }

    private void gap(Object qid, String role, String why, JsonElement source) { gaps.add(new String[] {String.valueOf(qid), role, why, source.toString()}); }

    // ---- stacks ----------------------------------------------------------------------------------------------------

    private JsonObject stack(JsonObject raw, Object qid, String role, boolean allowOre, boolean ignoreNbt) {
        String[] why = {""};
        String ore = raw.has("OreDict:8") ? raw.get("OreDict:8").getAsString() : null;
        String id = items.resolve(raw, ignoreNbt, why);
        if (ore != null && !allowOre) {
            id = null;
            why[0] = "ore dictionary predicate " + ore;
        }
        if (id == null) {
            unresolved++;
            gap(qid, role, why[0], raw);
            return null;
        }
        JsonObject item = new JsonObject();
        item.addProperty("id", id);
        item.addProperty("count", 1);
        return item;
    }

    // ---- tasks and rewards -----------------------------------------------------------------------------------------

    private List<JsonObject> makeTasks(int qid, JsonObject quest) {
        JsonObject original = props(quest);
        boolean alternatives = original.has("tasklogic:8") && original.get("tasklogic:8").getAsString().equals("OR");
        List<JsonObject> tasks = new ArrayList<>();
        List<List<String>> taskGroups = new ArrayList<>();
        for (var entry : entries(quest.getAsJsonObject("tasks:9"))) {
            JsonObject part = entry.getValue();
            int slot = part.has("index:3") ? part.get("index:3").getAsInt() : entry.getKey();
            String[] typeParts = part.get("taskID:8").getAsString().split(":");
            String sourceType = typeParts[typeParts.length - 1];
            List<JsonObject> members = new ArrayList<>();
            List<String> memberNames = new ArrayList<>();
            switch (sourceType) {
                case "checkbox" -> {
                    JsonObject m = new JsonObject();
                    m.addProperty("type", "checkmark");
                    members.add(m);
                    memberNames.add(null);
                }
                case "location" -> {
                    String dimension = dimensions == null ? null : dimensions.apply(part.get("dimension:3").getAsInt());
                    JsonObject m = new JsonObject();
                    if (part.get("range:3").getAsInt() == -1 && dimension != null) {
                        m.addProperty("type", "dimension");
                        m.addProperty("dimension", dimension);
                    } else {
                        m.addProperty("type", "custom");
                        gap(qid, "task/" + slot, "unavailable dimension", part);
                    }
                    members.add(m);
                    memberNames.add(part.has("name:8") ? part.get("name:8").getAsString() : "Location");
                }
                case "retrieval" -> {
                    for (var raw : entries(part.getAsJsonObject("requiredItems:9"))) {
                        JsonObject stack = raw.getValue();
                        String ore = stack.has("OreDict:8") ? stack.get("OreDict:8").getAsString() : null;
                        String oreTag = ore == null ? null : items.oreTag(ore);
                        boolean ignore = part.has("ignoreNBT:1") && part.get("ignoreNBT:1").getAsBoolean();
                        boolean hasTag = stack.has("tag:10");
                        String role = "task/" + slot + "/" + raw.getKey();
                        JsonObject m = new JsonObject();
                        if (oreTag != null && (ignore || !hasTag)) {
                            String[] why = {""};
                            String exemplar = items.resolve(stack, ignore, why);
                            JsonObject rule = new JsonObject();
                            rule.addProperty("tag", oreTag);
                            rule.addProperty("ore", ore);
                            rule.addProperty("exemplar", exemplar == null ? "" : exemplar);
                            rule.addProperty("count", count(stack));
                            rule.addProperty("ignore_nbt", ignore);
                            m.addProperty("type", "custom");
                            m.add("_ore", rule);
                            members.add(m);
                            memberNames.add(null);
                            continue;
                        }
                        JsonObject item = stack(stack, qid, role, false, ignore);
                        if (item != null) {
                            String match = ignore ? "none" : hasTag && part.has("partialMatch:1") && part.get("partialMatch:1").getAsBoolean() ? "fuzzy" : "strict";
                            m.addProperty("type", "item");
                            m.add("item", item);
                            m.addProperty("count", count(stack));
                            m.addProperty("consume_items", false);
                            m.addProperty("match_components", match);
                        } else {
                            m.addProperty("type", "custom");
                        }
                        members.add(m);
                        String id = stack.has("id:8") ? stack.get("id:8").getAsString() : stack.has("id:2") ? "id " + stack.get("id:2").getAsString() : "?";
                        memberNames.add(count(stack) + " × " + id + " #" + (stack.has("Damage:2") ? stack.get("Damage:2").getAsInt() : 0));
                    }
                }
                default -> {
                    JsonObject m = new JsonObject();
                    m.addProperty("type", "custom");
                    members.add(m);
                    memberNames.add("Unsupported task " + part.get("taskID:8").getAsString());
                    gap(qid, "task/" + slot, "unsupported task type " + part.get("taskID:8").getAsString(), part);
                }
            }
            if (members.isEmpty()) {
                JsonObject m = new JsonObject();
                m.addProperty("type", "custom");
                members.add(m);
                memberNames.add("Empty task");
                gap(qid, "task/" + slot, "empty task", part);
            }
            List<String> codes = new ArrayList<>();
            for (int index = 0; index < members.size(); index++) {
                JsonObject task = members.get(index);
                String code = slotId(slot == 0 && index == 0 ? 3 : 4, qid, slot, index);
                task.addProperty("id", code);
                if (alternatives) task.addProperty("optional_task", true);
                if (task.get("type").getAsString().equals("custom")) {
                    JsonObject ore = task.has("_ore") ? task.remove("_ore").getAsJsonObject() : null;
                    String name;
                    if (ore != null) {
                        oreTasks.put(code, ore);
                        name = ore.get("count").getAsInt() + " × " + ore.get("ore").getAsString() + " (#" + ore.get("tag").getAsString() + ")";
                        if (!ore.get("exemplar").getAsString().isEmpty()) {
                            JsonObject focus = new JsonObject();
                            focus.addProperty("id", ore.get("exemplar").getAsString());
                            focus.addProperty("count", 1);
                            task.add("recipe_focus", focus);
                        }
                    } else {
                        name = memberNames.get(index);
                    }
                    label("task", code, name == null ? "Task" : name);
                }
                objectRows.add(new String[] {String.valueOf(qid), "task", String.valueOf(slot), String.valueOf(index), code, task.get("type").getAsString()});
                tasks.add(task);
                codes.add(code);
            }
            taskGroups.add(codes);
        }
        if (tasks.isEmpty() && quest.getAsJsonArray("preRequisites:11").size() > 0) {
            // FTB raw progress for an empty quest can be 100%, but it has no Task.onCompleted transition to notify dependents
            String code = slotId(10, qid);
            dependencyTasks.add(code);
            JsonObject task = new JsonObject();
            task.addProperty("id", code);
            task.addProperty("type", "custom");
            tasks.add(task);
            objectRows.add(new String[] {String.valueOf(qid), "dependency_task", "0", "0", code, "custom"});
            label("task", code, "Complete the prerequisite quests");
        }
        if (alternatives && !taskGroups.isEmpty()) {
            String code = slotId(8, qid);
            JsonObject task = new JsonObject();
            task.addProperty("type", "custom");
            task.addProperty("id", code);
            tasks.add(task);
            groups.put(code, taskGroups);
            label("task", code, "Complete any one of the listed alternatives");
        }
        return tasks;
    }

    private List<JsonObject> makeRewards(int qid, JsonObject quest) {
        List<JsonObject> rewards = new ArrayList<>();
        for (var entry : entries(quest.getAsJsonObject("rewards:9"))) {
            JsonObject part = entry.getValue();
            int slot = part.has("index:3") ? part.get("index:3").getAsInt() : entry.getKey();
            String code = slotId(5, qid, slot, 0);
            String type = part.get("rewardID:8").getAsString();
            boolean choice = type.equals("bq_standard:choice");
            JsonObject reward;
            if (!choice && !type.equals("bq_standard:item")) {
                gap(qid, "reward/" + slot, "unsupported reward type " + type, part);
                reward = placeholderReward(code, "Original reward (unsupported type " + type + ")");
            } else {
                var source = entries(part.getAsJsonObject(choice ? "choices:9" : "rewards:9"));
                List<JsonObject> candidates = new ArrayList<>();
                for (var raw : source) {
                    JsonObject item = stack(raw.getValue(), qid, "reward/" + slot + "/" + raw.getKey(), true, false);
                    if (item != null) {
                        JsonObject c = new JsonObject();
                        c.addProperty("id", slotId(7, qid, slot, raw.getKey()));
                        c.addProperty("type", "item");
                        c.add("item", item);
                        c.addProperty("count", count(raw.getValue()));
                        candidates.add(c);
                    }
                }
                if (candidates.size() != source.size() || source.isEmpty()) {
                    // an unbound AllTableReward.claim returns false, so the player's claim stays available
                    reward = placeholderReward(code, "Original reward awaiting item conversion");
                } else if (!choice && candidates.size() == 1) {
                    reward = candidates.get(0);
                } else {
                    reward = new JsonObject();
                    reward.addProperty("type", choice ? "choice" : "all_table");
                    JsonObject table = new JsonObject();
                    JsonArray list = new JsonArray();
                    candidates.forEach(list::add);
                    table.add("rewards", list);
                    table.addProperty("loot_size", 1);
                    reward.add("table_data", table);
                }
            }
            reward.addProperty("id", code);
            reward.addProperty("team_reward", false);
            JsonObject settings = props(quest);
            reward.addProperty("auto", settings.has("autoclaim:1") && settings.get("autoclaim:1").getAsBoolean() ? "enabled" : "disabled");
            rewards.add(reward);
            objectRows.add(new String[] {String.valueOf(qid), "reward", String.valueOf(slot), "0", code, reward.get("type").getAsString()});
        }
        return rewards;
    }

    private JsonObject placeholderReward(String code, String title) {
        JsonObject reward = new JsonObject();
        reward.addProperty("type", "all_table");
        reward.addProperty("exclude_from_claim_all", true);
        label("reward", code, title);
        return reward;
    }

    private JsonObject nativeQuest(int qid, JsonObject placement) {
        JsonObject quest = sourceQuests.get(qid);
        JsonObject settings = props(quest);
        String code = objectId(2, qid);
        JsonArray deps = quest.getAsJsonArray("preRequisites:11");
        JsonArray dependencies = new JsonArray();
        for (JsonElement dep : deps) {
            if (!sourceQuests.containsKey(dep.getAsInt())) throw new IllegalArgumentException("Quest " + qid + " references missing prerequisite " + dep.getAsInt());
            dependencies.add(objectId(2, dep.getAsInt()));
        }
        JsonObject out = new JsonObject();
        out.addProperty("id", code);
        position(placement).entrySet().forEach(e -> out.add(e.getKey(), e.getValue()));
        out.add("dependencies", dependencies);
        JsonArray tasks = new JsonArray();
        makeTasks(qid, quest).forEach(tasks::add);
        out.add("tasks", tasks);
        JsonArray rewards = new JsonArray();
        makeRewards(qid, quest).forEach(rewards::add);
        out.add("rewards", rewards);
        if (settings.has("questlogic:8") && settings.get("questlogic:8").getAsString().equals("OR")) out.addProperty("min_required_dependencies", 1);
        if (settings.has("visibility:8") && settings.get("visibility:8").getAsString().equals("ALWAYS")) {
            out.addProperty("hide_until_deps_visible", false);
            out.addProperty("hide_until_deps_complete", false);
        } else {
            out.addProperty("hide_until_deps_visible", true);
        }
        if (settings.has("issilent:1") && settings.get("issilent:1").getAsBoolean()) out.addProperty("disable_toast", true);
        if (settings.has("icon:10")) {
            JsonObject icon = stack(settings.getAsJsonObject("icon:10"), qid, "icon", true, false);
            if (icon != null) out.add("icon", icon);
        }
        label("quest", code, localized(settings.get("name:8").getAsString()));
        String desc = settings.has("desc:8") ? localized(settings.get("desc:8").getAsString()) : "";
        translations.put("quest." + code + ".quest_desc", List.of(desc.split("%n", -1)));
        objectRows.add(new String[] {String.valueOf(qid), "quest", "0", "0", code, "quest"});
        return out;
    }

    // ---- output ----------------------------------------------------------------------------------------------------

    /** Converts the book; {@code scriptTemplate} is the KubeJS task-group script with its three placeholders, or null to skip the script. */
    public Output convert(String scriptTemplate) {
        Map<String, String> files = new LinkedHashMap<>();
        String quests = "config/ftbquests/quests/";
        java.util.Set<Integer> placed = new java.util.HashSet<>();
        int chapterCount = 0;
        for (var chapterEntry : entries(data.getAsJsonObject("questLines:9"))) {
            JsonObject chapter = chapterEntry.getValue();
            int cid = chapter.get("lineID:3").getAsInt();
            String name = "betterquesting_" + cid;
            String code = objectId(1, cid);
            JsonObject out = new JsonObject();
            out.addProperty("id", code);
            out.addProperty("filename", name);
            out.addProperty("order_index", chapter.get("order:3").getAsInt());
            JsonArray questList = new JsonArray();
            JsonArray links = new JsonArray();
            JsonObject settings = props(chapter);
            label("chapter", code, localized(settings.get("name:8").getAsString()));
            if (settings.has("desc:8")) translations.put("chapter." + code + ".chapter_subtitle", List.of(localized(settings.get("desc:8").getAsString()).split("%n", -1)));
            if (settings.has("icon:10")) {
                JsonObject icon = stack(settings.getAsJsonObject("icon:10"), "chapter:" + cid, "icon", true, false);
                if (icon != null) out.add("icon", icon);
            }
            for (var placementEntry : entries(chapter.getAsJsonObject("quests:9"))) {
                int index = placementEntry.getKey();
                JsonObject placement = placementEntry.getValue();
                int qid = placement.get("id:3").getAsInt();
                if (placed.contains(qid)) {
                    JsonObject link = new JsonObject();
                    link.addProperty("id", slotId(9, cid, index >> 8, index & 255));
                    link.addProperty("linked_quest", objectId(2, qid));
                    position(placement).entrySet().forEach(e -> link.add(e.getKey(), e.getValue()));
                    links.add(link);
                } else {
                    questList.add(nativeQuest(qid, placement));
                    placed.add(qid);
                }
            }
            out.add("quests", questList);
            out.add("quest_links", links);
            files.put(quests + "chapters/" + name + ".snbt", pretty(out));
            chapterCount++;
        }
        List<Integer> missing = new ArrayList<>(sourceQuests.keySet());
        missing.removeAll(placed);
        java.util.Collections.sort(missing);
        if (!missing.isEmpty()) {
            JsonObject out = new JsonObject();
            String code = objectId(1, (1L << 32) - 1);
            label("chapter", code, "Unlisted quests");
            out.addProperty("id", code);
            out.addProperty("filename", "betterquesting_unplaced");
            out.addProperty("always_invisible", true);
            out.addProperty("order_index", 32767);
            JsonArray list = new JsonArray();
            for (int i = 0; i < missing.size(); i++) {
                JsonObject placement = new JsonObject();
                placement.addProperty("x:3", i * 24);
                placement.addProperty("y:3", 0);
                list.add(nativeQuest(missing.get(i), placement));
            }
            out.add("quests", list);
            files.put(quests + "chapters/betterquesting_unplaced.snbt", pretty(out));
            chapterCount++;
        }
        files.put(quests + "lang/en_us.snbt", pretty(com.google.gson.JsonParser.parseString(new com.google.gson.Gson().toJson(translations))));
        boolean script = scriptTemplate != null && (!groups.isEmpty() || !oreTasks.isEmpty() || !dependencyTasks.isEmpty());
        if (script) {
            var gson = new com.google.gson.Gson();
            files.put("kubejs/startup_scripts/legacyconnector_bq_task_groups.js", scriptTemplate
                    .replace("/* BQ_GROUPS */ {}", gson.toJson(groups))
                    .replace("/* BQ_ORES */ {}", gson.toJson(oreTasks))
                    .replace("/* BQ_DEPENDENCIES */ []", gson.toJson(dependencyTasks)));
        }
        return new Output(files, gaps, objectRows, chapterCount, sourceQuests.size(), unresolved);
    }

    private static String pretty(JsonElement element) {
        return new com.google.gson.GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(element) + "\n";
    }

    /** The KubeJS script template shipped with the layer (same file as {@code tools/compat/betterquesting/task_groups.js}). */
    public static String loadScriptTemplate() {
        try (var in = BookConverter.class.getClassLoader().getResourceAsStream(TASK_GROUPS_SCRIPT)) {
            return in == null ? null : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (java.io.IOException e) {
            return null;
        }
    }
}
