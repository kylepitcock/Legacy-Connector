package org.kylepitcock.legacyconnector.v1_12_2.adapter;

import legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState;
import legacyconnector.v1_12_2.net.minecraft.entity.EntityLivingBase;
import legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_12_2.net.minecraft.item.Item;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.util.EnumActionResult;
import legacyconnector.v1_12_2.net.minecraft.util.EnumFacing;
import legacyconnector.v1_12_2.net.minecraft.util.EnumHand;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.EntityBridge1122;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.StatesBridge1122;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.WorldBridge1122;

/**
 * The item hooks a 1.12.2 item overrides, forwarded from its modern item (plain items and block items alike). Which hooks the mod
 * overrides is looked up once per item; the others keep the modern behaviour. Stacks are passed as live views, flushed after each call.
 */
final class ItemCallbacks1122 {
    private final Item legacy;
    final boolean rightClick;
    final boolean use;
    final boolean useFirst;
    final boolean update;
    final boolean useFinish;
    final boolean foodEaten;
    final boolean stoppedUsing;
    final boolean usingTick;
    final boolean useDuration;
    final boolean useAction;
    final boolean hit;
    final boolean swing;
    final boolean reequip;
    final boolean destroyed;
    final boolean destroySpeed;
    final boolean interact;
    final boolean effect;
    final boolean durabilityBar;
    final boolean durability;
    final boolean durabilityColor;
    final boolean created;
    final boolean tooltip;
    final boolean entityItemUpdate;
    final boolean sneakBypass;
    final boolean creativeDestroy;
    final boolean startBreak;
    final boolean breakReset;
    final boolean continueUsing;
    private int failures;

    ItemCallbacks1122(Item legacy) {
        this.legacy = legacy;
        Class<?> S = ItemStack.class, W = World.class, P = EntityPlayer.class, L = EntityLivingBase.class, H = EnumHand.class, F = EnumFacing.class,
                B = BlockPos.class, f = float.class;
        rightClick = o("onItemRightClick", W, P, H);
        Class<?> T = legacyconnector.v1_12_2.net.minecraft.client.util.ITooltipFlag.class;
        tooltip = o("addInformation", S, W, java.util.List.class, T) || legacy instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemBlock ib
                && ib.getBlock() != null && Legacy1122Block.overrides(ib.getBlock(), "addInformation", S, W, java.util.List.class, T);
        use = o("onItemUse", P, W, B, H, F, f, f, f) || o("placeBlockAt", S, P, W, B, F, f, f, f, IBlockState.class);
        useFirst = o("onItemUseFirst", P, W, B, F, f, f, f, H);
        update = o("onUpdate", S, W, legacyconnector.v1_12_2.net.minecraft.entity.Entity.class, int.class, boolean.class);
        useFinish = o("onItemUseFinish", S, W, L);
        foodEaten = o("onFoodEaten", S, W, P);
        stoppedUsing = o("onPlayerStoppedUsing", S, W, L, int.class);
        usingTick = o("onUsingTick", S, L, int.class);
        useDuration = o("getMaxItemUseDuration", S);
        useAction = o("getItemUseAction", S);
        hit = o("hitEntity", S, L, L);
        swing = o("onEntitySwing", L, S);
        reequip = o("shouldCauseReequipAnimation", S, S, boolean.class);
        destroyed = o("onBlockDestroyed", S, W, IBlockState.class, B, L);
        destroySpeed = o("getDestroySpeed", S, IBlockState.class);
        interact = o("itemInteractionForEntity", S, P, L, H);
        effect = o("hasEffect", S);
        // an item with subtypes that also has a maximum damage (Galacticraft's canisters: damage = how empty) is not a modern damageable item, so
        // its modern stacks draw no bar by themselves; 1.12's defaults (damage / max damage) answer through the legacy methods
        boolean damageBar = legacy.getHasSubtypes() && legacy.getMaxDamage() > 0;
        durabilityBar = damageBar || o("showDurabilityBar", S);
        durability = damageBar || o("getDurabilityForDisplay", S);
        // 1.12 colours the bar from getDurabilityForDisplay; an item that answers that itself (charge) has no modern max damage to colour from
        durabilityColor = durabilityBar || durability || o("getRGBDurabilityForDisplay", S);
        created = o("onCreated", S, W, P);
        entityItemUpdate = o("onEntityItemUpdate", legacyconnector.v1_12_2.net.minecraft.entity.item.EntityItem.class);
        sneakBypass = o("doesSneakBypassUse", S, legacyconnector.v1_12_2.net.minecraft.world.IBlockAccess.class, B, P);
        creativeDestroy = o("canDestroyBlockInCreative", W, B, S, P) || legacy instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemSword;
        startBreak = o("onBlockStartBreak", S, B, P);
        breakReset = o("shouldCauseBlockBreakReset", S, S);
        continueUsing = o("canContinueUsing", S, S);
    }

    private boolean o(String name, Class<?>... params) {
        return Legacy1122Block.overrides(legacy, name, params);
    }

    /**
     * Forge's stack-aware container item (ForgeHooks.getContainerItem): what crafting leaves for a used-up ingredient. Works on a copy
     * of the stack, so a legacy getContainerItem that damages "its" stack (tools) or returns it as is (infinite use) cannot touch the real one.
     */
    boolean hasRemainder(net.minecraft.world.item.ItemStack stack) {
        try {
            ItemStack view = Stacks1122.fromModern(stack);
            return !view.isEmpty() && legacy.hasContainerItem(view);
        } catch (RuntimeException | LinkageError e) {
            failure("hasContainerItem", e);
            return false;
        }
    }

    net.minecraft.world.item.ItemStack remainder(net.minecraft.world.item.ItemStack stack) {
        try {
            ItemStack view = Stacks1122.fromModern(stack);
            if (view.isEmpty() || !legacy.hasContainerItem(view)) return net.minecraft.world.item.ItemStack.EMPTY;
            ItemStack out = legacy.getContainerItem(view);
            if (out == null || out.isEmpty()) return net.minecraft.world.item.ItemStack.EMPTY;
            // a damageable remainder worn past its maximum is used up (Forge's check)
            if (out.isItemStackDamageable() && out.getMetadata() > out.getMaxDamage()) return net.minecraft.world.item.ItemStack.EMPTY;
            return Stacks1122.toModern(out);
        } catch (RuntimeException | LinkageError e) {
            failure("getContainerItem", e);
            return net.minecraft.world.item.ItemStack.EMPTY;
        }
    }

    private void failure(String callback, Throwable e) {
        if (failures++ < 3) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Items").error("{} of {} threw; the call is skipped{}", callback, legacy.getClass().getName(),
                    failures == 3 ? " (further failures of this item are not logged)" : "", e);
        }
    }

    static World world(Level level) {
        return WorldBridge1122.wrap(level);
    }

    static EntityPlayer player(Player p) {
        return p != null && EntityBridge1122.wrap(p) instanceof EntityPlayer e ? e : null;
    }

    static EntityLivingBase living(LivingEntity l) {
        return l != null && EntityBridge1122.wrap(l) instanceof EntityLivingBase e ? e : null;
    }

    static EnumHand hand(InteractionHand hand) {
        return hand == InteractionHand.OFF_HAND ? EnumHand.OFF_HAND : EnumHand.MAIN_HAND;
    }

    static InteractionResult result(EnumActionResult r, Level level) {
        if (r == null) return InteractionResult.PASS;
        return switch (r) {
            case SUCCESS -> InteractionResult.sidedSuccess(level.isClientSide);
            case FAIL -> InteractionResult.FAIL;
            default -> InteractionResult.PASS;
        };
    }

    /** onItemRightClick: the result's stack goes into the hand (a view of the held stack stays the held stack). */
    InteractionResultHolder<net.minecraft.world.item.ItemStack> rightClick(Level level, Player player, InteractionHand hand) {
        net.minecraft.world.item.ItemStack held = player.getItemInHand(hand);
        EntityPlayer p = player(player);
        if (p == null) return InteractionResultHolder.pass(held);
        int countBefore = held.getCount();
        int damageBefore = held.getDamageValue();
        var snapshot = held.copy();
        try {
            var r = legacy.onItemRightClick(world(level), p, hand(hand));
            if (r == null) return InteractionResultHolder.pass(held);
            net.minecraft.world.item.ItemStack out = held;
            // the held stack handed back stays the modern stack in the hand (its changes written to it), not a converted copy of it
            if (r.getResult() instanceof ItemStack s) out = s == p.getHeldItem(hand(hand)) ? player.getItemInHand(hand) : Stacks1122.toModernLive(s);
            if (player.isCreative() && !snapshot.isEmpty()) {
                Stacks1122.flushViews();
                org.kylepitcock.legacyconnector.v1_12_2.entity.LiveStacks1122.flushAll();
                // 1.12's PlayerInteractionManager gave a creative player's stack its old size and damage back (IC2's scrap box was used up)
                if (out.isEmpty() && snapshot.getItem() != net.minecraft.world.item.Items.AIR && player.getItemInHand(hand).isEmpty()) {
                    out = snapshot;
                } else if (out.getItem() == snapshot.getItem()) {
                    if (out.getCount() < countBefore) out.setCount(countBefore);
                    if (out.isDamageableItem()) out.setDamageValue(damageBefore);
                }
            }
            // 1.12 never swung the arm for a successful right click in the air (processRightClick only reset the equip animation); a
            // modern SUCCESS swings it, and the swing called onEntitySwing: items that switch modes on a swing (Cavern's bow) switched on every shot
            return switch (r.getType()) {
                case SUCCESS -> InteractionResultHolder.consume(out);
                case FAIL -> InteractionResultHolder.fail(out);
                default -> InteractionResultHolder.pass(out);
            };
        } catch (RuntimeException | LinkageError e) {
            failure("onItemRightClick", e);
            return InteractionResultHolder.pass(held);
        } finally {
            Stacks1122.flushViews();
        }
    }

    private interface UseCall {
        EnumActionResult call(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing side, float x, float y, float z);
    }

    private InteractionResult useCall(String name, UseOnContext context, UseCall call) {
        Level level = context.getLevel();
        EntityPlayer p = player(context.getPlayer());
        if (p == null) return InteractionResult.PASS;
        var pos = context.getClickedPos();
        var hit = context.getClickLocation();
        var heldBefore = context.getPlayer().getItemInHand(context.getHand());
        int countBefore = heldBefore.getCount();
        var snapshot = heldBefore.copy();
        try {
            return result(call.call(p, world(level), BlockPos.mcc$of(pos), hand(context.getHand()), EnumFacing.mcc$of(context.getClickedFace()),
                    (float) (hit.x - pos.getX()), (float) (hit.y - pos.getY()), (float) (hit.z - pos.getZ())), level);
        } catch (RuntimeException | LinkageError e) {
            failure(name, e);
            return InteractionResult.PASS;
        } finally {
            Stacks1122.flushViews();
            // the held stack the legacy code shrank or replaced goes back to its slot now: left until the end of the tick, it was applied to
            // whatever stack the slot held by then (two placements in one tick lost the second one's held item)
            org.kylepitcock.legacyconnector.v1_12_2.entity.LiveStacks1122.flushAll();
            // 1.12's PlayerInteractionManager gave a creative player's stack its old size back after the item's onItemUse (ItemBlock shrinks it itself)
            var player = context.getPlayer();
            if (player != null && player.isCreative()) {
                var now = player.getItemInHand(context.getHand());
                if (!snapshot.isEmpty() && now.getCount() < countBefore) {
                    if (now.getItem() == snapshot.getItem()) now.setCount(countBefore);
                    else if (now.isEmpty()) player.setItemInHand(context.getHand(), snapshot);
                }
            }
        }
    }

    InteractionResult use(UseOnContext context) {
        return useCall("onItemUse", context, legacy::onItemUse);
    }

    InteractionResult useFirst(UseOnContext context) {
        return useCall("onItemUseFirst", context, (pl, w, pos, hand, side, x, y, z) -> legacy.onItemUseFirst(pl, w, pos, side, x, y, z, hand));
    }

    void update(net.minecraft.world.item.ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        try {
            legacy.onUpdate(tickView(stack, entity, slot), world(level), EntityBridge1122.wrap(entity), slot, selected);
        } catch (RuntimeException | LinkageError e) {
            failure("onUpdate", e);
        } finally {
            Stacks1122.flushViews();
        }
    }

    /**
     * The stack onUpdate gets. For a player's inventory slot it is the very object {@code player.inventory.mainInventory.get(slot)}
     * answers, because 1.12 mods compare it with the stacks they iterate ({@code if (other == stack) continue;}, {@code stack.equals(other)}):
     * with a separate view the item charged itself through the other view and the energy vanished.
     */
    private static ItemStack tickView(net.minecraft.world.item.ItemStack stack, Entity entity, int slot) {
        if (entity instanceof Player player && slot >= 0 && slot < 41 && !stack.isEmpty()) {
            var inv = player.getInventory();
            if (inv.getItem(slot) == stack) {
                ItemStack live = org.kylepitcock.legacyconnector.v1_12_2.entity.LiveStacks1122.view(player, "inv:" + slot,
                        new org.kylepitcock.legacyconnector.v1_12_2.entity.LiveStacks1122.Slot() {
                            @Override
                            public net.minecraft.world.item.ItemStack get() {
                                return inv.getItem(slot);
                            }

                            @Override
                            public void set(net.minecraft.world.item.ItemStack s) {
                                inv.setItem(slot, s);
                            }
                        });
                if (!live.isEmpty()) return live;
            }
        }
        return Stacks1122.view(stack);
    }

    net.minecraft.world.item.ItemStack useFinish(net.minecraft.world.item.ItemStack stack, Level level, LivingEntity entity) {
        try {
            ItemStack out = legacy.onItemUseFinish(Stacks1122.view(stack), world(level), living(entity));
            return out == null ? stack : Stacks1122.toModernLive(out);
        } catch (RuntimeException | LinkageError e) {
            failure("onItemUseFinish", e);
            return stack;
        } finally {
            Stacks1122.flushViews();
        }
    }

    /** ItemFood.onFoodEaten after the modern eating (hunger, saturation, effects): mods add their own effects here. */
    void foodEaten(net.minecraft.world.item.ItemStack eaten, Level level, LivingEntity entity) {
        if (!(legacy instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemFood food) || !(entity instanceof Player player)) return;
        EntityPlayer p = player(player);
        if (p == null) return;
        try {
            food.mcc$onFoodEaten(Stacks1122.fromModern(eaten), world(level), p);
        } catch (RuntimeException | LinkageError e) {
            failure("onFoodEaten", e);
        }
    }

    void stoppedUsing(net.minecraft.world.item.ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        try {
            legacy.onPlayerStoppedUsing(Stacks1122.view(stack), world(level), living(entity), timeLeft);
        } catch (RuntimeException | LinkageError e) {
            failure("onPlayerStoppedUsing", e);
        } finally {
            Stacks1122.flushViews();
        }
    }

    void usingTick(net.minecraft.world.item.ItemStack stack, LivingEntity entity, int count) {
        try {
            legacy.onUsingTick(Stacks1122.view(stack), living(entity), count);
        } catch (RuntimeException | LinkageError e) {
            failure("onUsingTick", e);
        } finally {
            Stacks1122.flushViews();
        }
    }

    int useDuration(net.minecraft.world.item.ItemStack stack, int fallback) {
        try {
            return legacy.getMaxItemUseDuration(Stacks1122.view(stack));
        } catch (RuntimeException | LinkageError e) {
            return fallback;
        }
    }

    net.minecraft.world.item.UseAnim useAction(net.minecraft.world.item.ItemStack stack, net.minecraft.world.item.UseAnim fallback) {
        try {
            var a = legacy.getItemUseAction(Stacks1122.view(stack));
            return a == null ? fallback : a.mcc$modern();
        } catch (RuntimeException | LinkageError e) {
            return fallback;
        }
    }

    /**
     * Forge's {@code Item.onBlockStartBreak(stack, pos, player)}: a player is about to break a block with the item; true cancels the break.
     * Area tools break their extra blocks here (CoFH hammers and excavators, Thermal's drill and saw).
     */
    boolean blockStartBreak(net.minecraft.world.item.ItemStack stack, net.minecraft.core.BlockPos pos, Player player) {
        EntityPlayer p = player(player);
        if (p == null) return false;
        try {
            return legacy.onBlockStartBreak(Stacks1122.view(stack), new BlockPos(pos.getX(), pos.getY(), pos.getZ()), p);
        } catch (RuntimeException | LinkageError e) {
            failure("onBlockStartBreak", e);
            return false;
        } finally {
            Stacks1122.flushViews();
        }
    }

    /** Forge's {@code Item.onEntitySwing(entity, stack)}: a living entity swings the item (left click in the air, attack); true cancels the swing. */
    boolean entitySwing(net.minecraft.world.item.ItemStack stack, LivingEntity entity) {
        try {
            return legacy.onEntitySwing(living(entity), Stacks1122.view(stack));
        } catch (RuntimeException | LinkageError e) {
            failure("onEntitySwing", e);
            return false;
        } finally {
            Stacks1122.flushViews();
        }
    }

    /** Forge's {@code Item.shouldCauseReequipAnimation(old, new, slotChanged)}: guns keeping their ammo in NBT answer false, so firing does not bob the hand. */
    boolean reequip(net.minecraft.world.item.ItemStack oldStack, net.minecraft.world.item.ItemStack newStack, boolean slotChanged) {
        try {
            return legacy.shouldCauseReequipAnimation(Stacks1122.fromModern(oldStack), Stacks1122.fromModern(newStack), slotChanged);
        } catch (RuntimeException | LinkageError e) {
            failure("shouldCauseReequipAnimation", e);
            return slotChanged || !net.minecraft.world.item.ItemStack.matches(oldStack, newStack);
        }
    }

    boolean breakReset(net.minecraft.world.item.ItemStack oldStack, net.minecraft.world.item.ItemStack newStack) {
        try {
            return legacy.shouldCauseBlockBreakReset(Stacks1122.fromModern(oldStack), Stacks1122.fromModern(newStack));
        } catch (RuntimeException | LinkageError e) {
            failure("shouldCauseBlockBreakReset", e);
            return !net.minecraft.world.item.ItemStack.isSameItemSameComponents(oldStack, newStack);
        }
    }

    boolean continueUsing(net.minecraft.world.item.ItemStack oldStack, net.minecraft.world.item.ItemStack newStack) {
        try {
            return legacy.canContinueUsing(Stacks1122.fromModern(oldStack), Stacks1122.fromModern(newStack));
        } catch (RuntimeException | LinkageError e) {
            failure("canContinueUsing", e);
            return net.minecraft.world.item.ItemStack.isSameItem(oldStack, newStack);
        }
    }

    boolean hit(net.minecraft.world.item.ItemStack stack, LivingEntity target, LivingEntity attacker) {
        try {
            return legacy.hitEntity(Stacks1122.view(stack), living(target), living(attacker));
        } catch (RuntimeException | LinkageError e) {
            failure("hitEntity", e);
            return false;
        } finally {
            Stacks1122.flushViews();
        }
    }

    boolean destroyed(net.minecraft.world.item.ItemStack stack, Level level, net.minecraft.world.level.block.state.BlockState state, net.minecraft.core.BlockPos pos,
            LivingEntity entity) {
        try {
            return legacy.onBlockDestroyed(Stacks1122.view(stack), world(level), StatesBridge1122.toLegacy(state), BlockPos.mcc$of(pos), living(entity));
        } catch (RuntimeException | LinkageError e) {
            failure("onBlockDestroyed", e);
            return false;
        } finally {
            Stacks1122.flushViews();
        }
    }

    float destroySpeed(net.minecraft.world.item.ItemStack stack, net.minecraft.world.level.block.state.BlockState state, float fallback) {
        IBlockState legacyState = StatesBridge1122.toLegacy(state);
        if (legacyState == null) return fallback;
        try {
            return legacy.getDestroySpeed(Stacks1122.view(stack), legacyState);
        } catch (RuntimeException | LinkageError e) {
            return fallback;
        }
    }

    /**
     * Whether the item harvests the block (gets its drops), as Forge 1.12's ForgeHooks.canHarvestBlock decided: the item's own
     * canHarvestBlock (vanilla pickaxes, mods' overrides), else a declared tool class that mines the block at a high enough level.
     */
    boolean correctTool(net.minecraft.world.item.ItemStack stack, net.minecraft.world.level.block.state.BlockState state) {
        IBlockState legacyState = StatesBridge1122.toLegacy(state);
        if (legacyState == null) return false;
        try {
            var view = Stacks1122.view(stack);
            return legacy.canHarvestBlock(legacyState, view)
                    || legacyconnector.v1_12_2.net.minecraft.item.ItemTool.mcc$canHarvest(legacy, view, legacyState);
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    InteractionResult interact(net.minecraft.world.item.ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        EntityPlayer p = player(player);
        EntityLivingBase t = living(target);
        if (p == null || t == null) return InteractionResult.PASS;
        try {
            return legacy.itemInteractionForEntity(Stacks1122.view(stack), p, t, hand(hand)) ? InteractionResult.sidedSuccess(player.level().isClientSide)
                    : InteractionResult.PASS;
        } catch (RuntimeException | LinkageError e) {
            failure("itemInteractionForEntity", e);
            return InteractionResult.PASS;
        } finally {
            Stacks1122.flushViews();
        }
    }

    boolean effect(net.minecraft.world.item.ItemStack stack, boolean fallback) {
        try {
            return legacy.hasEffect(Stacks1122.fromModern(stack));
        } catch (RuntimeException | LinkageError e) {
            return fallback;
        }
    }

    Boolean durabilityBar(net.minecraft.world.item.ItemStack stack) {
        try {
            return legacy.showDurabilityBar(Stacks1122.fromModern(stack));
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** The bar width (0-13) from the legacy damage fraction (1 = fully damaged). */
    Integer barWidth(net.minecraft.world.item.ItemStack stack) {
        try {
            double d = legacy.getDurabilityForDisplay(Stacks1122.fromModern(stack));
            return Math.round(13.0F - (float) d * 13.0F);
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    Integer barColor(net.minecraft.world.item.ItemStack stack) {
        try {
            return legacy.getRGBDurabilityForDisplay(Stacks1122.fromModern(stack));
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    void created(net.minecraft.world.item.ItemStack stack, Level level, Player player) {
        EntityPlayer p = player(player);
        try {
            legacy.onCreated(Stacks1122.view(stack), world(level), p);
        } catch (RuntimeException | LinkageError e) {
            failure("onCreated", e);
        } finally {
            Stacks1122.flushViews();
        }
    }

    /** The legacy tooltip lines (addInformation; a block item asks its block), added as text (section-sign formatting kept). */
    void appendHoverText(net.minecraft.world.item.ItemStack stack, net.minecraft.world.item.Item.TooltipContext context,
            java.util.List<net.minecraft.network.chat.Component> lines, net.minecraft.world.item.TooltipFlag flag) {
        try {
            // 1.12's getTooltip put the name line first, and mods insert at index 1 (below the name): the list starts with it here too
            java.util.List<String> out = new java.util.ArrayList<>();
            String name = new String(lines.isEmpty() ? stack.getHoverName().getString() : lines.get(0).getString());
            out.add(name);
            Level level = context == null ? null : context.level();
            legacy.addInformation(Stacks1122.fromModern(stack), level == null ? null : world(level), out,
                    legacyconnector.v1_12_2.net.minecraft.client.util.ITooltipFlag.mcc$of(flag != null && flag.isAdvanced()));
            // both versions' getItemToolTip drew every line below the name in grey (a formatting code in the line still wins)
            for (String s : out) if (s != null && s != name) lines.add(net.minecraft.network.chat.Component.literal(s).withStyle(net.minecraft.ChatFormatting.GRAY));
        } catch (RuntimeException | LinkageError e) {
            failure("addInformation", e);
        }
    }

    /** Forge's per-tick hook of a dropped stack's item entity: true skips the entity's own update. */
    boolean entityItemUpdate(net.minecraft.world.entity.item.ItemEntity entity) {
        try {
            return EntityBridge1122.wrap(entity) instanceof legacyconnector.v1_12_2.net.minecraft.entity.item.EntityItem e && legacy.onEntityItemUpdate(e);
        } catch (RuntimeException | LinkageError e) {
            failure("onEntityItemUpdate", e);
            return false;
        } finally {
            Stacks1122.flushViews();
        }
    }

    /** Whether a sneaking player still activates the clicked block with this item. */
    boolean sneakBypass(net.minecraft.world.item.ItemStack stack, net.minecraft.world.level.LevelReader level, net.minecraft.core.BlockPos pos, Player player) {
        try {
            return legacy.doesSneakBypassUse(Stacks1122.view(stack), WorldBridge1122.access(level), BlockPos.mcc$of(pos), player(player));
        } catch (RuntimeException | LinkageError e) {
            failure("doesSneakBypassUse", e);
            return false;
        }
    }

    /** Forge's canDestroyBlockInCreative: false keeps a creative player from breaking blocks with the item (swords). */
    boolean creativeDestroy(net.minecraft.world.item.ItemStack stack, Level level, net.minecraft.core.BlockPos pos, Player player) {
        try {
            return legacy.canDestroyBlockInCreative(world(level), BlockPos.mcc$of(pos), Stacks1122.view(stack), player(player));
        } catch (RuntimeException | LinkageError e) {
            failure("canDestroyBlockInCreative", e);
            return true;
        }
    }
}
