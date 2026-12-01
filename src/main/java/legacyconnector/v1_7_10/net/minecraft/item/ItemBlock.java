package legacyconnector.v1_7_10.net.minecraft.item;

import java.util.List;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.IIconRegister;
import legacyconnector.v1_7_10.net.minecraft.creativetab.CreativeTabs;
import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.init.Blocks;
import legacyconnector.v1_7_10.net.minecraft.util.IIcon;
import legacyconnector.v1_7_10.net.minecraft.world.World;

public class ItemBlock extends Item {
    protected final Block blockInstance;

    public ItemBlock(Block block) {
        this.blockInstance = block;
    }

    /** Wrapper for the item form of a vanilla (or modern-only) block. */
    public ItemBlock(org.kylepitcock.legacyconnector.v1_7_10.bridge.VanillaInfo info, Block block) {
        super(info);
        this.blockInstance = block;
    }

    public Block mcc$block() {
        return blockInstance;
    }

    /** As 1.7.10: the block's own inventory colour (leaves, grass), what tints the held and dropped item. */
    @Override
    public int getColorFromItemStack(ItemStack stack, int pass) {
        return blockInstance == null ? 0xFFFFFF : blockInstance.getRenderColor(stack.getItemDamage());
    }

    @Override
    public ItemBlock setUnlocalizedName(String name) {
        super.setUnlocalizedName(name);
        return this;
    }

    /** As 1.7.10: the item atlas only when the block names an icon of its own for the item (doors, cakes, beds). */
    @Override
    public int getSpriteNumber() {
        return blockInstance != null && blockInstance.getItemIconName() != null ? 1 : 0;
    }

    @Override
    public IIcon getIconFromDamage(int damage) {
        // 1.4.7: Item.getIconFromDamage answered iconIndex, which an ItemBlock of a mod's sheet block got from the block's side 2 tile or set itself
        // (ExtrabiomesXL's cattail: setIconIndex(95), its 2D item tile of the block sheet); asking the block gave the flower its block's icon (#357)
        if (blockInstance != null && iconIndex >= 0 && mcc$vanilla == null && blockInstance.blockIndexInTexture >= 0 && blockInstance.mcc$vanilla == null) {
            return org.kylepitcock.legacyconnector.v1_6_4.bridge.SpriteSheets147.mcc$icon(this, iconIndex);
        }
        return blockInstance == null ? super.getIconFromDamage(damage) : blockInstance.getIcon(1, damage);
    }

    /** Vanilla 1.7.10 placement logic, verbatim in behaviour. */
    @Override
    public boolean onItemUse(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side, float hitX, float hitY, float hitZ) {
        Block target = world.getBlock(x, y, z);
        if (target == Blocks.snow_layer && (world.getBlockMetadata(x, y, z) & 7) < 1) {
            side = 1;
        } else if (!target.isReplaceable(world, x, y, z)) {
            switch (side) {
                case 0 -> y--;
                case 1 -> y++;
                case 2 -> z--;
                case 3 -> z++;
                case 4 -> x--;
                case 5 -> x++;
                default -> { }
            }
        }
        if (stack.mcc$count() == 0) return false;
        if (!player.canPlayerEdit(x, y, z, side, stack)) return false;
        if (y >= world.mcc$maxBuildHeight() - 1 && blockInstance.getMaterial().isSolid()) return false;
        if (!world.canPlaceEntityOnSide(blockInstance, x, y, z, false, side, player, stack)) return false;
        int meta = getMetadata(stack.getItemDamage());
        int placedMeta = blockInstance.onBlockPlaced(world, x, y, z, side, hitX, hitY, hitZ, meta);
        if (placeBlockAt(stack, player, world, x, y, z, side, hitX, hitY, hitZ, placedMeta)) {
            world.mcc$playPlaceSound(blockInstance, x, y, z);
            stack.mcc$setCount(stack.mcc$count() - 1);
        }
        return true;
    }

    /** Forge hook used by most custom ItemBlocks. */
    public boolean placeBlockAt(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side, float hitX, float hitY, float hitZ, int metadata) {
        if (!world.setBlock(x, y, z, blockInstance, metadata, 3)) return false;
        // 1.7.10 ran onBlockAdded inside setBlock, before onBlockPlacedBy. While a player's placement is captured (NeoForge's block snapshots),
        // the modern onPlace is replayed only after the whole use, so Witchery's oven set its default direction AFTER the player's facing
        // and always stood facing south: run it now and skip the replay
        if (world.mcc$level() instanceof net.minecraft.world.level.Level lv && lv.captureBlockSnapshots && !lv.isClientSide) {
            org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter.mcc$addedNow(lv, new net.minecraft.core.BlockPos(x, y, z));
            blockInstance.onBlockAdded(world, x, y, z);
        }
        if (world.getBlock(x, y, z) == blockInstance) {
            blockInstance.mcc125$updateMetadataOnPlaced(world, x, y, z, side);
            blockInstance.onBlockPlacedBy(world, x, y, z, player, stack);
            blockInstance.onPostBlockPlaced(world, x, y, z, metadata);
        }
        return true;
    }

    public boolean func_150936_a(World world, int x, int y, int z, int side, EntityPlayer player, ItemStack stack) {
        return true;
    }

    @Override
    public String getUnlocalizedName(ItemStack stack) {
        if (blockInstance == null) return super.getUnlocalizedName(stack);
        String name = blockInstance.getUnlocalizedName();
        // vanilla's ItemMultiTexture/ItemColored/ItemCloth named every subtype ("tile.log.spruce"); mods key tables by that name
        String[] variants = mcc$variants(name);
        if (variants != null && getClass() == ItemBlock.class) {
            int meta = stack == null ? 0 : stack.getItemDamage();
            return name + "." + variants[(meta & 15) % variants.length];
        }
        return name;
    }

    private static final String[] MCC$COLORS = {"white", "orange", "magenta", "lightBlue", "yellow", "lime", "pink", "gray", "silver", "cyan", "purple", "blue", "brown", "green", "red", "black"};
    private static final String[] MCC$WOODS = {"oak", "spruce", "birch", "jungle", "acacia", "big_oak"};

    private static String[] mcc$variants(String name) {
        return switch (name) {
            case "tile.log" -> new String[] {"oak", "spruce", "birch", "jungle"};
            case "tile.log2" -> new String[] {"acacia", "big_oak"};
            case "tile.wood", "tile.planks" -> MCC$WOODS;
            case "tile.leaves" -> new String[] {"oak", "spruce", "birch", "jungle"};
            case "tile.leaves2" -> new String[] {"acacia", "big_oak"};
            case "tile.sapling" -> MCC$WOODS;
            case "tile.cloth", "tile.clayHardenedStained", "tile.stainedGlass", "tile.woolCarpet", "tile.thinStainedGlass" -> MCC$COLORS;
            case "tile.sandStone" -> new String[] {"default", "chiseled", "smooth"};
            case "tile.stonebricksmooth" -> new String[] {"default", "mossy", "cracked", "chiseled"};
            case "tile.cobbleWall" -> new String[] {"normal", "mossy"};
            case "tile.quartzBlock" -> new String[] {"default", "chiseled", "lines"};
            case "tile.tallgrass" -> new String[] {"shrub", "grass", "fern"};
            case "tile.monsterStoneEgg" -> new String[] {"stone", "cobble", "brick", "mossybrick", "crackedbrick", "chiseledbrick"};
            default -> null;
        };
    }

    @Override
    public String getUnlocalizedName() {
        return blockInstance == null ? super.getUnlocalizedName() : blockInstance.getUnlocalizedName();
    }

    @Override
    public CreativeTabs getCreativeTab() {
        return blockInstance == null ? super.getCreativeTab() : blockInstance.getCreativeTabToDisplayOn();
    }

    @Override
    public void getSubItems(Item item, CreativeTabs tab, List list) {
        if (blockInstance != null) blockInstance.getSubBlocks(item, tab, list);
        // an ItemBlock subclass that lists its own stacks through the Forge item hook (RedPower's ItemMicro: wires, tubes, covers, from its placers); only ever adds
        java.util.ArrayList<ItemStack> own = new java.util.ArrayList<>();
        addCreativeItems(own);
        for (ItemStack s : own) {
            boolean known = false;
            for (Object o : list) if (o instanceof ItemStack t && t.getItem() == s.getItem() && t.getItemDamage() == s.getItemDamage()) known = true;
            if (!known) list.add(s);
        }
    }

    @Override
    public void registerIcons(IIconRegister register) {
        String s = blockInstance == null ? null : blockInstance.getItemIconName();
        if (s != null) this.itemIcon = register.registerIcon(s);
    }
}
