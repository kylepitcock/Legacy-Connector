package org.kylepitcock.legacyconnector.v1_7_10.adapter;

import java.util.List;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Modern item for one metadata variant of a 1.7.10 item; all behaviour is forwarded through {@link ItemCallbacks}. */
public class LegacyItemAdapter extends net.minecraft.world.item.Item implements LegacyItemHolder {
    private final Item legacy;
    private final int meta;
    private final boolean customName;
    private final boolean customRarity;

    public LegacyItemAdapter(Item legacy, int meta, Properties properties) {
        super(properties);
        this.legacy = legacy;
        this.meta = meta;
        this.customName = LegacyBlockAdapter.overrides(legacy, "getItemStackDisplayName", legacyconnector.v1_7_10.net.minecraft.item.ItemStack.class);
        this.customRarity = LegacyBlockAdapter.overrides(legacy, "getRarity", legacyconnector.v1_7_10.net.minecraft.item.ItemStack.class);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return ItemCallbacks.useOn(legacy, context, false);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ItemCallbacks.use(legacy, level, player, hand);
    }

    @Override
    public boolean doesSneakBypassUse(ItemStack stack, net.minecraft.world.level.LevelReader level, BlockPos pos, Player player) {
        return ItemCallbacks.sneakBypass(legacy, level, pos, player) || super.doesSneakBypassUse(stack, level, pos, player);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        return ItemCallbacks.useOn(legacy, context, true);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        return ItemCallbacks.finishUsing(legacy, stack, level, entity);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return ItemCallbacks.useDuration(legacy, stack);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return ItemCallbacks.useAnimation(legacy, stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingUseDuration) {
        ItemCallbacks.useTick(legacy, stack, level, entity, remainingUseDuration);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        ItemCallbacks.releaseUsing(legacy, stack, level, entity, timeLeft);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        ItemCallbacks.inventoryTick(legacy, stack, level, entity, slot, selected);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        return ItemCallbacks.hurtEnemy(legacy, stack, target, attacker);
    }

    @Override
    public float getAttackDamageBonus(Entity target, float damage, net.minecraft.world.damagesource.DamageSource source) {
        return Math.max(-damage, ItemCallbacks.attackDamageBonus(legacy, target, source)) + super.getAttackDamageBonus(target, damage, source);
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miner) {
        return ItemCallbacks.mineBlock(legacy, stack, level, state, pos, miner);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        return ItemCallbacks.interactLiving(legacy, stack, player, target);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ItemCallbacks.tooltip(legacy, stack, tooltip, flag);
    }

    /** 1.7.10 re-equipped the held item only for another item or damage value; a stack whose NBT changes while held (a charged sword) stays up. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return ItemCallbacks.reequip(oldStack, newStack, slotChanged);
    }

    @Override
    public Component getName(ItemStack stack) {
        return ItemCallbacks.rarityName(legacy, stack, ItemCallbacks.name(legacy, stack, customName), customRarity);
    }

    @Override
    public String getDescriptionId() {
        return legacy.getUnlocalizedName() + ".name";
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        var view = legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$wrap(stack);
        return view != null && legacy.hasEffect(view);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        var view = legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$wrap(stack);
        return view != null && legacy.showDurabilityBar(view);
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        var view = legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$wrap(stack);
        double d = view == null ? 0 : legacy.getDurabilityForDisplay(view);
        return Math.round(13.0F - (float) Math.max(0, Math.min(1, d)) * 13.0F);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        var view = legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$wrap(stack);
        double d = view == null ? 0 : Math.max(0, Math.min(1, legacy.getDurabilityForDisplay(view)));
        return net.minecraft.util.Mth.hsvToRgb((float) (1.0 - d) / 3.0F, 1.0F, 1.0F);
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        return ItemCallbacks.destroySpeed(legacy, stack, state);
    }

    @Override
    public boolean isCorrectToolForDrops(ItemStack stack, BlockState state) {
        return ItemCallbacks.correctTool(legacy, stack, state) || super.isCorrectToolForDrops(stack, state);
    }

    /**
     * Legacy tools as modern tools: an item that is (or extends) the shim's pickaxe, axe, spade, hoe, sword or shears, or declares the
     * Forge tool class ({@code getToolClasses}), answers the matching ItemAbilities, so modern code (Create, farming and mining mods)
     * treats it like any other tool.
     */
    @Override
    public boolean canPerformAction(ItemStack stack, net.neoforged.neoforge.common.ItemAbility ability) {
        String toolClass = toolClassOf(ability);
        if (toolClass != null && hasToolClass(toolClass, stack)) return true;
        return super.canPerformAction(stack, ability);
    }

    private static String toolClassOf(net.neoforged.neoforge.common.ItemAbility a) {
        if (a == net.neoforged.neoforge.common.ItemAbilities.PICKAXE_DIG) return "pickaxe";
        if (a == net.neoforged.neoforge.common.ItemAbilities.AXE_DIG || a == net.neoforged.neoforge.common.ItemAbilities.AXE_STRIP
                || a == net.neoforged.neoforge.common.ItemAbilities.AXE_SCRAPE || a == net.neoforged.neoforge.common.ItemAbilities.AXE_WAX_OFF) return "axe";
        if (a == net.neoforged.neoforge.common.ItemAbilities.SHOVEL_DIG || a == net.neoforged.neoforge.common.ItemAbilities.SHOVEL_FLATTEN) return "shovel";
        if (a == net.neoforged.neoforge.common.ItemAbilities.HOE_DIG || a == net.neoforged.neoforge.common.ItemAbilities.HOE_TILL) return "hoe";
        if (a == net.neoforged.neoforge.common.ItemAbilities.SWORD_DIG) return "sword";
        if (a == net.neoforged.neoforge.common.ItemAbilities.SHEARS_DIG || a == net.neoforged.neoforge.common.ItemAbilities.SHEARS_HARVEST) return "shears";
        return null;
    }

    private boolean hasToolClass(String toolClass, ItemStack stack) {
        switch (toolClass) {
            case "pickaxe": if (legacy instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemPickaxe) return true; break;
            case "axe": if (legacy instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemAxe) return true; break;
            case "shovel": if (legacy instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemSpade) return true; break;
            case "hoe": if (legacy instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemHoe) return true; break;
            case "sword": if (legacy instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemSword) return true; break;
            case "shears": if (legacy instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemShears) return true; break;
            default: break;
        }
        try {
            var classes = legacy.getToolClasses(legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$wrap(stack));
            return classes != null && classes.contains(toolClass);
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        return ItemCallbacks.remainder(legacy, stack);
    }

    @Override
    public boolean hasCraftingRemainingItem(ItemStack stack) {
        return ItemCallbacks.hasRemainder(legacy, stack);
    }

    @Override
    public int getBurnTime(ItemStack stack, RecipeType<?> recipeType) {
        int t = ItemCallbacks.burnTime(stack);
        return t > 0 ? t : super.getBurnTime(stack, recipeType);
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        return ItemCallbacks.entityItemUpdate(legacy, entity);
    }

    @Override
    public int getEnchantmentValue(ItemStack stack) {
        return ItemCallbacks.enchantability(legacy, stack);
    }

    /** The anvil repairs a legacy tool or armor piece with what its {@code getIsRepairable} accepts (its material's ingot, Thaumium for Thaumcraft's tools). */
    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repairCandidate) {
        return ItemCallbacks.repairable(legacy, stack, repairCandidate);
    }

    @Override
    public boolean onLeftClickEntity(ItemStack stack, Player player, Entity target) {
        return ItemCallbacks.leftClickEntity(legacy, stack, player, target);
    }

    @Override
    public boolean onEntitySwing(ItemStack stack, net.minecraft.world.entity.LivingEntity entity, net.minecraft.world.InteractionHand hand) {
        return ItemCallbacks.entitySwing(legacy, stack, entity);
    }

    @Override
    public Object legacyItem() {
        return legacy;
    }

    @Override
    public int legacyMeta() {
        return meta;
    }

    /** Legacy armor is worn in the slot its armorType names. */
    @Override
    public net.minecraft.world.entity.EquipmentSlot getEquipmentSlot(ItemStack stack) {
        if (legacy instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemArmor armor && armor.armorType >= 0 && armor.armorType < 4) {
            return ARMOR_SLOTS[armor.armorType];
        }
        return null;
    }

    private static final net.minecraft.world.entity.EquipmentSlot[] ARMOR_SLOTS = {
            net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
            net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};

    /** Forge: the item may refuse to be thrown with the drop key, or do something of its own then (a gem that turns into a portal). */
    @Override
    public boolean onDroppedByPlayer(net.minecraft.world.item.ItemStack stack, net.minecraft.world.entity.player.Player player) {
        // the old client only sent the drop request; the item was asked on the server
        if (player.level().isClientSide()) return true;
        try {
            return legacy.onDroppedByPlayer(legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$wrap(stack),
                    (legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer) org.kylepitcock.legacyconnector.v1_7_10.bridge.EntityBridge.wrap(player));
        } catch (RuntimeException | LinkageError e) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Items").warn("onDroppedByPlayer of {} failed: {}", legacy.getClass().getName(), e.toString());
            return true;
        }
    }
}
