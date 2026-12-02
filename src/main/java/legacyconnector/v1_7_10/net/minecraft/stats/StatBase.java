package legacyconnector.v1_7_10.net.minecraft.stats;

import java.text.DecimalFormat;
import java.text.NumberFormat;
import legacyconnector.v1_7_10.net.minecraft.util.ChatComponentTranslation;
import legacyconnector.v1_7_10.net.minecraft.util.IChatComponent;
import legacyconnector.v1_7_10.net.minecraft.util.StatCollector;

/** 1.7.10 statistic bookkeeping; counts go to the modern statistics (see {@code StatBridge1710}). */
public class StatBase {
    public final String statId;
    private final IChatComponent statName;
    public boolean isIndependent;
    private final IStatType type;
    private Class<?> field_150956_d;

    public static final NumberFormat numberFormat = NumberFormat.getIntegerInstance(java.util.Locale.US);
    public static final DecimalFormat decimalFormat = new DecimalFormat("########0.00");
    public static final IStatType simpleStatType = value -> numberFormat.format(value);
    public static final IStatType timeStatType = value -> {
        double seconds = value / 20.0D;
        return seconds < 60 ? decimalFormat.format(seconds) + " s" : decimalFormat.format(seconds / 60.0D) + " m";
    };
    public static final IStatType distanceStatType = value -> {
        double meters = value / 100.0D;
        return meters < 1000 ? decimalFormat.format(meters) + " m" : decimalFormat.format(meters / 1000.0D) + " km";
    };

    public StatBase(String id, IChatComponent name, IStatType type) {
        this.statId = id;
        this.statName = name;
        this.type = type;
    }

    public StatBase(String id, IChatComponent name) {
        this(id, name, simpleStatType);
    }

    public StatBase initIndependentStat() {
        this.isIndependent = true;
        return this;
    }

    public StatBase registerStat() {
        StatList.allStats.add(this);
        StatList.oneShotStats.put(statId, this);
        org.kylepitcock.legacyconnector.v1_7_10.bridge.StatBridge1710.registered(this);
        return this;
    }

    public boolean isAchievement() {
        return false;
    }

    public String func_75968_a(int value) {
        return type.format(value);
    }

    public IChatComponent getStatName() {
        return statName;
    }

    public IChatComponent func_150955_j() {
        return statName.createCopy();
    }

    /** The scoreboard criteria of this stat (1.7.10 made one per stat; the shim's is a plain dummy named after the stat). */
    public legacyconnector.v1_7_10.net.minecraft.scoreboard.IScoreObjectiveCriteria func_150952_k() {
        return new legacyconnector.v1_7_10.net.minecraft.scoreboard.ScoreDummyCriteria(statId);
    }

    public StatBase func_150953_b(Class<?> cls) {
        this.field_150956_d = cls;
        return this;
    }

    public Class<?> func_150954_l() {
        return field_150956_d;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof StatBase s && statId.equals(s.statId);
    }

    @Override
    public int hashCode() {
        return statId.hashCode();
    }

    @Override
    public String toString() {
        return "Stat{id=" + statId + "}";
    }

    static IChatComponent translated(String key) {
        return new ChatComponentTranslation(key);
    }
}
