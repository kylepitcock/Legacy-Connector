package legacyconnector.v1_12_2.net.minecraft.item;

import legacyconnector.v1_12_2.net.minecraft.util.text.TextFormatting;
import legacyconnector.v1_12_2.net.minecraftforge.common.IRarity;

/** Item rarity: class-backed so Forge's EnumHelper can add values while preserving enum-shaped calls. */
public class EnumRarity implements IRarity {
    private static final java.util.List<EnumRarity> ALL = new java.util.ArrayList<>();
    private final int ordinal;

    public static final EnumRarity COMMON = new EnumRarity("COMMON", TextFormatting.WHITE, "Common");
    public static final EnumRarity UNCOMMON = new EnumRarity("UNCOMMON", TextFormatting.YELLOW, "Uncommon");
    public static final EnumRarity RARE = new EnumRarity("RARE", TextFormatting.AQUA, "Rare");
    public static final EnumRarity EPIC = new EnumRarity("EPIC", TextFormatting.LIGHT_PURPLE, "Epic");

    public final TextFormatting color;
    public final String rarityName;
    private final String name;

    public EnumRarity(String name, TextFormatting color, String displayName) {
        this.ordinal = ALL.size();
        ALL.add(this);
        this.name = name;
        this.color = color;
        this.rarityName = displayName;
    }

    public String name() { return name; }
    public int ordinal() { return ordinal; }
    public int compareTo(Object other) { return Integer.compare(ordinal, ((EnumRarity) other).ordinal); }
    public static EnumRarity[] values() { synchronized (ALL) { return ALL.toArray(new EnumRarity[0]); } }
    public static EnumRarity valueOf(String name) {
        for (EnumRarity rarity : values()) if (rarity.name.equals(name)) return rarity;
        throw new IllegalArgumentException("No enum constant " + name);
    }
    @Override public String toString() { return name; }

    @Override
    public TextFormatting getColor() {
        return color;
    }

    @Override
    public String getName() {
        return rarityName;
    }
}
