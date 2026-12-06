package legacyconnector.v1_7_10.minetweaker.api.item;

import java.util.List;
import legacyconnector.v1_7_10.minetweaker.api.liquid.ILiquidStack;
import legacyconnector.v1_7_10.minetweaker.api.oredict.IOreDictEntry;

/** The stack methods MineTweaker 3 add-ons use when reading and copying recipe inputs and outputs (no NBT {@code IData} accessors). */
public interface IItemStack extends IIngredient {
    IItemDefinition getDefinition();
    String getName();
    String getDisplayName();
    void setDisplayName(String name);
    int getMaxStackSize();
    void setMaxStackSize(int size);
    float getBlockHardness();
    void setBlockHardness(float hardness);
    int getDamage();
    int getMaxDamage();
    void setMaxDamage(int damage);
    ILiquidStack getLiquid();
    @Override IItemStack amount(int amount);
    WeightedItemStack percent(float chance);
    WeightedItemStack weight(float chance);
    IIngredient anyDamage();
    IItemStack withDamage(int damage);
    IItemStack withAmount(int amount);
    IItemStack anyAmount();
    List<IOreDictEntry> getOres();
}
