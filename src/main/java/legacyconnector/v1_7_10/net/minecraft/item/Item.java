package legacyconnector.v1_7_10.net.minecraft.item;

import java.util.List;
import java.util.Random;
import java.util.UUID;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.IIconRegister;
import legacyconnector.v1_7_10.net.minecraft.creativetab.CreativeTabs;
import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase;
import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.util.IIcon;
import legacyconnector.v1_7_10.net.minecraft.util.RegistryNamespaced;
import legacyconnector.v1_7_10.net.minecraft.util.StatCollector;
import legacyconnector.v1_7_10.net.minecraft.world.World;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.ItemBridge;

/**
 * The 1.7.10 Item API. Like blocks, a legacy item is logic only: {@link ItemBridge} registers one modern item per
 * known subtype (flattening metadata the way vanilla did in 1.13) and forwards use/tooltip/tick callbacks here.
 */
public class Item {
    public static final RegistryNamespaced itemRegistry = ItemBridge.legacyRegistry();

    /** Forge: stable handle to this item. */
    public final legacyconnector.v1_7_10.cpw.mods.fml.common.registry.RegistryDelegate<Item> delegate =
            new legacyconnector.v1_7_10.cpw.mods.fml.common.registry.RegistryDelegate.Delegate<>(this, Item.class, itemRegistry);
    protected static final UUID field_111210_e = UUID.fromString("CB3F55D3-645C-4F38-A497-9C13A33DB5CF");
    protected static Random itemRand = new Random();

    protected int maxStackSize = 64;
    private int maxDamage;
    protected boolean bFull3D;
    protected boolean hasSubtypes;
    private Item containerItem;
    private String potionEffect;
    private String unlocalizedName;
    protected IIcon itemIcon;
    /** Minecraft 1.4.7: the item's tile in its sprite sheet ({@code Item.iconIndex}); -1 for items that register icons (see SpriteSheets147). */
    public int iconIndex = -1;
    private String mcc$textureFile;
    protected String iconString;
    private CreativeTabs tabToDisplayOn;
    protected boolean canRepair = true;

    /** Modern items registered for this legacy item, by metadata; filled by {@link ItemBridge}. */
    public final java.util.Map<Integer, net.minecraft.world.item.Item> mcc$variants = new java.util.TreeMap<>();

    /** Non-null for wrappers of vanilla (or modern-only) items. */
    public org.kylepitcock.legacyconnector.v1_7_10.bridge.VanillaInfo mcc$vanilla;

    public Item() {
        this.mcc$vanilla = null;
    }

    /** Wrapper constructor for vanilla items. */
    public Item(org.kylepitcock.legacyconnector.v1_7_10.bridge.VanillaInfo info) {
        this.mcc$vanilla = info;
        this.unlocalizedName = org.kylepitcock.legacyconnector.v1_7_10.bridge.VanillaNames.unlocalized(false, info.legacyName());
        this.iconString = info.legacyName();
        ItemBridge.initVanilla(this, info);
    }

    /** Lets the bridge copy modern properties into a vanilla wrapper. */
    public void mcc$setVanillaProperties(int stackSize, int maxDamage, boolean subtypes) {
        this.maxStackSize = stackSize;
        this.maxDamage = maxDamage;
        this.hasSubtypes = subtypes;
    }

    // ------------------------------------------------------------------ static lookups

    /** The block face the player is looking at (reach 4.5 survival / 5 creative), or null. */
    protected legacyconnector.v1_7_10.net.minecraft.util.MovingObjectPosition getMovingObjectPositionFromPlayer(
            legacyconnector.v1_7_10.net.minecraft.world.World world, legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player, boolean liquids) {
        double reach = player.mcc$player().isCreative() ? 5.0D : 4.5D;
        var eye = player.mcc$player().getEyePosition(1.0F);
        var look = player.mcc$player().getViewVector(1.0F);
        return world.rayTraceBlocks(
                legacyconnector.v1_7_10.net.minecraft.util.Vec3.createVectorHelper(eye.x, eye.y, eye.z),
                legacyconnector.v1_7_10.net.minecraft.util.Vec3.createVectorHelper(eye.x + look.x * reach, eye.y + look.y * reach, eye.z + look.z * reach),
                liquids, !liquids, false);
    }

    public static int getIdFromItem(Item item) {
        return ItemBridge.idOf(item);
    }

    public static Item getItemById(int id) {
        return ItemBridge.byId(id);
    }

    public static Item getItemFromBlock(Block block) {
        Item item = ItemBridge.fromBlock(block);
        // an id-based version's block that has no item (a mod never registered it, or registered it as a block only) still had an ItemBlock in 1.6.4
        if (item == null && block != null && block.mcc$vanilla == null
                && org.kylepitcock.legacyconnector.v1_7_10.bridge.BlockBridge.registerImplicitNow(block)) item = ItemBridge.fromBlock(block);
        return item;
    }

    public static void registerItems() {
    }

    // ------------------------------------------------------------------ builder-style setters

    public Item setMaxStackSize(int size) {
        this.maxStackSize = size;
        return this;
    }

    public Item setHasSubtypes(boolean subtypes) {
        this.hasSubtypes = subtypes;
        return this;
    }

    public Item setMaxDamage(int damage) {
        this.maxDamage = damage;
        return this;
    }

    public Item setUnlocalizedName(String name) {
        this.unlocalizedName = name;
        return this;
    }

    public Item setTextureName(String name) {
        this.iconString = name;
        return this;
    }

    public Item setCreativeTab(CreativeTabs tab) {
        this.tabToDisplayOn = tab;
        return this;
    }

    public Item setFull3D() {
        this.bFull3D = true;
        return this;
    }

    public Item setContainerItem(Item item) {
        this.containerItem = item;
        return this;
    }

    public Item setPotionEffect(String effect) {
        this.potionEffect = effect;
        return this;
    }

    public Item setNoRepair() {
        this.canRepair = false;
        return this;
    }

    // ------------------------------------------------------------------ getters

    public int getItemStackLimit() {
        return maxStackSize;
    }

    public int getItemStackLimit(ItemStack stack) {
        return getItemStackLimit();
    }

    public boolean getHasSubtypes() {
        return hasSubtypes;
    }

    public int getMaxDamage() {
        return maxDamage;
    }

    public int getMaxDamage(ItemStack stack) {
        return getMaxDamage();
    }

    public boolean isDamageable() {
        return maxDamage > 0 && !hasSubtypes;
    }

    /** Forge: whether the damage bar shows (1.7.10 default: damageable and damaged). */
    public boolean showDurabilityBar(ItemStack stack) {
        return isDamageable() && isDamaged(stack);
    }

    /** Forge: 0 (full) to 1 (broken) fraction for the bar. */
    public double getDurabilityForDisplay(ItemStack stack) {
        int max = getMaxDamage(stack);
        return max <= 0 ? 0 : (double) getDamage(stack) / max;
    }

    public boolean isDamaged(ItemStack stack) {
        return stack.getItemDamage() > 0;
    }

    public int getDamage(ItemStack stack) {
        // 1.7.10: the stack's itemDamage, which is the metadata for items that are not damageable.
        return stack.getItemDamage();
    }

    public void setDamage(ItemStack stack, int damage) {
        stack.mcc$setRawDamage(Math.max(0, damage));
    }

    public int getMetadata(int damage) {
        return 0;
    }

    public String getUnlocalizedName() {
        return "item." + unlocalizedName;
    }

    public String getUnlocalizedName(ItemStack stack) {
        return "item." + unlocalizedName;
    }

    public String getUnlocalizedNameInefficiently(ItemStack stack) {
        String s = getUnlocalizedName(stack);
        return s == null ? "" : StatCollector.translateToLocal(s);
    }

    public String getItemStackDisplayName(ItemStack stack) {
        // vanilla wrappers have no legacy lang entries: their name is the modern item's (Thaumonomicon recipe tooltips)
        if (mcc$vanilla != null && stack != null) {
            net.minecraft.world.item.ItemStack modern = stack.mcc$modern();
            // 1.7.10 has an ItemBlock for water, lava and fire; the modern ones have no item and the empty stack's name is "Air"
            if (modern.isEmpty() && this instanceof ItemBlock ib && ib.mcc$block() != null) {
                net.minecraft.world.level.block.Block block = org.kylepitcock.legacyconnector.v1_7_10.bridge.BlockBridge.toModern(ib.mcc$block(), 0).getBlock();
                if (block != net.minecraft.world.level.block.Blocks.AIR) return block.getName().getString();
            }
            return modern.getHoverName().getString();
        }
        return StatCollector.translateToLocal(getUnlocalizedNameInefficiently(stack) + ".name").trim();
    }

    protected String getIconString() {
        return iconString == null ? "MISSING_ICON_ITEM_" + getIdFromItem(this) + "_" + unlocalizedName : iconString;
    }

    public CreativeTabs getCreativeTab() {
        return tabToDisplayOn;
    }

    public CreativeTabs[] getCreativeTabs() {
        return new CreativeTabs[] {getCreativeTab()};
    }

    /** Whether the mod's own class (not the shim) overrides {@code getCreativeTabs}. */
    public boolean mcc$overridesCreativeTabs() {
        for (Class<?> c = getClass(); c != null && c != Object.class && !c.getName().startsWith("legacyconnector."); c = c.getSuperclass()) {
            try {
                c.getDeclaredMethod("getCreativeTabs");
                return true;
            } catch (NoSuchMethodException e) {
                // next superclass
            }
        }
        return false;
    }

    private boolean mcc$vanillaContainerResolved;

    public Item getContainerItem() {
        // vanilla wrappers carry no setContainerItem call: the water, lava and milk buckets leave a bucket (Traincraft's locomotives
        // swallowed the bucket they were filled from), which the game's own crafting remainder says
        if (containerItem == null && mcc$vanilla != null && !mcc$vanillaContainerResolved) {
            mcc$vanillaContainerResolved = true;
            containerItem = ItemBridge.vanillaContainerItem(mcc$vanilla);
        }
        return containerItem;
    }

    public boolean hasContainerItem() {
        return getContainerItem() != null;
    }

    public ItemStack getContainerItem(ItemStack stack) {
        return hasContainerItem() ? new ItemStack(getContainerItem()) : null;
    }

    public boolean hasContainerItem(ItemStack stack) {
        return hasContainerItem();
    }

    public boolean doesContainerItemLeaveCraftingGrid(ItemStack stack) {
        return true;
    }

    public String getPotionEffect(ItemStack stack) {
        return potionEffect;
    }

    public boolean isPotionIngredient(ItemStack stack) {
        return potionEffect != null;
    }

    public boolean isFull3D() {
        return bFull3D;
    }

    public boolean shouldRotateAroundWhenRendering() {
        return false;
    }

    // ---- Forge hooks 1.7.10 mods override or call

    /** The font used for this stack's tooltip; null: the default one. */
    public legacyconnector.v1_7_10.net.minecraft.client.gui.FontRenderer getFontRenderer(ItemStack stack) {
        return null;
    }

    public boolean isValidArmor(ItemStack stack, int armorType, legacyconnector.v1_7_10.net.minecraft.entity.Entity entity) {
        return this instanceof ItemArmor armor && armor.armorType == armorType;
    }

    public String getArmorTexture(ItemStack stack, legacyconnector.v1_7_10.net.minecraft.entity.Entity entity, int slot, String type) {
        // 1.5 and 1.6 mods override the form with the texture layer instead (2 for leggings, else 1)
        return getArmorTexture(stack, entity, slot, slot == 2 ? 2 : 1);
    }

    /** Forge 1.5/1.6 shape of {@link #getArmorTexture(ItemStack, legacyconnector.v1_7_10.net.minecraft.entity.Entity, int, String)}. */
    public String getArmorTexture(ItemStack stack, legacyconnector.v1_7_10.net.minecraft.entity.Entity entity, int slot, int layer) {
        return null;
    }

    public legacyconnector.v1_7_10.net.minecraft.client.model.ModelBiped getArmorModel(legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase entity,
            ItemStack stack, int slot) {
        return null;
    }

    public void onArmorTick(legacyconnector.v1_7_10.net.minecraft.world.World world, legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player,
            ItemStack stack) {
        onArmorTickUpdate(world, player, stack);
    }

    /** Forge 1.4.7 to 1.6.4 name of {@link #onArmorTick} (1.7.10 renamed it): mods of those versions override this one (IC2's nightvision goggles). */
    public void onArmorTickUpdate(legacyconnector.v1_7_10.net.minecraft.world.World world, legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player,
            ItemStack stack) {
    }

    public boolean onBlockStartBreak(ItemStack stack, int x, int y, int z, legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player) {
        return false;
    }

    public com.google.common.collect.Multimap getAttributeModifiers(ItemStack stack) {
        return getItemAttributeModifiers();
    }

    public com.google.common.collect.Multimap getItemAttributeModifiers() {
        return com.google.common.collect.HashMultimap.create();
    }

    public int getItemEnchantability(ItemStack stack) {
        return getItemEnchantability();
    }

    public boolean isBookEnchantable(ItemStack stack, ItemStack book) {
        return true;
    }

    public boolean hasCustomEntity(ItemStack stack) {
        return false;
    }

    public legacyconnector.v1_7_10.net.minecraft.entity.Entity createEntity(legacyconnector.v1_7_10.net.minecraft.world.World world,
            legacyconnector.v1_7_10.net.minecraft.entity.Entity location, ItemStack stack) {
        return null;
    }

    public float getSmeltingExperience(ItemStack stack) {
        return -1.0F;
    }

    public boolean onEntitySwing(legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase entity, ItemStack stack) {
        return false;
    }

    public boolean doesSneakBypassUse(legacyconnector.v1_7_10.net.minecraft.world.World world, int x, int y, int z,
            legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player) {
        return false;
    }

    public int getDisplayDamage(ItemStack stack) {
        return stack.getItemDamage();
    }

    public boolean isBeaconPayment(ItemStack stack) {
        return false;
    }

    public static final java.util.UUID itemModifierUUID = java.util.UUID.fromString("CB3F55D3-645C-4F38-A497-9C13A33DB5CF");

    public int getItemEnchantability() {
        // 1.7.10's ItemBook: the vanilla book wrapper is a plain Item
        return mcc$vanilla != null && "minecraft:book".equals(mcc$vanilla.legacyName()) ? 1 : 0;
    }

    public boolean isItemTool(ItemStack stack) {
        return getItemStackLimit() == 1 && isDamageable();
    }

    public boolean isMap() {
        return false;
    }

    public boolean getShareTag() {
        return true;
    }

    public boolean canItemEditBlocks() {
        return false;
    }

    public boolean isRepairable() {
        return canRepair && isDamageable();
    }

    public boolean getIsRepairable(ItemStack toRepair, ItemStack material) {
        return false;
    }

    public EnumRarity getRarity(ItemStack stack) {
        return stack.isItemEnchanted() ? EnumRarity.rare : EnumRarity.common;
    }

    public boolean hasEffect(ItemStack stack) {
        return stack.isItemEnchanted();
    }

    public boolean hasEffect(ItemStack stack, int pass) {
        return hasEffect(stack) && (pass == 0 || this != legacyconnector.v1_7_10.net.minecraft.init.Items.mcc$potion());
    }

    public EnumAction getItemUseAction(ItemStack stack) {
        return EnumAction.none;
    }

    public int getMaxItemUseDuration(ItemStack stack) {
        return 0;
    }

    public float getStrVsBlock(ItemStack stack, Block block) {
        return 1.0F;
    }

    public float getDigSpeed(ItemStack stack, Block block, int meta) {
        return getStrVsBlock(stack, block);
    }

    public boolean canHarvestBlock(Block block, ItemStack stack) {
        return canItemHarvestBlock(block);
    }

    public boolean canItemHarvestBlock(Block block) {
        return false;
    }

    /** Forge: tool class -> harvest level, set with {@link #setHarvestLevel}. */
    private final java.util.Map<String, Integer> mcc$toolClasses = new java.util.HashMap<>();

    public void setHarvestLevel(String toolClass, int level) {
        if (level < 0) mcc$toolClasses.remove(toolClass);
        else mcc$toolClasses.put(toolClass, level);
        legacyconnector.v1_7_10.net.minecraftforge.common.ForgeHooks.mcc$toolClass(this, toolClass, level);
    }

    public int getHarvestLevel(ItemStack stack, String toolClass) {
        Integer level = mcc$toolClasses.get(toolClass);
        return level == null ? -1 : level;
    }

    public java.util.Set<String> getToolClasses(ItemStack stack) {
        return java.util.Collections.unmodifiableSet(mcc$toolClasses.keySet());
    }

    /** Melee damage this item adds (swords, tools); becomes the modern attack damage attribute. */
    public float mcc$attackDamage() {
        return 0.0F;
    }

    /**
     * 1.4.7/1.5.2 {@code getDamageVsEntity(target)}: the melee damage of the item against that entity (1 for a plain item). Mods override it on
     * their own items and change it at run time (a weapon whose mode sets its damage); the attack asks it per hit (see the item adapters).
     */
    public int getDamageVsEntity(legacyconnector.v1_7_10.net.minecraft.entity.Entity target) {
        return 1;
    }

    // ------------------------------------------------------------------ rendering (client)

    public IIcon getIconFromDamage(int damage) {
        // an index-based (1.4.7) item has no icon of its own: registerIcons would only have filled in a placeholder for it
        if (iconIndex >= 0 && mcc$vanilla == null) return org.kylepitcock.legacyconnector.v1_6_4.bridge.SpriteSheets147.mcc$icon(this, iconIndex);
        if (itemIcon == null) {
            if (mcc$vanilla != null) return mcc$vanillaItemIcon(damage, 0);
        }
        return itemIcon;
    }

    /** Minecraft 1.4.7: the item's tile in its sprite sheet. */
    public Item setIconIndex(int index) {
        this.iconIndex = index;
        return this;
    }

    /** Minecraft 1.4.7: the item's tile as (column, row) of its 16x16 sprite sheet (RedPower's tools). */
    public Item setIconCoord(int column, int row) {
        this.iconIndex = row * 16 + column;
        return this;
    }

    /** Forge 1.4.7's per-item sprite sheet ({@code ITextureProvider}); {@code /gui/items.png} unless set. */
    public Item setTextureFile(String file) {
        this.mcc$textureFile = file;
        return this;
    }

    public String getTextureFile() {
        return mcc$textureFile != null ? mcc$textureFile : "/gui/items.png";
    }

    public IIcon getIconFromDamageForRenderPass(int damage, int pass) {
        if (pass > 0 && itemIcon == null && mcc$vanilla != null) {
            IIcon icon = mcc$vanillaItemIcon(damage, pass);
            if (icon != null) return icon;
        }
        return getIconFromDamage(damage);
    }

    private static final legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureMap VANILLA_ICONS =
            new legacyconnector.v1_7_10.net.minecraft.client.renderer.texture.TextureMap(1, "textures/items");

    /**
     * A vanilla item's icon under its 1.7.10 name, read from the modern model of the item its damage maps to (mods draw
     * vanilla items' icons: {@code Items.dye.getIconFromDamage(4)} is lapis lazuli).
     */
    protected final IIcon mcc$vanillaItemIcon(int damage, int pass) {
        if (!net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) return null;
        var modern = new ItemStack(this, 1, damage).mcc$modern();
        String name = org.kylepitcock.legacyconnector.v1_7_10.client.VanillaModelIcons.itemName(modern.getItem(), pass);
        return name == null ? null : VANILLA_ICONS.registerIcon("minecraft:" + name);
    }

    public final IIcon getIconIndex(ItemStack stack) {
        return getIconFromDamage(stack.getItemDamage());
    }

    public IIcon getIcon(ItemStack stack, int pass) {
        return getIconFromDamageForRenderPass(stack.getItemDamage(), pass);
    }

    public boolean requiresMultipleRenderPasses() {
        return false;
    }

    public int getRenderPasses(int metadata) {
        return requiresMultipleRenderPasses() ? 2 : 1;
    }

    public int getColorFromItemStack(ItemStack stack, int pass) {
        return 16777215;
    }

    public int getSpriteNumber() {
        return 1;
    }

    public void registerIcons(IIconRegister register) {
        this.itemIcon = register.registerIcon(getIconString());
    }

    public void getSubItems(Item item, CreativeTabs tab, List list) {
        // Forge 3.x (1.2.5) and the 1.3-1.4 hook: an item lists its subtypes through addCreativeItems (RedPower's ItemParts: ruby, ingots, nikolite... on one id)
        java.util.ArrayList<ItemStack> items = new java.util.ArrayList<>();
        addCreativeItems(items);
        if (items.isEmpty()) items.add(new ItemStack(item, 1, 0));
        list.addAll(items);
    }

    /** Forge 3.x / 1.4.7: the stacks the item shows in the creative inventory and NEI (the default is the item itself); the default {@code getSubItems} reads it. */
    public void addCreativeItems(java.util.ArrayList itemList) {
    }

    public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean advanced) {
    }

    // ------------------------------------------------------------------ gameplay callbacks

    public boolean onItemUse(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side, float hitX, float hitY, float hitZ) {
        return false;
    }

    public boolean onItemUseFirst(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side, float hitX, float hitY, float hitZ) {
        return onItemUseFirst(stack, player, world, x, y, z, side);
    }

    /** Forge 3.x (Minecraft 1.2.5) {@code onItemUseFirst}: before the block is activated, without the hit position; 1.2.5 mods override this one. */
    public boolean onItemUseFirst(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side) {
        return false;
    }

    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        return stack;
    }

    public ItemStack onEaten(ItemStack stack, World world, EntityPlayer player) {
        return stack;
    }

    public void onPlayerStoppedUsing(ItemStack stack, World world, EntityPlayer player, int itemInUseCount) {
    }

    public void onUsingTick(ItemStack stack, EntityPlayer player, int count) {
    }

    public void onUpdate(ItemStack stack, World world, Entity entity, int slot, boolean isCurrentItem) {
    }

    public void onCreated(ItemStack stack, World world, EntityPlayer player) {
    }

    public boolean hitEntity(ItemStack stack, EntityLivingBase target, EntityLivingBase attacker) {
        return false;
    }

    public boolean onBlockDestroyed(ItemStack stack, World world, Block block, int x, int y, int z, EntityLivingBase entity) {
        return false;
    }

    /** Forge: true when a sneaking click should still reach {@link #onItemUse} instead of the block's own activation. */
    public boolean shouldPassSneakingClickToBlock(World world, int x, int y, int z) {
        return false;
    }

    public boolean itemInteractionForEntity(ItemStack stack, EntityPlayer player, EntityLivingBase entity) {
        return itemInteractionForEntity(stack, entity);
    }

    /** Forge 3.x (Minecraft 1.2.5) {@code itemInteractionForEntity(stack, entity)}: a right click on a mob; 1.2.5 mods override this one (no player argument). */
    public boolean itemInteractionForEntity(ItemStack stack, EntityLivingBase entity) {
        return false;
    }

    public boolean onLeftClickEntity(ItemStack stack, EntityPlayer player, Entity entity) {
        return false;
    }

    public boolean onDroppedByPlayer(ItemStack item, EntityPlayer player) {
        return true;
    }

    public boolean onEntityItemUpdate(legacyconnector.v1_7_10.net.minecraft.entity.item.EntityItem entityItem) {
        return false;
    }

    public int getEntityLifespan(ItemStack stack, World world) {
        return 6000;
    }

    @Override
    public String toString() {
        return "LegacyItem{" + unlocalizedName + "}";
    }

    /** Tool tiers. Mods add their own through {@code EnumHelper.addToolMaterial}. */
    public enum ToolMaterial {
        WOOD(0, 59, 2.0F, 0.0F, 15),
        STONE(1, 131, 4.0F, 1.0F, 5),
        IRON(2, 250, 6.0F, 2.0F, 14),
        EMERALD(3, 1561, 8.0F, 3.0F, 10),
        GOLD(0, 32, 12.0F, 0.0F, 22);

        private final int harvestLevel;
        private final int maxUses;
        private final float efficiencyOnProperMaterial;
        private final float damageVsEntity;
        private final int enchantability;
        /** Forge: repair item of mod materials. */
        public Item customCraftingMaterial = null;

        ToolMaterial(int harvestLevel, int maxUses, float efficiency, float damage, int enchantability) {
            this.harvestLevel = harvestLevel;
            this.maxUses = maxUses;
            this.efficiencyOnProperMaterial = efficiency;
            this.damageVsEntity = damage;
            this.enchantability = enchantability;
        }

        public int getMaxUses() {
            return maxUses;
        }

        public float getEfficiencyOnProperMaterial() {
            return efficiencyOnProperMaterial;
        }

        public float getDamageVsEntity() {
            return damageVsEntity;
        }

        public int getHarvestLevel() {
            return harvestLevel;
        }

        public int getEnchantability() {
            return enchantability;
        }

        public ToolMaterial setRepairItem(ItemStack stack) {
            if (customCraftingMaterial != null) throw new RuntimeException("Repair material has already been set");
            customCraftingMaterial = stack.getItem();
            return this;
        }

        /** The stack that repairs tools of this tier. */
        public ItemStack getRepairItemStack() {
            Item item = getBaseItemForRepair();
            return item == null ? null : new ItemStack(item, 1, 0);
        }

        public Item getBaseItemForRepair() {
            // No switch: EnumHelper appends constants after javac's switch map was built.
            if (this == WOOD) return Item.getItemFromBlock(legacyconnector.v1_7_10.net.minecraft.init.Blocks.planks);
            if (this == STONE) return Item.getItemFromBlock(legacyconnector.v1_7_10.net.minecraft.init.Blocks.cobblestone);
            if (this == IRON) return legacyconnector.v1_7_10.net.minecraft.init.Items.iron_ingot;
            if (this == EMERALD) return legacyconnector.v1_7_10.net.minecraft.init.Items.diamond;
            if (this == GOLD) return legacyconnector.v1_7_10.net.minecraft.init.Items.gold_ingot;
            return customCraftingMaterial;
        }
    }

    /** Forge: lets an item change the chest content that picks it when a structure chest is filled (default: unchanged). */
    public legacyconnector.v1_7_10.net.minecraft.util.WeightedRandomChestContent getChestGenBase(
            legacyconnector.v1_7_10.net.minecraftforge.common.ChestGenHooks chest, Random rnd,
            legacyconnector.v1_7_10.net.minecraft.util.WeightedRandomChestContent original) {
        return original;
    }

    public IIcon getIcon(ItemStack stack, int renderPass, legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player, ItemStack usingItem, int useRemaining) {
        return getIcon(stack, renderPass);
    }

    // ------------------------------------------------------------------ RF on items without the RF interface

    /**
     * Mods call the CoFH {@code IEnergyContainerItem} methods on items whose own copies were stripped with the RF API's
     * {@code @Optional} (Tinkers' tools): they answer from the stack's NeoForge energy capability (1 RF = 1 FE), 0 without one.
     */
    public int getEnergyStored(ItemStack stack) {
        var storage = mcc$energy(stack);
        return storage == null ? 0 : mcc$energyCall(() -> storage.getEnergyStored());
    }

    public int getMaxEnergyStored(ItemStack stack) {
        var storage = mcc$energy(stack);
        return storage == null ? 0 : mcc$energyCall(() -> storage.getMaxEnergyStored());
    }

    public int receiveEnergy(ItemStack stack, int maxReceive, boolean simulate) {
        var storage = mcc$energy(stack);
        return storage == null ? 0 : mcc$energyCall(() -> storage.receiveEnergy(maxReceive, simulate));
    }

    public int extractEnergy(ItemStack stack, int maxExtract, boolean simulate) {
        var storage = mcc$energy(stack);
        return storage == null ? 0 : mcc$energyCall(() -> storage.extractEnergy(maxExtract, simulate));
    }

    /** Set while a capability answers: an item whose capability calls these methods back gets 0 instead of looping. */
    private static final ThreadLocal<Boolean> MCC$IN_ENERGY = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private static net.neoforged.neoforge.energy.IEnergyStorage mcc$energy(ItemStack stack) {
        if (stack == null || MCC$IN_ENERGY.get()) return null;
        var modern = ItemStack.mcc$toModern(stack);
        if (modern.isEmpty()) return null;
        try {
            return modern.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.ITEM);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static int mcc$energyCall(java.util.function.IntSupplier call) {
        MCC$IN_ENERGY.set(Boolean.TRUE);
        try {
            return call.getAsInt();
        } catch (RuntimeException e) {
            return 0;
        } finally {
            MCC$IN_ENERGY.set(Boolean.FALSE);
        }
    }
}
