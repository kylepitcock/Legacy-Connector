package org.kylepitcock.legacyconnector.v1_12_2.adapter;

import legacyconnector.v1_12_2.net.minecraft.item.Item;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** The modern item for one metadata variant of a 1.12.2 item. */
public class Legacy1122Item extends net.minecraft.world.item.Item {
    private final Item legacy;
    private final int meta;

    public Legacy1122Item(Item legacy, int meta, Properties properties) {
        super(properties);
        this.legacy = legacy;
        this.meta = meta;
    }

    public Item legacy() {
        return legacy;
    }

    public int meta() {
        return meta;
    }

    @Override
    public String getDescriptionId() {
        return legacy.getUnlocalizedName() + ".name";
    }

    @Override
    public Component getName(ItemStack stack) {
        Component name = ItemNames1122.name(legacy, stack, meta);
        return name != null ? name : super.getName(stack);
    }

    @Override
    public net.minecraft.world.food.FoodProperties getFoodProperties(ItemStack stack, net.minecraft.world.entity.LivingEntity entity) {
        return LegacyFood1122.properties(legacy, stack);
    }

    @Override
    public net.minecraft.world.InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context) {
        return cb().use ? cb().use(context) : super.useOn(context);
    }

    // ------------------------------------------------------------------ hooks the legacy item overrides (see ItemCallbacks1122)

    private ItemCallbacks1122 callbacks;

    private ItemCallbacks1122 cb() {
        var c = callbacks;
        if (c == null) callbacks = c = new ItemCallbacks1122(legacy);
        return c;
    }

    @Override
    public net.minecraft.world.InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player,
            net.minecraft.world.InteractionHand hand) {
        return cb().rightClick ? cb().rightClick(level, player, hand) : super.use(level, player, hand);
    }

    @Override
    public net.minecraft.world.InteractionResult onItemUseFirst(ItemStack stack, net.minecraft.world.item.context.UseOnContext context) {
        return cb().useFirst ? cb().useFirst(context) : super.onItemUseFirst(stack, context);
    }

    @Override
    public void inventoryTick(ItemStack stack, net.minecraft.world.level.Level level, net.minecraft.world.entity.Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (cb().update) cb().update(stack, level, entity, slot, selected);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, net.minecraft.world.level.Level level, net.minecraft.world.entity.LivingEntity entity) {
        if (cb().useFinish) return cb().useFinish(stack, level, entity);
        ItemStack eaten = cb().foodEaten ? stack.copy() : null;
        ItemStack out = super.finishUsingItem(stack, level, entity);
        if (eaten != null) cb().foodEaten(eaten, level, entity);
        return out;
    }

    @Override
    public void releaseUsing(ItemStack stack, net.minecraft.world.level.Level level, net.minecraft.world.entity.LivingEntity entity, int timeLeft) {
        if (cb().stoppedUsing) cb().stoppedUsing(stack, level, entity, timeLeft);
        else super.releaseUsing(stack, level, entity, timeLeft);
    }

    @Override
    public void onUseTick(net.minecraft.world.level.Level level, net.minecraft.world.entity.LivingEntity entity, ItemStack stack, int remaining) {
        if (cb().usingTick) cb().usingTick(stack, entity, remaining);
        else super.onUseTick(level, entity, stack, remaining);
    }

    @Override
    public int getUseDuration(ItemStack stack, net.minecraft.world.entity.LivingEntity entity) {
        int modern = super.getUseDuration(stack, entity);
        return cb().useDuration ? cb().useDuration(stack, modern) : modern;
    }

    @Override
    public net.minecraft.world.item.UseAnim getUseAnimation(ItemStack stack) {
        var modern = super.getUseAnimation(stack);
        return cb().useAction ? cb().useAction(stack, modern) : modern;
    }

    /**
     * Shields: 1.12 blocked while an item with the BLOCK use action was raised (Forge's isShield for the shield item); the modern game asks
     * for the shield-block ability, so legacy shields block and wear like vanilla's.
     */
    @Override
    public boolean canPerformAction(ItemStack stack, net.neoforged.neoforge.common.ItemAbility itemAbility) {
        if (itemAbility == net.neoforged.neoforge.common.ItemAbilities.SHIELD_BLOCK) {
            try {
                var view = org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122.fromModern(stack);
                if (legacy.isShield(view, null) || legacy.getItemUseAction(view) == legacyconnector.v1_12_2.net.minecraft.item.EnumAction.BLOCK) return true;
            } catch (RuntimeException | LinkageError e) {
                // not a shield
            }
        }
        // fishing rods: the modern hook keeps fishing while its owner holds an item that can cast
        if (itemAbility == net.neoforged.neoforge.common.ItemAbilities.FISHING_ROD_CAST && legacy instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemFishingRod) {
            return true;
        }
        // legacy tools as modern tools: the shim's tool classes or a declared Forge tool class answer the matching abilities
        String toolClass = toolClassOf(itemAbility);
        if (toolClass != null && hasToolClass(toolClass, stack)) return true;
        return super.canPerformAction(stack, itemAbility);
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
            case "pickaxe": if (legacy instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemPickaxe) return true; break;
            case "axe": if (legacy instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemAxe) return true; break;
            case "shovel": if (legacy instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemSpade) return true; break;
            case "hoe": if (legacy instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemHoe) return true; break;
            case "sword": if (legacy instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemSword) return true; break;
            case "shears": if (legacy instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemShears) return true; break;
            default: break;
        }
        try {
            var classes = legacy.getToolClasses(org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122.fromModern(stack));
            return classes != null && classes.contains(toolClass);
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    /**
     * The armor slot of the item: Forge's getEquipmentSlot(stack), else an ItemArmor's armorType. The modern game puts only items that
     * name their slot into armor slots (by hand, dispenser or /item), so legacy chestplates, leggings and boots could not be worn.
     */
    @Override
    public net.minecraft.world.entity.EquipmentSlot getEquipmentSlot(ItemStack stack) {
        try {
            var view = org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122.fromModern(stack);
            var slot = legacy.getEquipmentSlot(view);
            if (slot == null && legacy instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemArmor armor) slot = armor.armorType;
            if (slot != null) {
                return switch (slot) {
                    case MAINHAND -> net.minecraft.world.entity.EquipmentSlot.MAINHAND;
                    case OFFHAND -> net.minecraft.world.entity.EquipmentSlot.OFFHAND;
                    case FEET -> net.minecraft.world.entity.EquipmentSlot.FEET;
                    case LEGS -> net.minecraft.world.entity.EquipmentSlot.LEGS;
                    case CHEST -> net.minecraft.world.entity.EquipmentSlot.CHEST;
                    case HEAD -> net.minecraft.world.entity.EquipmentSlot.HEAD;
                };
            }
        } catch (RuntimeException | LinkageError e) {
            // no slot of its own
        }
        return super.getEquipmentSlot(stack);
    }

    /**
     * The item's attribute modifiers per slot (armor points and toughness of armor, attack damage and speed of weapons, mods' own
     * modifiers) from the legacy getAttributeModifiers(slot, stack). Without this every legacy armor gave 0 armor and every weapon
     * hit like a fist.
     */
    @Override
    public net.minecraft.world.item.component.ItemAttributeModifiers getDefaultAttributeModifiers(ItemStack stack) {
        net.minecraft.world.item.component.ItemAttributeModifiers base = super.getDefaultAttributeModifiers(stack);
        try {
            var view = org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122.fromModern(stack);
            var builder = net.minecraft.world.item.component.ItemAttributeModifiers.builder();
            boolean any = false;
            for (var slot : legacyconnector.v1_12_2.net.minecraft.inventory.EntityEquipmentSlot.values()) {
                var map = legacy.getAttributeModifiers(slot, view);
                if (map == null || map.isEmpty()) continue;
                var group = switch (slot) {
                    case MAINHAND -> net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND;
                    case OFFHAND -> net.minecraft.world.entity.EquipmentSlotGroup.OFFHAND;
                    case FEET -> net.minecraft.world.entity.EquipmentSlotGroup.FEET;
                    case LEGS -> net.minecraft.world.entity.EquipmentSlotGroup.LEGS;
                    case CHEST -> net.minecraft.world.entity.EquipmentSlotGroup.CHEST;
                    case HEAD -> net.minecraft.world.entity.EquipmentSlotGroup.HEAD;
                };
                for (var e : map.entries()) {
                    var attribute = legacyconnector.v1_12_2.net.minecraft.entity.ai.attributes.IAttribute.mcc$modernByName(e.getKey());
                    if (attribute == null || e.getValue() == null) continue;
                    var modifier = e.getValue().mcc$modern();
                    // per slot: one modifier id may be used in several slots (armor uses one UUID per slot, swords one for the hand)
                    // the legacy weapon UUIDs are the player's base attack damage / speed modifiers: use the ids the tooltip
                    // recognises, so it shows "base + modifier" (1.6 attack speed, not -2.4) like the legacy one did
                    String raw = modifier.id().getPath();
                    net.minecraft.resources.ResourceLocation modId = raw.endsWith("cb3f55d3-645c-4f38-a497-9c13a33db5cf") ? BASE_ATTACK_DAMAGE_ID
                            : raw.endsWith("fa233e1c-4180-4865-b01b-bcce9785aca3") ? BASE_ATTACK_SPEED_ID
                            : modifier.id().withSuffix("/" + slot.getName());
                    modifier = new net.minecraft.world.entity.ai.attributes.AttributeModifier(modId, modifier.amount(), modifier.operation());
                    builder.add(attribute, modifier, group);
                    any = true;
                }
            }
            return any ? builder.build() : base;
        } catch (RuntimeException | LinkageError e) {
            return base;
        }
    }

    /** The enchanting table's enchantability: the legacy getItemEnchantability (tool and armor materials, mods' overrides), 0 without it. */
    @Override
    public int getEnchantmentValue(ItemStack stack) {
        try {
            return Math.max(0, legacy.getItemEnchantability(org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122.fromModern(stack)));
        } catch (RuntimeException | LinkageError e) {
            return super.getEnchantmentValue(stack);
        }
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, net.minecraft.world.entity.LivingEntity target, net.minecraft.world.entity.LivingEntity attacker) {
        return cb().hit ? cb().hit(stack, target, attacker) : super.hurtEnemy(stack, target, attacker);
    }

    /** Forge's Item.onBlockStartBreak (NeoForge has no such hook; EventBridge1122 calls it from the break event): true cancels the break. */
    public boolean mcc$blockStartBreak(ItemStack stack, net.minecraft.core.BlockPos pos, net.minecraft.world.entity.player.Player player) {
        return cb().startBreak && cb().blockStartBreak(stack, pos, player);
    }

    /** Forge's Item.onEntitySwing: NeoForge's swing hook calls it with the swinging entity; true cancels the swing. */
    @Override
    public boolean onEntitySwing(ItemStack stack, net.minecraft.world.entity.LivingEntity entity, net.minecraft.world.InteractionHand hand) {
        return cb().swing && cb().entitySwing(stack, entity);
    }

    /** Forge's Item.shouldCauseReequipAnimation: whether a changed stack in hand lowers and raises the held item. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return cb().reequip ? cb().reequip(oldStack, newStack, slotChanged) : super.shouldCauseReequipAnimation(oldStack, newStack, slotChanged);
    }

    /**
     * Forge's Item.shouldCauseBlockBreakReset: whether a held stack that changed while mining starts the block over. Without it any tag change
     * did: tools that write their tag on every swing (Thermal's drill and saw mark themselves active) never broke a block.
     */
    @Override
    public boolean shouldCauseBlockBreakReset(ItemStack oldStack, ItemStack newStack) {
        return cb().breakReset ? cb().breakReset(oldStack, newStack) : super.shouldCauseBlockBreakReset(oldStack, newStack);
    }

    /** Forge's Item.canContinueUsing: whether a held stack that changed while being used goes on being used. */
    @Override
    public boolean canContinueUsing(ItemStack oldStack, ItemStack newStack) {
        return cb().continueUsing ? cb().continueUsing(oldStack, newStack) : super.canContinueUsing(oldStack, newStack);
    }

    @Override
    public boolean mineBlock(ItemStack stack, net.minecraft.world.level.Level level, net.minecraft.world.level.block.state.BlockState state,
            net.minecraft.core.BlockPos pos, net.minecraft.world.entity.LivingEntity entity) {
        return cb().destroyed ? cb().destroyed(stack, level, state, pos, entity) : super.mineBlock(stack, level, state, pos, entity);
    }

    /** Set while the legacy item answers a mining query: a mod's getDestroySpeed asking ForgeHooks.isToolEffective comes back here. */
    private static final ThreadLocal<Boolean> MINING_QUERY = new ThreadLocal<>();

    /**
     * Mining speed: the legacy getDestroySpeed of items that override it and of every legacy tool (ItemTool's Forge rules: the tool
     * classes' blocks at the material's efficiency). Legacy items have no modern Tool component, so tools mined at hand speed.
     */
    @Override
    public float getDestroySpeed(ItemStack stack, net.minecraft.world.level.block.state.BlockState state) {
        float modern = super.getDestroySpeed(stack, state);
        if (!(cb().destroySpeed || legacy instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemTool) || MINING_QUERY.get() != null) return modern;
        MINING_QUERY.set(Boolean.TRUE);
        try {
            return cb().destroySpeed(stack, state, modern);
        } finally {
            MINING_QUERY.remove();
        }
    }

    /** Drops of blocks that need the right tool (stone, ores): Forge 1.12's harvest rules on the legacy item (see ItemCallbacks1122.correctTool). */
    @Override
    public boolean isCorrectToolForDrops(ItemStack stack, net.minecraft.world.level.block.state.BlockState state) {
        if (MINING_QUERY.get() == null) {
            MINING_QUERY.set(Boolean.TRUE);
            try {
                if (cb().correctTool(stack, state)) return true;
            } finally {
                MINING_QUERY.remove();
            }
        }
        return super.isCorrectToolForDrops(stack, state);
    }

    @Override
    public net.minecraft.world.InteractionResult interactLivingEntity(ItemStack stack, net.minecraft.world.entity.player.Player player,
            net.minecraft.world.entity.LivingEntity target, net.minecraft.world.InteractionHand hand) {
        return cb().interact ? cb().interact(stack, player, target, hand) : super.interactLivingEntity(stack, player, target, hand);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        boolean modern = super.isFoil(stack);
        return cb().effect ? cb().effect(stack, modern) : modern;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        Boolean legacyBar = cb().durabilityBar ? cb().durabilityBar(stack) : null;
        return legacyBar != null ? legacyBar : super.isBarVisible(stack);
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        Integer w = cb().durability ? cb().barWidth(stack) : null;
        return w != null ? Math.max(0, Math.min(13, w)) : super.getBarWidth(stack);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        Integer c = cb().durabilityColor ? cb().barColor(stack) : null;
        return c != null ? c : super.getBarColor(stack);
    }

    /** 1.12 container items (Forge, stack-aware): the tool that loses durability, the item that is never used up, the bucket left over. */
    @Override
    public boolean hasCraftingRemainingItem(ItemStack stack) {
        return cb().hasRemainder(stack);
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        return cb().remainder(stack);
    }

    @Override
    public void onCraftedBy(ItemStack stack, net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player) {
        super.onCraftedBy(stack, level, player);
        if (cb().created) cb().created(stack, level, player);
    }

    @Override
    public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext context, java.util.List<net.minecraft.network.chat.Component> lines,
            net.minecraft.world.item.TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        if (cb().tooltip) cb().appendHoverText(stack, context, lines, flag);
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, net.minecraft.world.entity.item.ItemEntity entity) {
        return cb().entityItemUpdate ? cb().entityItemUpdate(entity) : super.onEntityItemUpdate(stack, entity);
    }

    @Override
    public boolean doesSneakBypassUse(ItemStack stack, net.minecraft.world.level.LevelReader level, net.minecraft.core.BlockPos pos,
            net.minecraft.world.entity.player.Player player) {
        return cb().sneakBypass ? cb().sneakBypass(stack, level, pos, player) : super.doesSneakBypassUse(stack, level, pos, player);
    }

    @Override
    public boolean canAttackBlock(net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos,
            net.minecraft.world.entity.player.Player player) {
        if (cb().creativeDestroy && player.isCreative() && !cb().creativeDestroy(player.getMainHandItem(), level, pos, player)) return false;
        return super.canAttackBlock(state, level, pos, player);
    }
}
