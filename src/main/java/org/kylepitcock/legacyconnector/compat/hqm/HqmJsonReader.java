package org.kylepitcock.legacyconnector.compat.hqm;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Compat label: Hardcore Questing Mode. Reads the JSON quest sets of {@code config/hqm/QuestFiles/*.json} (HQM's {@code QuestAdapter}
 * format, what {@code /hqm save} writes and {@code /hqm load} reads) into a {@link HqmBook}: one file is one quest set; prerequisites are quest
 * names ({@code Name} within the set, {@code {Set}[Name]} across sets).
 */
public final class HqmJsonReader {
    private HqmJsonReader() {}

    /** @param files set files in the order the sets should appear: file name (without .json) to its bytes */
    public static HqmBook read(Map<String, byte[]> files) throws IOException {
        HqmBook book = new HqmBook();
        Map<String, Map<String, HqmBook.Quest>> byName = new LinkedHashMap<>();
        Map<HqmBook.Quest, JsonObject> sources = new LinkedHashMap<>();
        int nextId = 0;
        for (var file : files.entrySet()) {
            JsonObject root;
            try {
                root = JsonParser.parseString(HqmBinaryReader.decode(file.getValue())).getAsJsonObject();
            } catch (RuntimeException e) {
                throw new IOException("Malformed quest set " + file.getKey() + ": " + e, e);
            }
            HqmBook.QuestSet set = new HqmBook.QuestSet();
            set.name = string(root, "name", file.getKey());
            set.description = string(root, "description", "");
            int setIndex = book.sets.size();
            book.sets.add(set);
            Map<String, HqmBook.Quest> names = new LinkedHashMap<>();
            byName.put(set.name, names);
            JsonArray quests = root.has("quests") && root.get("quests").isJsonArray() ? root.getAsJsonArray("quests") : new JsonArray();
            for (JsonElement element : quests) {
                if (!element.isJsonObject()) continue;
                JsonObject json = element.getAsJsonObject();
                HqmBook.Quest quest = new HqmBook.Quest();
                quest.id = nextId++;
                quest.set = setIndex;
                quest.name = string(json, "name", "");
                if (quest.name.isEmpty()) continue;
                quest.description = string(json, "description", "Unnamed quest");
                quest.x = integer(json, "x", 0);
                quest.y = integer(json, "y", 0);
                quest.bigIcon = json.has("bigicon") && json.get("bigicon").getAsBoolean();
                quest.icon = json.has("icon") ? stack(json.get("icon")) : null;
                if (json.has("repeat") && json.get("repeat").isJsonObject()) {
                    JsonObject repeat = json.getAsJsonObject("repeat");
                    quest.repeatType = switch (string(repeat, "type", "NONE").toUpperCase(java.util.Locale.ROOT)) {
                        case "INSTANT" -> 1;
                        case "INTERVAL" -> 2;
                        case "TIME" -> 3;
                        default -> 0;
                    };
                    quest.repeatHours = integer(repeat, "days", 0) * 24 + integer(repeat, "hours", 0);
                }
                quest.triggerType = switch (string(json, "trigger", "NONE").toUpperCase(java.util.Locale.ROOT)) {
                    case "QUEST_TRIGGER" -> 1;
                    case "TASK_TRIGGER" -> 2;
                    case "ANTI_TRIGGER" -> 3;
                    default -> 0;
                };
                quest.triggerTasks = integer(json, "triggertasks", 0);
                if (json.has("parentrequirement")) quest.parentRequirement = integer(json, "parentrequirement", -1);
                if (json.has("tasks") && json.get("tasks").isJsonArray()) {
                    for (JsonElement t : json.getAsJsonArray("tasks")) if (t.isJsonObject()) quest.tasks.add(task(t.getAsJsonObject()));
                }
                quest.rewards = stacks(json.get("reward"));
                quest.rewardChoices = stacks(json.get("rewardchoice"));
                if (json.has("reputationrewards") && json.get("reputationrewards").isJsonArray()) {
                    for (JsonElement r : json.getAsJsonArray("reputationrewards")) {
                        if (r.isJsonObject()) quest.reputationRewards.add(new HqmBook.ReputationReward(integer(r.getAsJsonObject(), "reputation", 0),
                                integer(r.getAsJsonObject(), "value", 0)));
                    }
                }
                names.put(quest.name, quest);
                book.quests.put(quest.id, quest);
                sources.put(quest, json);
            }
        }
        for (var entry : sources.entrySet()) {
            HqmBook.Quest quest = entry.getKey();
            String home = book.sets.get(quest.set).name;
            resolve(entry.getValue().get("prerequisites"), home, byName, quest.requirements);
            resolve(entry.getValue().get("optionlinks"), home, byName, quest.optionLinks);
        }
        return book;
    }

    private static void resolve(JsonElement list, String home, Map<String, Map<String, HqmBook.Quest>> byName, List<Integer> out) {
        if (list == null || !list.isJsonArray()) return;
        for (JsonElement e : list.getAsJsonArray()) {
            String ref = e.getAsString();
            String set = home;
            String name = ref;
            if (ref.startsWith("{") && ref.contains("}[") && ref.endsWith("]")) {
                int split = ref.indexOf("}[");
                set = ref.substring(1, split);
                name = ref.substring(split + 2, ref.length() - 1);
            }
            Map<String, HqmBook.Quest> quests = byName.get(set);
            HqmBook.Quest target = quests == null ? null : quests.get(name);
            if (target != null) out.add(target.id);
        }
    }

    private static HqmBook.Task task(JsonObject json) {
        HqmBook.Task task = new HqmBook.Task();
        try {
            task.type = HqmBook.TaskType.valueOf(string(json, "type", "DETECT").toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            task.type = HqmBook.TaskType.DETECT;
        }
        task.name = string(json, "description", "");
        task.description = string(json, "longDescription", "");
        if (json.has("items") && json.get("items").isJsonArray()) {
            for (JsonElement e : json.getAsJsonArray("items")) {
                if (!e.isJsonObject() || e.getAsJsonObject().size() == 0) continue;
                JsonObject o = e.getAsJsonObject();
                HqmBook.Precision precision = HqmBinaryReader.precision(string(o, "precision", "PRECISE"));
                long required = o.has("required") ? o.get("required").getAsLong() : 1;
                if (o.has("item")) {
                    HqmBook.Stack stack = stack(o.get("item"));
                    if (stack != null) task.items.add(new HqmBook.ItemRequirement(stack, null, required, precision));
                } else if (o.has("fluid")) {
                    task.items.add(new HqmBook.ItemRequirement(null, o.get("fluid").getAsString(), required, precision));
                }
            }
        }
        if (json.has("locations") && json.get("locations").isJsonArray()) {
            for (JsonElement e : json.getAsJsonArray("locations")) {
                if (!e.isJsonObject()) continue;
                JsonObject o = e.getAsJsonObject();
                int visibility = switch (string(o, "visible", "LOCATION").toUpperCase(java.util.Locale.ROOT)) {
                    case "FULL" -> 0;
                    case "NONE" -> 2;
                    default -> 1;
                };
                task.locations.add(new HqmBook.Location(o.has("icon") ? stack(o.get("icon")) : null, string(o, "name", ""), integer(o, "x", 0),
                        integer(o, "y", 0), integer(o, "z", 0), integer(o, "radius", 0), visibility, integer(o, "dim", 0)));
            }
        }
        if (json.has("mobs") && json.get("mobs").isJsonArray()) {
            for (JsonElement e : json.getAsJsonArray("mobs")) {
                if (!e.isJsonObject()) continue;
                JsonObject o = e.getAsJsonObject();
                task.mobs.add(new HqmBook.Mob(o.has("icon") ? stack(o.get("icon")) : null, string(o, "name", ""), string(o, "mob", ""),
                        integer(o, "kills", 1), o.has("exact") && o.get("exact").getAsBoolean()));
            }
        }
        if (json.has("reputation") && json.get("reputation").isJsonArray()) {
            for (JsonElement e : json.getAsJsonArray("reputation")) {
                if (!e.isJsonObject()) continue;
                JsonObject o = e.getAsJsonObject();
                task.reputation.add(new HqmBook.ReputationSetting(integer(o, "reputation", 0), integer(o, "lower", -1), integer(o, "upper", -1),
                        o.has("inverted") && o.get("inverted").getAsBoolean()));
            }
        }
        task.deaths = integer(json, "deaths", 0);
        task.kills = integer(json, "kills", 0);
        return task;
    }

    private static List<HqmBook.Stack> stacks(JsonElement array) {
        List<HqmBook.Stack> out = new ArrayList<>();
        if (array != null && array.isJsonArray()) {
            for (JsonElement e : array.getAsJsonArray()) {
                HqmBook.Stack stack = stack(e);
                if (stack != null) out.add(stack);
            }
        }
        return out;
    }

    private static HqmBook.Stack stack(JsonElement element) {
        if (element == null || !element.isJsonObject()) return null;
        JsonObject o = element.getAsJsonObject();
        String id = string(o, "id", "");
        if (id.isEmpty()) return null;
        return new HqmBook.Stack(id, integer(o, "damage", 0), integer(o, "amount", 1), o.has("nbt"));
    }

    private static String string(JsonObject o, String key, String fallback) {
        return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : fallback;
    }

    private static int integer(JsonObject o, String key, int fallback) {
        return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsInt() : fallback;
    }
}
