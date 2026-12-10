package org.kylepitcock.legacyconnector.v1_7_10.adapter;

import org.kylepitcock.legacyconnector.core.degraded.LegacyCall;
import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase;
import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.world.World;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.BlockBridge;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.EntityBridge;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.FuelBridge;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.LegacyText;

/**
 * Item behaviour shared by {@link LegacyItemAdapter} and {@link LegacyBlockItemAdapter}: each modern callback is
 * translated into the 1.7.10 one, with a live legacy view of the stack so legacy mutations
 * ({@code stack.stackSize--}) land on the real modern stack.
 */
public final class ItemCallbacks {
    private ItemCallbacks() {}

    private static EntityPlayer player(Player p) {
        return p == null ? null : (EntityPlayer) EntityBridge.wrap(p);
    }

    static InteractionResultHolder<net.minecraft.world.item.ItemStack> use(Item legacy, Level level, Player player, InteractionHand hand) {
        net.minecraft.world.item.ItemStack modern = player.getItemInHand(hand);
        ItemStack view = ItemStack.mcc$wrap(modern);
        if (view == null) return InteractionResultHolder.pass(modern);
        if (level.isClientSide && org.kylepitcock.legacyconnector.v1_6_4.bridge.Mc125Host.singleWorld(legacy)) return InteractionResultHolder.pass(modern);
        int before = modern.getCount();
        ItemStack result = legacy.onItemRightClick(view, World.mcc$wrap(level), player(player));
        net.minecraft.world.item.ItemStack out = result == null ? net.minecraft.world.item.ItemStack.EMPTY : result.mcc$modern();
        if (player.isUsingItem()) return InteractionResultHolder.consume(out);
        if (out != modern || out.getCount() != before) return InteractionResultHolder.sidedSuccess(out, level.isClientSide);
        return InteractionResultHolder.pass(out);
    }

    static InteractionResult useOn(Item legacy, UseOnContext ctx, boolean first) {
        ItemStack view = ItemStack.mcc$wrap(ctx.getItemInHand());
        if (view == null) return InteractionResult.PASS;
        // Minecraft 1.2.5 single player had one world: the item's code runs once (on the server), not a second time on the client world
        if (ctx.getLevel().isClientSide && org.kylepitcock.legacyconnector.v1_6_4.bridge.Mc125Host.singleWorld(legacy)) return InteractionResult.PASS;
        BlockPos pos = ctx.getClickedPos();
        Vec3 h = ctx.getClickLocation();
        World world = World.mcc$wrap(ctx.getLevel());
        float hx = (float) (h.x - pos.getX()), hy = (float) (h.y - pos.getY()), hz = (float) (h.z - pos.getZ());
        int side = ctx.getClickedFace().get3DDataValue();
        boolean done = first
                ? legacy.onItemUseFirst(view, player(ctx.getPlayer()), world, pos.getX(), pos.getY(), pos.getZ(), side, hx, hy, hz)
                : legacy.onItemUse(view, player(ctx.getPlayer()), world, pos.getX(), pos.getY(), pos.getZ(), side, hx, hy, hz);
        return done ? InteractionResult.sidedSuccess(ctx.getLevel().isClientSide) : InteractionResult.PASS;
    }

    /**
     * Forge's {@code doesSneakBypassUse(world, x, y, z, player)} (1.5+) and 1.4.7's {@code shouldPassSneakingClickToBlock(world, x, y, z)}: a sneaking
     * click normally skips the block's activation; an item returning true here lets the block still handle it (Thermal Expansion's Crescent Hammer
     * picks a machine up by a sneaking click, which is the machine's own onBlockActivated).
     */
    static boolean sneakBypass(Item legacy, net.minecraft.world.level.LevelReader level, BlockPos pos, Player player) {
        if (!(level instanceof Level real)) return false;
        try {
            World world = World.mcc$wrap(real);
            return legacy.doesSneakBypassUse(world, pos.getX(), pos.getY(), pos.getZ(), player(player))
                    || legacy.shouldPassSneakingClickToBlock(world, pos.getX(), pos.getY(), pos.getZ());
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    static net.minecraft.world.item.ItemStack finishUsing(Item legacy, net.minecraft.world.item.ItemStack stack, Level level, LivingEntity entity) {
        if (!(entity instanceof Player p)) return stack;
        ItemStack result = legacy.onEaten(ItemStack.mcc$wrap(stack), World.mcc$wrap(level), player(p));
        return result == null ? net.minecraft.world.item.ItemStack.EMPTY : result.mcc$modern();
    }

    static int useDuration(Item legacy, net.minecraft.world.item.ItemStack stack) {
        ItemStack view = ItemStack.mcc$wrap(stack);
        return view == null ? 0 : legacy.getMaxItemUseDuration(view);
    }

    static UseAnim useAnimation(Item legacy, net.minecraft.world.item.ItemStack stack) {
        ItemStack view = ItemStack.mcc$wrap(stack);
        return view == null ? UseAnim.NONE : legacy.getItemUseAction(view).mcc$modern();
    }

    static void releaseUsing(Item legacy, net.minecraft.world.item.ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (entity instanceof Player p) legacy.onPlayerStoppedUsing(ItemStack.mcc$wrap(stack), World.mcc$wrap(level), player(p), timeLeft);
    }

    /** Every tick the item is held in use (wands charging, bows drawing): the legacy {@code onUsingTick} with the remaining duration. */
    static void useTick(Item legacy, net.minecraft.world.item.ItemStack stack, Level level, LivingEntity entity, int remaining) {
        if (entity instanceof Player p) legacy.onUsingTick(ItemStack.mcc$wrap(stack), player(p), remaining);
    }

    static void inventoryTick(Item legacy, net.minecraft.world.item.ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        ItemStack view = ItemStack.mcc$wrap(stack);
        if (view != null) legacy.onUpdate(view, World.mcc$wrap(level), EntityBridge.wrap(entity), slot, selected);
    }

    static boolean hurtEnemy(Item legacy, net.minecraft.world.item.ItemStack stack, LivingEntity target, LivingEntity attacker) {
        return legacy.hitEntity(ItemStack.mcc$wrap(stack), (EntityLivingBase) EntityBridge.wrap(target), (EntityLivingBase) EntityBridge.wrap(attacker));
    }

    /** Which legacy per-target damage method a mod's item class overrides: 0 none, 1 the 1.4.7/1.5.2 int form, 2 Forge 1.6.4's float form. */
    private static final ClassValue<Integer> DAMAGE_OVERRIDE = new ClassValue<>() {
        @Override
        protected Integer computeValue(Class<?> type) {
            for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
                if (c.getName().startsWith("legacyconnector.")) return 0; // shim classes are not mod overrides
                try {
                    if (c.getDeclaredMethod("getDamageVsEntity", legacyconnector.v1_7_10.net.minecraft.entity.Entity.class).getReturnType() == int.class) return 1;
                } catch (NoSuchMethodException | LinkageError ignored) {
                    // the other form, then the superclass
                }
                try {
                    if (c.getDeclaredMethod("getDamageVsEntity", legacyconnector.v1_7_10.net.minecraft.entity.Entity.class, ItemStack.class).getReturnType() == float.class) return 2;
                } catch (NoSuchMethodException | LinkageError ignored) {
                    // look further up
                }
            }
            return 0;
        }
    };

    private static final java.util.Set<Class<?>> DAMAGE_FAILED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /**
     * Melee damage the legacy item decides per hit, on top of the attack damage fixed at registration: 1.5.2 asked
     * {@code item.getDamageVsEntity(target)} on every attack (Forge 1.6.4 tools and swords {@code getDamageVsEntity(target, stack)}), and
     * mods answer by target or by a mode they switch at run time (a weapon that "slays everything" in one mode). The registered
     * modifier was that method's answer at registration, so the bonus is the difference to the answer now.
     */
    static float attackDamageBonus(Item legacy, Entity target, net.minecraft.world.damagesource.DamageSource source) {
        int form = DAMAGE_OVERRIDE.get(legacy.getClass());
        if (form == 0) return 0.0F;
        try {
            var legacyTarget = EntityBridge.wrap(target);
            float now;
            if (form == 1) {
                now = legacy.getDamageVsEntity(legacyTarget);
            } else {
                net.minecraft.world.item.ItemStack weapon = source == null ? null : source.getWeaponItem();
                ItemStack view = weapon == null || weapon.isEmpty() ? null : ItemStack.mcc$wrap(weapon);
                if (legacy instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemSword sword) now = sword.getDamageVsEntity(legacyTarget, view);
                else if (legacy instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemTool tool) now = tool.getDamageVsEntity(legacyTarget, view);
                else return 0.0F;
            }
            return now - registeredAttackDamage(source);
        } catch (RuntimeException | LinkageError e) {
            if (DAMAGE_FAILED.add(legacy.getClass())) {
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/Items").warn("{}.getDamageVsEntity failed; its registered damage is used: {}", legacy.getClass().getName(), e.toString());
            }
            return 0.0F;
        }
    }

    /** The attack damage modifier the weapon was registered with (ItemBridge: the legacy damage at registration), 0 without one. */
    private static float registeredAttackDamage(net.minecraft.world.damagesource.DamageSource source) {
        net.minecraft.world.item.ItemStack weapon = source == null ? null : source.getWeaponItem();
        if (weapon == null || weapon.isEmpty()) return 0.0F;
        double sum = 0;
        for (var entry : weapon.getOrDefault(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS,
                net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY).modifiers()) {
            if (entry.attribute().is(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)
                    && entry.modifier().id().equals(net.minecraft.world.item.Item.BASE_ATTACK_DAMAGE_ID)
                    && entry.modifier().operation() == net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE) {
                sum += entry.modifier().amount();
            }
        }
        return (float) sum;
    }

    static boolean mineBlock(Item legacy, net.minecraft.world.item.ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miner) {
        return legacy.onBlockDestroyed(ItemStack.mcc$wrap(stack), World.mcc$wrap(level), BlockBridge.legacyBlock(state), pos.getX(), pos.getY(), pos.getZ(),
                (EntityLivingBase) EntityBridge.wrap(miner));
    }

    static InteractionResult interactLiving(Item legacy, net.minecraft.world.item.ItemStack stack, Player player, LivingEntity target) {
        return legacy.itemInteractionForEntity(ItemStack.mcc$wrap(stack), player(player), (EntityLivingBase) EntityBridge.wrap(target))
                ? InteractionResult.sidedSuccess(player.level().isClientSide) : InteractionResult.PASS;
    }

    private static final java.util.Set<String> NAME_FAILED = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final java.util.concurrent.atomic.AtomicInteger TOOLTIP_FAILURES = new java.util.concurrent.atomic.AtomicInteger();

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void tooltip(Item legacy, net.minecraft.world.item.ItemStack stack, List<Component> out, TooltipFlag flag) {
        ItemStack view = ItemStack.mcc$wrap(stack);
        if (view == null) return;
        // 1.7's getTooltip put the name line first, and mods insert at index 1 (below the name): the list starts with it here too
        List lines = new ArrayList();
        String name = new String(out.isEmpty() ? stack.getHoverName().getString() : out.get(0).getString());
        lines.add(name);
        try {
            legacy.addInformation(view, ClientPlayer.get(), lines, flag.isAdvanced());
        } catch (RuntimeException | LinkageError e) {
            // The creative search builds every tooltip before a world (and a player) exists, and mods dereference
            // both; a broken tooltip must never take the game down.
            if (TOOLTIP_FAILURES.incrementAndGet() <= 5) {
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/Items").warn("Tooltip of {} failed: {}", legacy, e.toString());
            }
        }
        // 1.7.10's getItemToolTip drew every line below the name in grey (a formatting code in the line still wins)
        for (Object o : lines) if (o != name) out.add(LegacyText.literal(String.valueOf(o)).copy().withStyle(net.minecraft.ChatFormatting.GRAY));
    }

    /**
     * 1.7.10's ItemRenderer lowered and raised the held item when the slot or the item changed, or its damage; a new stack of the same item
     * and damage (NBT written every tick: IC2's active nano saber, energy tools) just replaced the rendered one.
     */
    static boolean reequip(net.minecraft.world.item.ItemStack oldStack, net.minecraft.world.item.ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem() || oldStack.getDamageValue() != newStack.getDamageValue();
    }

    /** The legacy {@code display.Name} in a stack's NBT, or null. */
    public static String mcc$legacyDisplayName(net.minecraft.world.item.ItemStack stack) {
        return legacyDisplayName(stack);
    }

    static String legacyDisplayName(net.minecraft.world.item.ItemStack stack) {
        var data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (data == null) return null;
        var tag = data.getUnsafe();
        if (!tag.contains("display", 10)) return null;
        var display = tag.getCompound("display");
        return display.contains("Name", 8) ? display.getString("Name") : null;
    }

    /** The name in the colour of the item's own {@code getRarity} (IC2's blue teleporter, yellow rotary macerator); white keeps the modern style. */
    static Component rarityName(Item legacy, net.minecraft.world.item.ItemStack stack, Component name, boolean customRarity) {
        if (!customRarity) return name;
        try {
            ItemStack view = ItemStack.mcc$wrap(stack);
            var rarity = view == null ? null : legacy.getRarity(view);
            if (rarity == null || rarity == legacyconnector.v1_7_10.net.minecraft.item.EnumRarity.common) return name;
            return name.copy().withStyle(rarity.mcc$modern().color());
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("getRarity", legacy, e, null);
            return name;
        }
    }

    static Component name(Item legacy, net.minecraft.world.item.ItemStack stack, boolean customName) {
        ItemStack view = ItemStack.mcc$wrap(stack);
        if (view == null) return Component.empty();
        try {
            // 1.7.10's ItemStack.getDisplayName read the stack's own display.Name first; legacy code writes it into the NBT
            // (TConstruct names its tools there), which lives in custom_data rather than the modern custom name
            String named = legacyDisplayName(stack);
            if (named != null) return LegacyText.literal(named);
            // DragonAPI font keys in the name (ChromatiCraft's undiscovered crystal colours) are dropped: see LegacyText
            if (customName) return LegacyText.literal(legacy.getItemStackDisplayName(view));
            // 1.7.10's getItemStackDisplayName translates getUnlocalizedNameInefficiently(stack) + ".name": mods put their lang prefix
            // there (Botania's ItemMod and ItemBlockMod add "botania:"), so 618 of its 779 items showed raw keys
            String base = legacy.getUnlocalizedNameInefficiently(view);
            String key = (base == null || base.isEmpty() ? legacy.getUnlocalizedName(view) : base) + ".name";
            // A key no lang file serves may still be one the legacy translator knows: code-registered (LanguageRegistry) or a
            // renamed vanilla key ("tile.stone.name" of a mod item named like a vanilla one)
            if (net.minecraft.locale.Language.getInstance().has(key)) return Component.translatable(key);
            return Component.translatableWithFallback(key, legacyconnector.v1_7_10.net.minecraft.util.StatCollector.translateToLocal(key));
        } catch (RuntimeException | LinkageError e) {
            // Names are built for every item at once (the creative search), and a mod's name can depend on another mod that
            // failed to load (BuildCraft facades of MCFrames frames): a broken name must never take the game down.
            // once per item class (a first handful of unrelated failures must not hide a whole mod's items), plus the first few of any
            if (NAME_FAILED.add(legacy.getClass().getName()) || TOOLTIP_FAILURES.incrementAndGet() <= 5) {
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/Items").warn("Name of {} ({}) failed: {}", legacy, legacy.getClass().getName(), e.toString(), e);
            }
            // A name that depends on stack data the stack lacks (an item whose name reads its NBT, shown without it) still has the
            // item's own name: the stack-less key, as 1.4.7's getItemName() gave.
            try {
                String key = legacy.getUnlocalizedName() + ".name";
                if (net.minecraft.locale.Language.getInstance().has(key)) return Component.translatable(key);
                String translated = legacyconnector.v1_7_10.net.minecraft.util.StatCollector.translateToLocal(key);
                if (translated != null && !translated.equals(key)) return LegacyText.literal(translated);
            } catch (RuntimeException | LinkageError ignored) {
                // falls through to the registry name
            }
            return Component.literal(String.valueOf(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem())));
        }
    }

    static float destroySpeed(Item legacy, net.minecraft.world.item.ItemStack stack, BlockState state) {
        ItemStack view = ItemStack.mcc$wrap(stack);
        if (view == null) return 1.0F;
        return legacy.getDigSpeed(view, BlockBridge.legacyBlock(state), BlockBridge.legacyMeta(state));
    }

    static boolean correctTool(Item legacy, net.minecraft.world.item.ItemStack stack, BlockState state) {
        ItemStack view = ItemStack.mcc$wrap(stack);
        if (view == null) return false;
        var block = BlockBridge.legacyBlock(state);
        if (legacy.canHarvestBlock(block, view)) return true;
        // Forge's tool classes: a block whose metadata names a tool class (setBlockHarvestLevel(block, meta, "scoop", 0)) is harvested by an item that has
        // the class at that level (setToolClass(item, "scoop", 3)); a custom class has no modern tool tag, so Forestry's scoop broke hives and dropped nothing (#382)
        if (block != null) {
            int meta = BlockBridge.legacyMeta(state);
            String toolClass = block.getHarvestTool(meta);
            int need = block.getHarvestLevel(meta);
            return toolClass != null && need >= 0 && legacy.getHarvestLevel(view, toolClass) >= need;
        }
        return false;
    }

    static net.minecraft.world.item.ItemStack remainder(Item legacy, net.minecraft.world.item.ItemStack stack) {
        ItemStack view = ItemStack.mcc$wrap(stack);
        ItemStack r = view == null ? null : legacy.getContainerItem(view);
        return r == null ? net.minecraft.world.item.ItemStack.EMPTY : r.mcc$modern().copy();
    }

    static boolean hasRemainder(Item legacy, net.minecraft.world.item.ItemStack stack) {
        ItemStack view = ItemStack.mcc$wrap(stack);
        return view != null && legacy.hasContainerItem(view);
    }

    static int burnTime(net.minecraft.world.item.ItemStack stack) {
        return FuelBridge.burnTime(ItemStack.mcc$wrap(stack));
    }

    static boolean entityItemUpdate(Item legacy, net.minecraft.world.entity.item.ItemEntity entity) {
        return legacy.onEntityItemUpdate((legacyconnector.v1_7_10.net.minecraft.entity.item.EntityItem) EntityBridge.wrap(entity));
    }

    public static boolean blockStartBreak(Item legacy, net.minecraft.world.item.ItemStack stack, BlockPos pos, Player player) {
        try {
            return legacy.onBlockStartBreak(ItemStack.mcc$wrap(stack), pos.getX(), pos.getY(), pos.getZ(), player(player));
        } catch (RuntimeException | LinkageError e) {
            if (TOOLTIP_FAILURES.incrementAndGet() <= 5) {
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/Items").warn("onBlockStartBreak of {} failed", legacy.getClass().getName(), e);
            }
            return false;
        }
    }

    static int enchantability(Item legacy, net.minecraft.world.item.ItemStack stack) {
        try {
            return legacy.getItemEnchantability(ItemStack.mcc$wrap(stack));
        } catch (RuntimeException | LinkageError e) {
            return 0;
        }
    }

    static boolean repairable(Item legacy, net.minecraft.world.item.ItemStack stack, net.minecraft.world.item.ItemStack material) {
        if (material.isEmpty()) return false;
        try {
            return legacy.getIsRepairable(ItemStack.mcc$wrap(stack), ItemStack.mcc$wrap(material));
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    static boolean leftClickEntity(Item legacy, net.minecraft.world.item.ItemStack stack, Player player, Entity target) {
        return legacy.onLeftClickEntity(ItemStack.mcc$wrap(stack), player(player), EntityBridge.wrap(target));
    }

    /** Forge's {@code Item.onEntitySwing(entity, stack)}: called when a living entity swings the item (left click in the air, attack, block hit); true cancels the swing. */
    static boolean entitySwing(Item legacy, net.minecraft.world.item.ItemStack stack, net.minecraft.world.entity.LivingEntity entity) {
        if (EntityBridge.wrap(entity) instanceof legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase living) {
            return legacy.onEntitySwing(living, ItemStack.mcc$wrap(stack));
        }
        return false;
    }

    /** The client player, if on the client; legacy tooltips take the viewing player. */
    static final class ClientPlayer {
        static EntityPlayer get() {
            return EntityBridge.clientPlayer();
        }
    }
}
