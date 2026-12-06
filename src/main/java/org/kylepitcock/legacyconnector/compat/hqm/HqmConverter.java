package org.kylepitcock.legacyconnector.compat.hqm;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.kylepitcock.legacyconnector.compat.betterquesting.BookConverter;

/**
 * Compat label: Hardcore Questing Mode (1.7.10) to FTB Quests 2101. Turns a parsed {@link HqmBook} into FTB Quests chapter files
 * ({@code config/ftbquests/quests/chapters/hqm_<set>.snbt}) and {@code lang/en_us.snbt}, in the same file shapes and object ID scheme as the
 * Better Questing converter ({@link BookConverter#objectId}, {@link BookConverter#slotId}). Pure: items, fluids, mobs and dimensions are
 * resolved through {@link Resolver}, so the logic is unit tested without a game.
 *
 * <p>Mapping: quest set to chapter; quest to quest (position, big icon, icon, description, prerequisites as dependencies, "parents required"
 * as {@code min_required_dependencies}, repeat as {@code repeat_cooldown}); item tasks (detect, consume, consume QDS, craft) to item or fluid
 * tasks, one per required stack; kill to kill tasks; location to location tasks (a box of the radius); deaths to the deaths statistic;
 * rewards to item rewards and a choice reward. What has no FTB Quests equivalent (reputations and their tasks and rewards, quest triggers,
 * option links, bags) becomes a custom task or a non-claimable placeholder reward and a row in the gap report; the quest still exists so
 * the dependency graph stays whole.
 */
public final class HqmConverter {
    public interface Resolver {
        /** @return the native item id of a legacy stack, or null (and the reason in {@code why[0]}) */
        String item(HqmBook.Stack stack, String[] why);

        /** @return the native fluid id of a legacy fluid name, or null */
        String fluid(String legacyName);

        /** @return the native entity type id of a legacy mob id, or null */
        String entity(String legacyName);

        /** @return the native dimension id of a legacy dimension number, or null */
        String dimension(int legacy);
    }

    public record Output(Map<String, String> files, List<String[]> gaps, int chapters, int quests, int unresolvedItems) {}

    /** Legacy (1.7.10 {@code EntityList}) names of vanilla mobs to their native entity types. */
    public static final Map<String, String> VANILLA_MOBS = Map.ofEntries(
            Map.entry("Creeper", "minecraft:creeper"), Map.entry("Skeleton", "minecraft:skeleton"), Map.entry("Spider", "minecraft:spider"),
            Map.entry("Giant", "minecraft:giant"), Map.entry("Zombie", "minecraft:zombie"), Map.entry("Slime", "minecraft:slime"),
            Map.entry("Ghast", "minecraft:ghast"), Map.entry("PigZombie", "minecraft:zombified_piglin"), Map.entry("Enderman", "minecraft:enderman"),
            Map.entry("CaveSpider", "minecraft:cave_spider"), Map.entry("Silverfish", "minecraft:silverfish"), Map.entry("Blaze", "minecraft:blaze"),
            Map.entry("LavaSlime", "minecraft:magma_cube"), Map.entry("EnderDragon", "minecraft:ender_dragon"), Map.entry("WitherBoss", "minecraft:wither"),
            Map.entry("Bat", "minecraft:bat"), Map.entry("Witch", "minecraft:witch"), Map.entry("Pig", "minecraft:pig"), Map.entry("Sheep", "minecraft:sheep"),
            Map.entry("Cow", "minecraft:cow"), Map.entry("Chicken", "minecraft:chicken"), Map.entry("Squid", "minecraft:squid"), Map.entry("Wolf", "minecraft:wolf"),
            Map.entry("MushroomCow", "minecraft:mooshroom"), Map.entry("SnowMan", "minecraft:snow_golem"), Map.entry("Ozelot", "minecraft:ocelot"),
            Map.entry("VillagerGolem", "minecraft:iron_golem"), Map.entry("EntityHorse", "minecraft:horse"), Map.entry("Villager", "minecraft:villager"));

    /** HQM quest positions are pixels of its book page; an FTB Quests quest is one unit wide. */
    private static final double PIXELS_PER_UNIT = 20.0;
    private static final long TICKS_PER_HOUR = 72_000L;
    private static final int REWARD_CHOICE_SLOT = 50;
    private static final int REPUTATION_REWARD_SLOT = 60;

    private final HqmBook book;
    private final Resolver resolver;
    private final Map<String, Object> translations = new TreeMap<>();
    private final List<String[]> gaps = new ArrayList<>();
    private int unresolved;

    public HqmConverter(HqmBook book, Resolver resolver) {
        this.book = book;
        this.resolver = resolver;
    }

    /** Converts the book. */
    public Output convert() {
        Map<String, String> files = new LinkedHashMap<>();
        String quests = "config/ftbquests/quests/";
        int chapters = 0;
        for (int setIndex = 0; setIndex < book.sets.size(); setIndex++) {
            HqmBook.QuestSet set = book.sets.get(setIndex);
            JsonObject chapter = new JsonObject();
            String code = BookConverter.objectId(1, setIndex);
            chapter.addProperty("id", code);
            chapter.addProperty("filename", "hqm_" + setIndex);
            chapter.addProperty("order_index", setIndex);
            translations.put("chapter." + code + ".title", text(set.name.isEmpty() ? "Quest set " + (setIndex + 1) : set.name));
            if (!set.description.isEmpty()) translations.put("chapter." + code + ".chapter_subtitle", lines(set.description));
            JsonArray list = new JsonArray();
            for (HqmBook.Quest quest : book.quests.values()) {
                if (quest.set == setIndex) list.add(quest(quest));
            }
            chapter.add("quests", list);
            chapter.add("quest_links", new JsonArray());
            files.put(quests + "chapters/hqm_" + setIndex + ".snbt", pretty(chapter));
            chapters++;
        }
        files.put(quests + "lang/en_us.snbt", pretty(JsonParser.parseString(new Gson().toJson(translations))));
        for (HqmBook.Reputation reputation : book.reputations) {
            gaps.add(new String[] {"-", "reputation/" + reputation.id(), "reputations have no FTB Quests equivalent (" + reputation.name() + ", "
                    + reputation.markers().size() + " markers)", reputation.name()});
        }
        return new Output(files, gaps, chapters, book.quests.size(), unresolved);
    }

    // ---- quests ----------------------------------------------------------------------------------------------------

    private JsonObject quest(HqmBook.Quest quest) {
        String code = BookConverter.objectId(2, quest.id);
        JsonObject out = new JsonObject();
        out.addProperty("id", code);
        double size = quest.bigIcon ? 1.5 : 1.0;
        out.addProperty("x", round((quest.x + 12.0) / PIXELS_PER_UNIT));
        out.addProperty("y", round((quest.y + 12.0) / PIXELS_PER_UNIT));
        out.addProperty("size", size);
        JsonArray dependencies = new JsonArray();
        for (int dep : quest.requirements) {
            if (book.quests.containsKey(dep) && dep != quest.id) dependencies.add(BookConverter.objectId(2, dep));
        }
        out.add("dependencies", dependencies);
        if (quest.parentRequirement >= 0 && quest.parentRequirement < dependencies.size()) {
            out.addProperty("min_required_dependencies", Math.max(1, quest.parentRequirement));
        }
        out.addProperty("hide_until_deps_visible", true);
        if (quest.icon != null) {
            String[] why = {""};
            String id = resolver.item(quest.icon, why);
            if (id != null) out.add("icon", itemObject(id, 1));
        }
        if (quest.repeatType != 0) {
            out.addProperty("repeat_cooldown", quest.repeatType == 1 ? 1L : Math.max(1L, quest.repeatHours * TICKS_PER_HOUR));
        }
        if (quest.triggerType != 0) {
            gap(quest.id, "trigger", "quest trigger type " + new String[] {"none", "quest", "task", "anti"}[quest.triggerType & 3] + " is not mapped", quest.name);
        }
        if (!quest.optionLinks.isEmpty()) gap(quest.id, "option_links", "option links are not mapped (" + quest.optionLinks.size() + ")", quest.name);
        JsonArray tasks = new JsonArray();
        tasks(quest).forEach(tasks::add);
        out.add("tasks", tasks);
        JsonArray rewards = new JsonArray();
        rewards(quest).forEach(rewards::add);
        out.add("rewards", rewards);
        translations.put("quest." + code + ".title", text(quest.name));
        translations.put("quest." + code + ".quest_desc", lines(quest.description));
        return out;
    }

    private List<JsonObject> tasks(HqmBook.Quest quest) {
        List<JsonObject> out = new ArrayList<>();
        int slot = 0;
        for (HqmBook.Task task : quest.tasks) {
            List<JsonObject> members = new ArrayList<>();
            List<String> titles = new ArrayList<>();
            switch (task.type) {
                case CONSUME, CONSUME_QDS, CRAFT, DETECT -> {
                    for (HqmBook.ItemRequirement req : task.items) {
                        JsonObject member = new JsonObject();
                        String role = "task/" + slot;
                        if (req.fluid() != null) {
                            String fluid = resolver.fluid(req.fluid());
                            if (fluid == null) {
                                unresolved++;
                                gap(quest.id, role, "unknown fluid " + req.fluid(), req.fluid());
                                member.addProperty("type", "custom");
                                titles.add(req.required() + " mB " + req.fluid());
                            } else {
                                member.addProperty("type", "fluid");
                                member.addProperty("fluid", fluid);
                                member.addProperty("amount", req.required());
                                titles.add(null);
                            }
                        } else {
                            String[] why = {""};
                            String id = resolver.item(req.item(), why);
                            if (id == null) {
                                unresolved++;
                                gap(quest.id, role, why[0], req.item().id() + "#" + req.item().damage());
                                member.addProperty("type", "custom");
                                titles.add(req.required() + " x " + req.item().id() + " #" + req.item().damage());
                            } else {
                                member.addProperty("type", "item");
                                member.add("item", itemObject(id, 1));
                                member.addProperty("count", Math.max(1L, req.required()));
                                member.addProperty("consume_items", task.type == HqmBook.TaskType.CONSUME || task.type == HqmBook.TaskType.CONSUME_QDS);
                                member.addProperty("match_components", "none");
                                titles.add(null);
                                if (req.item().hasNbt()) gap(quest.id, role, "item NBT dropped (matches the item type only)", req.item().id());
                            }
                        }
                        members.add(member);
                    }
                    if (task.type == HqmBook.TaskType.CRAFT && !task.items.isEmpty()) {
                        gap(quest.id, "task/" + slot, "crafting task approximated as holding the item", task.name);
                    }
                }
                case KILL -> {
                    for (HqmBook.Mob mob : task.mobs) {
                        JsonObject member = new JsonObject();
                        String entity = resolver.entity(mob.mob());
                        if (entity == null) {
                            gap(quest.id, "task/" + slot, "unknown mob " + mob.mob(), mob.mob());
                            member.addProperty("type", "custom");
                            titles.add("Kill " + mob.count() + " x " + (mob.name().isEmpty() ? mob.mob() : mob.name()));
                        } else {
                            member.addProperty("type", "kill");
                            member.addProperty("entity", entity);
                            member.addProperty("value", Math.max(1, mob.count()));
                            if (!mob.name().isEmpty()) member.addProperty("custom_name", mob.name());
                            titles.add(null);
                        }
                        members.add(member);
                    }
                }
                case LOCATION -> {
                    for (HqmBook.Location location : task.locations) {
                        JsonObject member = new JsonObject();
                        String dimension = resolver.dimension(location.dimension());
                        if (dimension == null) {
                            gap(quest.id, "task/" + slot, "unavailable dimension " + location.dimension(), location.name());
                            member.addProperty("type", "custom");
                            titles.add(location.name().isEmpty() ? "Reach a location" : location.name());
                        } else {
                            int radius = Math.max(0, location.radius());
                            member.addProperty("type", "location");
                            member.addProperty("dimension", dimension);
                            member.add("position", ints(location.x() - radius, location.y() - radius, location.z() - radius));
                            int side = radius * 2 + 1;
                            member.add("size", ints(side, side, side));
                            titles.add(location.name().isEmpty() ? null : location.name());
                        }
                        members.add(member);
                    }
                }
                case DEATH -> {
                    JsonObject member = new JsonObject();
                    if (task.deaths > 0) {
                        member.addProperty("type", "stat");
                        member.addProperty("stat", "minecraft:deaths");
                        member.addProperty("value", task.deaths);
                        titles.add(null);
                    } else {
                        member.addProperty("type", "checkmark");
                        titles.add(null);
                    }
                    members.add(member);
                }
                case REPUTATION, REPUTATION_KILL -> {
                    JsonObject member = new JsonObject();
                    member.addProperty("type", "custom");
                    members.add(member);
                    titles.add(reputationTitle(task));
                    gap(quest.id, "task/" + slot, "reputation tasks have no FTB Quests equivalent", reputationTitle(task));
                }
            }
            if (members.isEmpty()) {
                JsonObject member = new JsonObject();
                member.addProperty("type", "checkmark");
                members.add(member);
                titles.add(null);
            }
            for (int index = 0; index < members.size(); index++) {
                JsonObject member = members.get(index);
                String code = BookConverter.slotId(slot == 0 && index == 0 ? 3 : 4, quest.id, slot, index);
                member.addProperty("id", code);
                if (member.get("type").getAsString().equals("custom")) {
                    String title = titles.get(index);
                    translations.put("task." + code + ".title", text(title == null || title.isEmpty() ? (task.name.isEmpty() ? "Task" : task.name) : title));
                }
                out.add(member);
            }
            slot++;
        }
        if (out.isEmpty()) {
            JsonObject member = new JsonObject();
            member.addProperty("type", "checkmark");
            member.addProperty("id", BookConverter.slotId(3, quest.id, 0, 0));
            out.add(member);
        }
        return out;
    }

    private String reputationTitle(HqmBook.Task task) {
        StringBuilder sb = new StringBuilder(task.type == HqmBook.TaskType.REPUTATION_KILL ? "Reputation kills (" + task.kills + "): " : "Reputation: ");
        for (HqmBook.ReputationSetting setting : task.reputation) {
            HqmBook.Reputation reputation = book.reputations.stream().filter(r -> r.id() == setting.reputation()).findFirst().orElse(null);
            if (sb.charAt(sb.length() - 1) != ' ') sb.append("; ");
            sb.append(reputation == null ? "#" + setting.reputation() : reputation.name());
            if (setting.inverted()) sb.append(" not");
            if (reputation != null) {
                sb.append(' ').append(marker(reputation, setting.lower())).append(" .. ").append(marker(reputation, setting.upper()));
            }
        }
        return sb.toString();
    }

    private static String marker(HqmBook.Reputation reputation, int index) {
        if (index < 0) return "any";
        if (index == reputation.markers().size()) return reputation.neutral();
        return index < reputation.markers().size() ? reputation.markers().get(index).name() : "#" + index;
    }

    private List<JsonObject> rewards(HqmBook.Quest quest) {
        List<JsonObject> out = new ArrayList<>();
        int slot = 0;
        for (HqmBook.Stack stack : quest.rewards) {
            String code = BookConverter.slotId(5, quest.id, slot, 0);
            JsonObject reward = itemReward(quest.id, "reward/" + slot, stack);
            if (reward == null) {
                reward = placeholder(code, "Original reward: " + stack.amount() + " x " + stack.id());
            }
            finish(reward, code);
            out.add(reward);
            slot++;
        }
        if (!quest.rewardChoices.isEmpty()) {
            String code = BookConverter.slotId(5, quest.id, REWARD_CHOICE_SLOT, 0);
            JsonArray candidates = new JsonArray();
            boolean complete = true;
            int index = 0;
            for (HqmBook.Stack stack : quest.rewardChoices) {
                JsonObject candidate = itemReward(quest.id, "choice/" + index, stack);
                if (candidate == null) {
                    complete = false;
                } else {
                    candidate.addProperty("id", BookConverter.slotId(7, quest.id, REWARD_CHOICE_SLOT, index));
                    candidates.add(candidate);
                }
                index++;
            }
            JsonObject reward;
            if (!complete) {
                reward = placeholder(code, "Original reward choice awaiting item conversion");
            } else {
                reward = new JsonObject();
                reward.addProperty("type", "choice");
                JsonObject table = new JsonObject();
                table.add("rewards", candidates);
                table.addProperty("loot_size", 1);
                reward.add("table_data", table);
            }
            finish(reward, code);
            out.add(reward);
        }
        int rep = 0;
        for (HqmBook.ReputationReward r : quest.reputationRewards) {
            String code = BookConverter.slotId(5, quest.id, REPUTATION_REWARD_SLOT + rep, 0);
            HqmBook.Reputation reputation = book.reputations.stream().filter(x -> x.id() == r.reputation()).findFirst().orElse(null);
            String label = "Reputation " + (r.value() > 0 ? "+" : "") + r.value() + " " + (reputation == null ? "#" + r.reputation() : reputation.name());
            gap(quest.id, "reward/reputation" + rep, "reputation rewards have no FTB Quests equivalent", label);
            JsonObject reward = placeholder(code, "Original reward: " + label);
            finish(reward, code);
            out.add(reward);
            rep++;
        }
        return out;
    }

    private static void finish(JsonObject reward, String code) {
        reward.addProperty("id", code);
        reward.addProperty("team_reward", false);
        reward.addProperty("auto", "disabled");
    }

    private JsonObject itemReward(int qid, String role, HqmBook.Stack stack) {
        String[] why = {""};
        String id = resolver.item(stack, why);
        if (id == null) {
            unresolved++;
            gap(qid, role, why[0], stack.id() + "#" + stack.damage());
            return null;
        }
        JsonObject reward = new JsonObject();
        reward.addProperty("type", "item");
        reward.add("item", itemObject(id, 1));
        reward.addProperty("count", Math.max(1, stack.amount()));
        if (stack.hasNbt()) gap(qid, role, "item NBT dropped from the reward", stack.id());
        return reward;
    }

    private JsonObject placeholder(String code, String title) {
        JsonObject reward = new JsonObject();
        reward.addProperty("type", "all_table");
        reward.addProperty("exclude_from_claim_all", true);
        translations.put("reward." + code + ".title", text(title));
        return reward;
    }

    // ---- helpers ---------------------------------------------------------------------------------------------------

    private void gap(Object qid, String role, String why, String source) {
        gaps.add(new String[] {String.valueOf(qid), role, why, source == null ? "" : source});
    }

    private static JsonObject itemObject(String id, int count) {
        JsonObject item = new JsonObject();
        item.addProperty("id", id);
        item.addProperty("count", count);
        return item;
    }

    private static JsonArray ints(int... values) {
        JsonArray array = new JsonArray();
        for (int v : values) array.add(v);
        return array;
    }

    private static double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    /** HQM formats text with section signs; FTB Quests uses ampersands. */
    static String text(String raw) {
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '§' && i + 1 < raw.length() && "0123456789abcdefklmnorABCDEFKLMNOR".indexOf(raw.charAt(i + 1)) >= 0) {
                sb.append('&');
            } else if (c == '§') {
                continue;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    static List<String> lines(String raw) {
        return List.of(text(raw).split("\\r?\\n", -1));
    }

    private static String pretty(JsonElement element) {
        return new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(element) + "\n";
    }
}
