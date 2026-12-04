package legacyconnector.v1_12_2.net.minecraft.block;

import java.util.Random;
import legacyconnector.v1_12_2.net.minecraft.block.material.MapColor;
import legacyconnector.v1_12_2.net.minecraft.block.material.Material;
import legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState;
import legacyconnector.v1_12_2.net.minecraft.init.Items;
import legacyconnector.v1_12_2.net.minecraft.item.Item;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.util.math.MathHelper;
import legacyconnector.v1_12_2.net.minecraft.world.IBlockAccess;
import legacyconnector.v1_12_2.net.minecraft.world.World;

/**
 * 1.12.2 ores: drop themselves, or for the vanilla gem ores their gem with fortune and experience. Mods' ores override getItemDropped
 * and get the same fortune and experience rules when they drop something other than themselves.
 */
public class BlockOre extends Block {
    public BlockOre() {
        this(Material.ROCK.getMaterialMapColor());
    }

    public BlockOre(MapColor color) {
        super(Material.ROCK, color);
        setCreativeTab(legacyconnector.v1_12_2.net.minecraft.creativetab.CreativeTabs.BUILDING_BLOCKS);
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return mcc$oreItem(this);
    }

    /** The same 1.12 ore behavior for a wrapper retaining its already-published identity. */
    public static Item mcc$oreItem(Block block) {
        if (mcc$named(block, "coal_ore")) return Items.COAL;
        if (mcc$named(block, "diamond_ore")) return Items.DIAMOND;
        if (mcc$named(block, "lapis_ore")) return Items.DYE;
        if (mcc$named(block, "emerald_ore")) return Items.EMERALD;
        if (mcc$quartzOre(block)) return Items.QUARTZ;
        return Item.getItemFromBlock(block);
    }

    private static boolean mcc$quartzOre(Block block) {
        var id = block.getRegistryName();
        return mcc$named(block, "quartz_ore") || id != null && "minecraft".equals(id.getNamespace())
                && block.mcc$modern == net.minecraft.world.level.block.Blocks.NETHER_QUARTZ_ORE;
    }

    @Override
    public int quantityDropped(Random random) {
        return mcc$oreQuantity(this, random);
    }

    public static int mcc$oreQuantity(Block block, Random random) {
        return mcc$named(block, "lapis_ore") ? 4 + random.nextInt(5) : 1;
    }

    /** Fortune: more of a dropped item that is not the ore itself. */
    @Override
    public int quantityDroppedWithBonus(int fortune, Random random) {
        return mcc$oreQuantityWithBonus(this, fortune, random);
    }

    public static int mcc$oreQuantityWithBonus(Block block, int fortune, Random random) {
        if (fortune > 0 && Item.getItemFromBlock(block) != block.getItemDropped(block.getDefaultState(), random, fortune)) {
            return mcc$gemOreQuantityWithBonus(block, fortune, random);
        }
        return block.quantityDropped(random);
    }

    /** Fortune arithmetic for an ore already known to drop a gem rather than itself. */
    public static int mcc$gemOreQuantityWithBonus(Block block, int fortune, Random random) {
        if (fortune <= 0) return block.quantityDropped(random);
        int i = random.nextInt(fortune + 2) - 1;
        if (i < 0) i = 0;
        return block.quantityDropped(random) * (i + 1);
    }

    /** The named vanilla ores whose drops differ from the block item. */
    public static boolean mcc$vanillaGemOre(Block block) {
        return mcc$named(block, "coal_ore", "diamond_ore", "lapis_ore", "emerald_ore") || mcc$quartzOre(block);
    }

    @Override
    public int getExpDrop(IBlockState state, IBlockAccess world, BlockPos pos, int fortune) {
        return mcc$oreExp(this, state, world, fortune);
    }

    public static int mcc$oreExp(Block block, IBlockState state, IBlockAccess world, int fortune) {
        Random rand = world instanceof World w ? w.rand : new Random();
        if (block.getItemDropped(state, rand, fortune) == Item.getItemFromBlock(block)) return 0;
        return mcc$vanillaOreExp(block, rand);
    }

    public static int mcc$vanillaOreExp(Block block, Random random) {
        if (mcc$named(block, "coal_ore")) return MathHelper.getInt(random, 0, 2);
        if (mcc$named(block, "diamond_ore", "emerald_ore")) return MathHelper.getInt(random, 3, 7);
        if (mcc$named(block, "lapis_ore") || mcc$quartzOre(block)) return MathHelper.getInt(random, 2, 5);
        return 0;
    }

    @Override
    public int damageDropped(IBlockState state) {
        return mcc$named(this, "lapis_ore") ? 4 : 0;
    }
}
