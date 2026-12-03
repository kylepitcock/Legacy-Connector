package legacyconnector.v1_7_10.net.minecraft.item;

import legacyconnector.v1_7_10.net.minecraft.block.Block;

/** The item of a block with named subtypes: the metadata picks the name that is appended to the unlocalized name. */
public class ItemMultiTexture extends ItemBlock {
    protected final Block field_150945_b;
    protected final Mapper field_150946_c;
    /** 1.7.10 {@code field_150942_c}: the subtype names, which mods' own {@code getUnlocalizedName} indexes (Advanced Lightsabers' forcestone). */
    protected final String[] field_150942_c;

    public interface Mapper {
        String func_150783_a(ItemStack stack);
    }

    public ItemMultiTexture(Block block, Block iconBlock, Mapper mapper) {
        this(block, iconBlock, mapper, new String[0]);
    }

    private ItemMultiTexture(Block block, Block iconBlock, Mapper mapper, String[] names) {
        super(block);
        this.field_150945_b = iconBlock;
        this.field_150946_c = mapper;
        this.field_150942_c = names;
        setMaxDamage(0);
        setHasSubtypes(true);
    }

    public ItemMultiTexture(Block block, Block iconBlock, String[] names) {
        this(block, iconBlock, stack -> {
            int meta = stack.getItemDamage();
            return names[Math.max(0, Math.min(meta, names.length - 1))];
        }, names);
    }

    @Override
    public int getMetadata(int damage) {
        return damage;
    }

    @Override
    public String getUnlocalizedName(ItemStack stack) {
        return super.getUnlocalizedName() + "." + field_150946_c.func_150783_a(stack);
    }
}
