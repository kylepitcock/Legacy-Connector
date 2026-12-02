package org.kylepitcock.legacyconnector.v1_6_4.bridge;

import legacyconnector.v1_6_4.net.minecraft.util.Ids;
import legacyconnector.v1_6_4.net.minecraftforge.liquids.LiquidStack;
import legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureAtlasSprite;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.util.IIcon;
import legacyconnector.v1_7_10.net.minecraftforge.fluids.Fluid;
import org.kylepitcock.legacyconnector.v1_7_10.Assets1710;

/**
 * The fluid the layer makes for a liquid of the {@code LiquidDictionary}. A liquid was an item or block id with no name or picture of its own: tanks
 * and recipe viewers showed that item's. So the fluid shows them too (BuildCraft's fuel is an item: the fluid had no sprite and read "fluid.fuel").
 * A translation or an icon a mod sets for the fluid itself still wins.
 */
final class DictionaryFluid164 extends Fluid {
    private final String dictionaryName;
    private final LiquidStack liquid;

    DictionaryFluid164(String key, String dictionaryName, LiquidStack liquid) {
        super(key);
        this.dictionaryName = dictionaryName;
        this.liquid = liquid.copy();
    }

    /** The item the liquid stands for, or null for a liquid that is a block (that fluid takes the block's sprites). */
    private Item item() {
        return Ids.block(liquid.itemID) != null ? null : Ids.item(liquid.itemID);
    }

    @Override
    public String getLocalizedName() {
        String key = getUnlocalizedName();
        String name = super.getLocalizedName();
        if (!name.isEmpty() && !name.equals(key)) return name;
        try {
            Item item = item();
            if (item != null) {
                String shown = new ItemStack(item, 1, liquid.itemMeta).getDisplayName();
                if (isName(shown)) return shown.trim();
            }
        } catch (RuntimeException | LinkageError e) {
            // an item that cannot name a bare stack: the dictionary name below
        }
        return dictionaryName;
    }

    /** Whether an item's display name is a real one, not empty or an untranslated key. */
    static boolean isName(String shown) {
        if (shown == null || shown.isBlank()) return false;
        String s = shown.trim();
        return !s.endsWith(".name") && !s.startsWith("item.") && !s.startsWith("tile.");
    }

    @Override
    public IIcon getStillIcon() {
        IIcon own = super.getStillIcon();
        return own != null ? own : itemIcon();
    }

    @Override
    public IIcon getFlowingIcon() {
        IIcon own = super.getFlowingIcon();
        return own != null ? own : itemIcon();
    }

    private IIcon itemIcon() {
        try {
            Item item = item();
            if (item == null) return null;
            IIcon icon = item.getIconFromDamage(liquid.itemMeta);
            String name = icon == null ? null : icon.mcc$modernName();
            if (name == null || name.equals("minecraft:missingno")) return null;
            String path = name.substring(name.indexOf(':') + 1);
            // a cut sheet's sprite already names its folder; an icon registered by name lives among the item textures
            if (path.startsWith("blocks/") || path.startsWith("block/") || path.startsWith("item/") || path.startsWith("items/") && !name.startsWith("minecraft:")) return icon;
            return TextureAtlasSprite.makeAtlasSprite(Assets1710.texture(name, false));
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }
}
