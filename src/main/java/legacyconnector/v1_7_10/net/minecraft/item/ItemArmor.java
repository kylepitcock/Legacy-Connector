package legacyconnector.v1_7_10.net.minecraft.item;

/**
 * Vanilla 1.7.10 armor: armorType 0 helmet, 1 chestplate, 2 leggings, 3 boots. Legacy armor is wearable in that
 * slot and gives its armor points (see LegacyItemAdapter / ItemBridge).
 */
public class ItemArmor extends legacyconnector.v1_7_10.net.minecraft.item.Item {
    public final int armorType;
    public final int damageReduceAmount;
    public final int renderIndex;
    private final ArmorMaterial material;

    public ItemArmor(org.kylepitcock.legacyconnector.v1_7_10.bridge.VanillaInfo info) {
        super(info);
        int type = 1;
        int defense = 0;
        if (info.modern() instanceof net.minecraft.world.item.ArmorItem a) {
            type = switch (a.getType()) {
                case HELMET -> 0;
                case CHESTPLATE, BODY -> 1;
                case LEGGINGS -> 2;
                case BOOTS -> 3;
            };
            defense = a.getDefense();
        }
        this.armorType = type;
        this.damageReduceAmount = defense;
        this.renderIndex = 0;
        this.material = info.modern() instanceof net.minecraft.world.item.ArmorItem a ? mcc$material(a) : ArmorMaterial.IRON;
    }

    private static ArmorMaterial mcc$material(net.minecraft.world.item.ArmorItem a) {
        var m = a.getMaterial().value();
        if (m == net.minecraft.world.item.ArmorMaterials.LEATHER.value()) return ArmorMaterial.CLOTH;
        if (m == net.minecraft.world.item.ArmorMaterials.CHAIN.value()) return ArmorMaterial.CHAIN;
        if (m == net.minecraft.world.item.ArmorMaterials.GOLD.value()) return ArmorMaterial.GOLD;
        if (m == net.minecraft.world.item.ArmorMaterials.DIAMOND.value()) return ArmorMaterial.DIAMOND;
        return ArmorMaterial.IRON;
    }

    /** {@code field_94603_a}: icon names of the empty armor slot outlines, indexed by armor type; mods read it from registerIcons. */
    public static final String[] EMPTY_SLOT_NAMES = {"minecraft:items/empty_armor_slot_helmet", "minecraft:items/empty_armor_slot_chestplate",
            "minecraft:items/empty_armor_slot_leggings", "minecraft:items/empty_armor_slot_boots"};

    private static final String[] mcc$EMPTY_SLOTS = {"empty_armor_slot_helmet", "empty_armor_slot_chestplate", "empty_armor_slot_leggings",
            "empty_armor_slot_boots"};

    /** {@code func_94602_b}: the outline icon an empty armor slot of this type shows (0 helmet ... 3 boots). */
    public static legacyconnector.v1_7_10.net.minecraft.util.IIcon getBackgroundIcon(int armorType) {
        if (armorType < 0 || armorType > 3) return null;
        return org.kylepitcock.legacyconnector.v1_7_10.bridge.VanillaOps.itemIcon(mcc$EMPTY_SLOTS[armorType]);
    }

    protected ItemArmor() {
        this(ArmorMaterial.IRON, 0, 1);
    }

    public ItemArmor(ArmorMaterial material, int renderIndex, int armorType) {
        super();
        this.material = material == null ? ArmorMaterial.IRON : material;
        this.armorType = armorType;
        this.renderIndex = renderIndex;
        this.damageReduceAmount = armorType >= 0 && armorType < 4 ? this.material.getDamageReductionAmount(armorType) : 0;
        this.setMaxDamage(armorType >= 0 && armorType < 4 ? this.material.getDurability(armorType) : 0);
        setCreativeTab(legacyconnector.v1_7_10.net.minecraft.creativetab.CreativeTabs.tabCombat);
        this.maxStackSize = 1;
    }

    /** Right-clicking armor puts it on when its slot is empty (1.7.10's ItemArmor did; Fisk's suit pieces call super.onItemRightClick). */
    @Override
    public ItemStack onItemRightClick(ItemStack stack, legacyconnector.v1_7_10.net.minecraft.world.World world,
            legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player) {
        if (stack == null || player == null || armorType < 0 || armorType > 3) return stack;
        if (player.getCurrentArmor(3 - armorType) == null) {
            player.setCurrentItemOrArmor(4 - armorType, stack.copy());
            stack.mcc$setCount(0);
        }
        return stack;
    }

    public ArmorMaterial getArmorMaterial() {
        return material;
    }

    @Override
    public int getItemEnchantability() {
        return material.getEnchantability();
    }

    @Override
    public boolean getIsRepairable(ItemStack toRepair, ItemStack repair) {
        Item base = material.getBaseItemForRepair();
        return base != null && repair != null && repair.getItem() == base || super.getIsRepairable(toRepair, repair);
    }

    /** Forge: texture of the worn armor ("modid:textures/models/armor/x_layer_1.png"), or null for the default. */
    @Override
    public String getArmorTexture(ItemStack stack, legacyconnector.v1_7_10.net.minecraft.entity.Entity entity, int slot, String type) {
        return super.getArmorTexture(stack, entity, slot, type);
    }

    /** Armor tiers. Mods add their own through {@code EnumHelper.addArmorMaterial}. */
    public enum ArmorMaterial {
        CLOTH(5, new int[] {1, 3, 2, 1}, 15),
        CHAIN(15, new int[] {2, 5, 4, 1}, 12),
        IRON(15, new int[] {2, 6, 5, 2}, 9),
        GOLD(7, new int[] {2, 5, 3, 1}, 25),
        DIAMOND(33, new int[] {3, 8, 6, 3}, 10);

        private static final int[] MAX_DAMAGE_ARRAY = {11, 16, 15, 13};
        private final int maxDamageFactor;
        private final int[] damageReductionAmountArray;
        private final int enchantability;
        /** Forge: repair item of mod materials. */
        public legacyconnector.v1_7_10.net.minecraft.item.Item customCraftingMaterial = null;

        ArmorMaterial(int maxDamageFactor, int[] reduction, int enchantability) {
            this.maxDamageFactor = maxDamageFactor;
            this.damageReductionAmountArray = reduction;
            this.enchantability = enchantability;
        }

        public int getDurability(int armorType) {
            return MAX_DAMAGE_ARRAY[armorType] * maxDamageFactor;
        }

        public int getDamageReductionAmount(int armorType) {
            return damageReductionAmountArray[armorType];
        }

        public int getEnchantability() {
            return enchantability;
        }

        public legacyconnector.v1_7_10.net.minecraft.item.Item getBaseItemForRepair() {
            // No switch: EnumHelper appends constants after javac's switch map was built.
            if (this == CLOTH) return legacyconnector.v1_7_10.net.minecraft.init.Items.leather;
            if (this == CHAIN || this == IRON) return legacyconnector.v1_7_10.net.minecraft.init.Items.iron_ingot;
            if (this == GOLD) return legacyconnector.v1_7_10.net.minecraft.init.Items.gold_ingot;
            if (this == DIAMOND) return legacyconnector.v1_7_10.net.minecraft.init.Items.diamond;
            return customCraftingMaterial;
        }
    }

    /** Whether a leather (cloth) armor stack was dyed. */
    public boolean hasColor(ItemStack stack) {
        if (material != ArmorMaterial.CLOTH || stack == null) return false;
        if (mcc$vanilla != null) return ItemStack.mcc$toModern(stack).has(net.minecraft.core.component.DataComponents.DYED_COLOR);
        legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound tag = stack.getTagCompound();
        return tag != null && tag.hasKey("display", 10) && tag.getCompoundTag("display").hasKey("color", 3);
    }

    /** Removes the dye of a leather armor stack. */
    public void removeColor(ItemStack stack) {
        if (material != ArmorMaterial.CLOTH || stack == null) return;
        if (mcc$vanilla != null) {
            ItemStack.mcc$toModern(stack).remove(net.minecraft.core.component.DataComponents.DYED_COLOR);
            return;
        }
        legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound tag = stack.getTagCompound();
        if (tag != null && tag.hasKey("display", 10)) {
            legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound display = tag.getCompoundTag("display");
            if (display.hasKey("color")) display.removeTag("color");
        }
    }

    public int getColor(ItemStack stack) {
        if (material != ArmorMaterial.CLOTH) return -1;
        if (mcc$vanilla != null) {
            var dyed = ItemStack.mcc$toModern(stack).get(net.minecraft.core.component.DataComponents.DYED_COLOR);
            return dyed != null ? dyed.rgb() & 0xFFFFFF : 10511680;
        }
        legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound tag = stack.getTagCompound();
        if (tag != null && tag.hasKey("display", 10) && tag.getCompoundTag("display").hasKey("color", 3)) return tag.getCompoundTag("display").getInteger("color");
        return 10511680;
    }

    public void func_82813_b(ItemStack stack, int color) {
        if (mcc$vanilla != null) {
            // vanilla leather armour keeps its dye in the modern component (what the client tints it by)
            ItemStack.mcc$toModern(stack).set(net.minecraft.core.component.DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(color, true));
            return;
        }
        legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) {
            tag = new legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound();
            stack.setTagCompound(tag);
        }
        legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound display = tag.getCompoundTag("display");
        if (!tag.hasKey("display", 10)) tag.setTag("display", display);
        display.setInteger("color", color);
    }
}
