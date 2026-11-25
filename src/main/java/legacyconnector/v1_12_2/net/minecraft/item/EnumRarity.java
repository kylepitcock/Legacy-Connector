package legacyconnector.v1_12_2.net.minecraft.item;

import legacyconnector.v1_12_2.net.minecraft.util.text.TextFormatting;
import legacyconnector.v1_12_2.net.minecraftforge.common.IRarity;

/** Forge's item name colour and rarity label, including constants added through EnumHelper. */
public enum EnumRarity implements IRarity {
    COMMON(TextFormatting.WHITE, "Common"),
    UNCOMMON(TextFormatting.YELLOW, "Uncommon"),
    RARE(TextFormatting.AQUA, "Rare"),
    EPIC(TextFormatting.LIGHT_PURPLE, "Epic");

    public final TextFormatting color;
    public final String rarityName;

    EnumRarity(TextFormatting color, String displayName) {
        this.color = color;
        this.rarityName = displayName;
    }

    @Override
    public TextFormatting getColor() {
        return color;
    }

    @Override
    public String getName() {
        return rarityName;
    }
}
