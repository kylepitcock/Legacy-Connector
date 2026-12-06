package org.kylepitcock.legacyconnector.compat.hqm;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Compat label: Hardcore Questing Mode (mod id {@code HardcoreQuesting}, 1.7.10). The parsed quest book, independent of the file format it was
 * read from ({@code config/hqm/quests.hqm} binary, or the JSON files in {@code config/hqm/QuestFiles}).
 */
public final class HqmBook {
    public enum TaskType { CONSUME, CRAFT, LOCATION, CONSUME_QDS, DETECT, KILL, DEATH, REPUTATION, REPUTATION_KILL }

    public enum Precision { PRECISE, NBT_FUZZY, FUZZY, ORE_DICTIONARY }

    /** A legacy stack: registry name (1.7.10 {@code Mod:name}), damage, stack size, and whether it carried NBT (dropped). */
    public record Stack(String id, int damage, int amount, boolean hasNbt) {}

    /** One required item or fluid of an item task. */
    public record ItemRequirement(Stack item, String fluid, long required, Precision precision) {}

    public record Location(Stack icon, String name, int x, int y, int z, int radius, int visibility, int dimension) {}

    public record Mob(Stack icon, String name, String mob, int count, boolean exact) {}

    public record ReputationSetting(int reputation, int lower, int upper, boolean inverted) {}

    public static final class Task {
        public TaskType type;
        public String name = "";
        public String description = "";
        public final List<ItemRequirement> items = new ArrayList<>();
        public final List<Location> locations = new ArrayList<>();
        public final List<Mob> mobs = new ArrayList<>();
        public final List<ReputationSetting> reputation = new ArrayList<>();
        public int deaths;
        public int kills;
    }

    public record ReputationReward(int reputation, int value) {}

    public static final class Quest {
        public int id;
        public String name = "";
        public String description = "";
        public int x;
        public int y;
        public boolean bigIcon;
        public int set;
        public Stack icon;
        public final List<Integer> requirements = new ArrayList<>();
        public final List<Integer> optionLinks = new ArrayList<>();
        /** 0 none, 1 instant, 2 interval, 3 time (HQM {@code RepeatType} ordinal). */
        public int repeatType;
        public int repeatHours;
        /** 0 none, 1 quest, 2 task, 3 anti (HQM {@code TriggerType} ordinal). */
        public int triggerType;
        public int triggerTasks;
        /** Number of parents required, or -1 for all. */
        public int parentRequirement = -1;
        public final List<Task> tasks = new ArrayList<>();
        public List<Stack> rewards = new ArrayList<>();
        public List<Stack> rewardChoices = new ArrayList<>();
        public final List<ReputationReward> reputationRewards = new ArrayList<>();
    }

    public static final class QuestSet {
        public String name = "";
        public String description = "";
    }

    public record Marker(String name, int value) {}

    public record Reputation(int id, String name, String neutral, List<Marker> markers) {}

    public String description = "";
    public final List<QuestSet> sets = new ArrayList<>();
    public final List<Reputation> reputations = new ArrayList<>();
    public final Map<Integer, Quest> quests = new LinkedHashMap<>();
    public int fileVersion;
}
