package org.kylepitcock.legacyconnector.v1_12_2.adapter;

import org.kylepitcock.legacyconnector.core.degraded.LegacyCall;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import legacyconnector.v1_12_2.net.minecraft.block.Block;
import legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState;
import legacyconnector.v1_12_2.net.minecraft.entity.EntityLivingBase;
import legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_12_2.net.minecraft.util.EnumFacing;
import legacyconnector.v1_12_2.net.minecraft.util.EnumHand;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.EntityBridge1122;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.StatesBridge1122;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.WorldBridge1122;

/**
 * The modern block standing for a 1.12.2 block. A 1.12 block saved its state as 4 metadata bits, so the modern block keeps exactly
 * that: one {@link #META} property, mapped to the legacy state through the block's own {@code getStateFromMeta}/{@code getMetaFromState}.
 *
 * <p>Gameplay hooks the mod's block overrides are forwarded with legacy worlds, positions, states and players (as the 1.7.10 adapter
 * does); hooks it does not override keep the modern behaviour. Translated semantics:</p>
 * <ul>
 *     <li>right click: 1.12 called {@code onBlockActivated} for each hand before the item was used; the modern {@code useItemOn} runs
 *     for each hand (also an empty one), so it is the one forwarded, and a false answer lets the item be used;</li>
 *     <li>drops: computed by the legacy code ({@code getItemDropped}, {@code quantityDropped}, {@code damageDropped}, silk touch),
 *     not by loot tables; a mod's own {@code harvestBlock} replaces the modern harvesting;</li>
 *     <li>random ticks: the legacy {@code randomTick} (an update tick by default) when the block asked for them.</li>
 * </ul>
 */
public class Legacy1122Block extends net.minecraft.world.level.block.Block implements net.minecraft.world.level.block.BonemealableBlock {
    public static final IntegerProperty META = IntegerProperty.create("meta", 0, 15);

    private final Block legacy;
    private final boolean activated;
    private final boolean clicked;
    private final boolean added;
    private final boolean broken;
    private final boolean neighbor;
    private final boolean updateTick;
    private final boolean randomTick;
    private final boolean displayTick;
    private final boolean placedBy;
    private final boolean harvested;
    private final boolean playerDestroy;
    private final boolean collision;
    private final boolean walk;
    private final boolean fallen;
    private final boolean landed;
    private final boolean underwater;
    private final boolean soundType;
    private final boolean sideRendered;
    private final boolean event;
    private final boolean harvest;
    private final boolean removed;
    private final boolean comparator;
    private final boolean pickItem;
    private final boolean collisionList;
    private final boolean pushReaction;
    private final boolean relativeHardness;
    /** The block traces rays over its collision boxes and has no bounding box of its own (1.12 stairs): those boxes are its outline. */
    private final boolean tracedBoxes;
    /**
     * The block is selected by its own collisionRayTrace, which does not trace its collision boxes (Thermal Dynamics ducts: the arms, servos and
     * filters are cuboids their tile entity hands to the ray tracer, while the bounding box is the centre): 1.12 picked what the ray tracer answers,
     * so the outline and the hit test are that, sampled, instead of the block's static bounds.
     */
    private final boolean rayTraced;
    // hooks taking an IBlockAccess
    private final boolean bounds;
    private final boolean collisionBox;
    /** The block overrides {@code isFireSource} (Forge: fire on top of it never burns out). */
    private final boolean fireSource;
    private final boolean replaceable;
    private final boolean lightValue;
    /** The block overrides getRenderType (EnumBlockRenderType.INVISIBLE: only a tile entity renderer or nothing draws it). */
    private final boolean renderType;
    private final boolean lightOpacity;
    private final boolean slipperiness;
    private final boolean dropsList;
    private final boolean harvestRule;
    /** The mod overrides dropBlockAsItemWithChance (a crop's rare extra seed is spawned there, not in getDrops). */
    private final boolean dropWithChance;
    private final boolean pickBlock;
    private final boolean explosionResistance;
    private final boolean powerSource;
    private final boolean expDrop;
    private final boolean weakPower;
    private final boolean strongPower;
    private int failures;
    /** Set while legacy code computes a shape or breaking speed: the shim's defaults ask the modern block again, which must not recurse. */
    private static final ThreadLocal<boolean[]> IN_LEGACY_SHAPE = ThreadLocal.withInitial(() -> new boolean[1]);
    private static final ThreadLocal<boolean[]> IN_LEGACY_HARDNESS = ThreadLocal.withInitial(() -> new boolean[1]);

    public Legacy1122Block(Block legacy, Properties properties) {
        super(properties);
        this.legacy = legacy;
        Class<?> W = World.class, P = legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos.class, S = IBlockState.class;
        this.activated = overrides(legacy, "onBlockActivated", W, P, S, EntityPlayer.class, EnumHand.class, EnumFacing.class, float.class, float.class, float.class);
        this.clicked = overrides(legacy, "onBlockClicked", W, P, EntityPlayer.class);
        this.added = overrides(legacy, "onBlockAdded", W, P, S);
        this.broken = overrides(legacy, "breakBlock", W, P, S);
        this.neighbor = overrides(legacy, "neighborChanged", S, W, P, Block.class, P);
        this.updateTick = overrides(legacy, "updateTick", W, P, S, Random.class);
        this.randomTick = updateTick || overrides(legacy, "randomTick", W, P, S, Random.class);
        this.displayTick = overrides(legacy, "randomDisplayTick", S, W, P, Random.class);
        this.placedBy = overrides(legacy, "onBlockPlacedBy", W, P, S, EntityLivingBase.class, legacyconnector.v1_12_2.net.minecraft.item.ItemStack.class);
        this.harvested = overrides(legacy, "onBlockHarvested", W, P, S, EntityPlayer.class);
        this.playerDestroy = overrides(legacy, "onPlayerDestroy", W, P, S);
        this.collision = overrides(legacy, "onEntityCollision", W, P, S, legacyconnector.v1_12_2.net.minecraft.entity.Entity.class);
        this.walk = overrides(legacy, "onEntityWalk", W, P, legacyconnector.v1_12_2.net.minecraft.entity.Entity.class);
        this.fallen = overrides(legacy, "onFallenUpon", W, P, legacyconnector.v1_12_2.net.minecraft.entity.Entity.class, float.class);
        this.landed = overrides(legacy, "onLanded", W, legacyconnector.v1_12_2.net.minecraft.entity.Entity.class);
        this.underwater = legacy.getMaterialLegacy() == legacyconnector.v1_12_2.net.minecraft.block.material.Material.WATER
                && !(legacy instanceof legacyconnector.v1_12_2.net.minecraftforge.fluids.IFluidBlock)
                && !(legacy instanceof legacyconnector.v1_12_2.net.minecraft.block.BlockLiquid);
        this.soundType = overrides(legacy, "getSoundType", S, W, P, legacyconnector.v1_12_2.net.minecraft.entity.Entity.class);
        this.sideRendered = overrides(legacy, "shouldSideBeRendered", S, legacyconnector.v1_12_2.net.minecraft.world.IBlockAccess.class, P, EnumFacing.class);
        this.event = overrides(legacy, "eventReceived", S, W, P, int.class, int.class);
        this.harvest = overrides(legacy, "harvestBlock", W, EntityPlayer.class, P, S, legacyconnector.v1_12_2.net.minecraft.tileentity.TileEntity.class,
                legacyconnector.v1_12_2.net.minecraft.item.ItemStack.class);
        this.removed = overrides(legacy, "removedByPlayer", S, W, P, EntityPlayer.class, boolean.class);
        this.comparator = overrides(legacy, "hasComparatorInputOverride", S);
        this.pickItem = overrides(legacy, "getItem", W, P, S);
        Class<?> BB = legacyconnector.v1_12_2.net.minecraft.util.math.AxisAlignedBB.class;
        this.collisionList = overrides(legacy, "addCollisionBoxToList", S, W, P, BB, java.util.List.class, legacyconnector.v1_12_2.net.minecraft.entity.Entity.class,
                boolean.class);
        this.pushReaction = overrides(legacy, "getPushReaction", S);
        this.relativeHardness = overrides(legacy, "getPlayerRelativeBlockHardness", S, EntityPlayer.class, W, P);
        Class<?> A = legacyconnector.v1_12_2.net.minecraft.world.IBlockAccess.class;
        this.bounds = overrides(legacy, "getBoundingBox", S, A, P);
        this.collisionBox = overrides(legacy, "getCollisionBoundingBox", S, A, P);
        this.fireSource = overrides(legacy, "isFireSource", W, P, legacyconnector.v1_12_2.net.minecraft.util.EnumFacing.class);
        Class<?> V = legacyconnector.v1_12_2.net.minecraft.util.math.Vec3d.class;
        this.tracedBoxes = collisionList && !bounds && overrides(legacy, "collisionRayTrace", S, W, P, V, V);
        this.rayTraced = !tracedBoxes && overrides(legacy, "collisionRayTrace", S, W, P, V, V);
        this.replaceable = overrides(legacy, "isReplaceable", A, P);
        this.lightValue = overrides(legacy, "getLightValue", S, A, P);
        this.renderType = overrides(legacy, "getRenderType", S);
        this.lightOpacity = overrides(legacy, "getLightOpacity", S, A, P);
        this.slipperiness = overrides(legacy, "getSlipperiness", S, A, P, legacyconnector.v1_12_2.net.minecraft.entity.Entity.class);
        this.dropWithChance = overrides(legacy, "dropBlockAsItemWithChance", W, P, S, float.class, int.class);
        this.dropsList = overrides(legacy, "getDrops", legacyconnector.v1_12_2.net.minecraft.util.NonNullList.class, A, P, S, int.class)
                || overrides(legacy, "getDrops", A, P, S, int.class);
        this.harvestRule = overrides(legacy, "canHarvestBlock", A, P, EntityPlayer.class);
        this.pickBlock = overrides(legacy, "getPickBlock", S, legacyconnector.v1_12_2.net.minecraft.util.math.RayTraceResult.class, W, P, EntityPlayer.class);
        this.powerSource = overrides(legacy, "canProvidePower", S);
        this.expDrop = overrides(legacy, "getExpDrop", S, A, P, int.class);
        this.weakPower = overrides(legacy, "getWeakPower", S, A, P, EnumFacing.class);
        this.strongPower = overrides(legacy, "getStrongPower", S, A, P, EnumFacing.class);
        this.explosionResistance = overrides(legacy, "getExplosionResistance", W, P, legacyconnector.v1_12_2.net.minecraft.entity.Entity.class,
                legacyconnector.v1_12_2.net.minecraft.world.Explosion.class);
        registerDefaultState(stateDefinition.any().setValue(META, 0));
    }

    /**
     * Whether the block's or item's class declares the method below the base class: the mod's own classes and the shim's vanilla
     * subclasses (BlockFalling, BlockRotatedPillar, ...) count; Block, Item and ItemBlock themselves do not (their defaults are what
     * the modern game already does); synthesized vanilla classes only pass calls up, so they are looked through.
     */
    public static boolean overrides(Object obj, String name, Class<?>... params) {
        return LegacyOverrideLookup1122.overrides(obj.getClass(), name, params);
    }

    private static final java.util.Map<Class<?>, Boolean> OWN_RAYS = new java.util.concurrent.ConcurrentHashMap<>();

    /** Whether the block's class answers {@code collisionRayTrace} itself (the hit then carries what the mod's ray tracer found: sub-hit indices, cuboids). */
    public static boolean mcc$tracesOwnRays(Block block) {
        if (block == null) return false;
        return OWN_RAYS.computeIfAbsent(block.getClass(), c -> overrides(block, "collisionRayTrace", IBlockState.class, World.class,
                legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos.class, legacyconnector.v1_12_2.net.minecraft.util.math.Vec3d.class,
                legacyconnector.v1_12_2.net.minecraft.util.math.Vec3d.class));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
        builder.add(META);
    }

    public Block legacy() {
        return legacy;
    }

    @Override
    public String getDescriptionId() {
        return legacy.getUnlocalizedName() + ".name";
    }

    // ------------------------------------------------------------------ helpers

    private static World world(Level level) {
        return WorldBridge1122.wrap(level);
    }

    private static legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos pos(BlockPos pos) {
        return legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos.mcc$of(pos);
    }

    private static IBlockState state(BlockState state) {
        return StatesBridge1122.toLegacy(state);
    }

    private Boolean tileHeldProperties;
    private static final ThreadLocal<boolean[]> IN_ACTUAL = ThreadLocal.withInitial(() -> new boolean[1]);

    /**
     * Whether a state property outside the metadata is kept by the block's tile entity: the block has a tile entity, answers getActualState (which
     * reads the property back from it) and has a property that changes nothing in getMetaFromState (Colored Redstone's colour). 1.12 stored such a
     * property in the chunk's state; here only the metadata is stored.
     */
    private boolean tileHeldProperties() {
        Boolean known = tileHeldProperties;
        if (known != null) return known;
        boolean result = false;
        try {
            var base = legacy.getDefaultState();
            if (legacy.hasTileEntity(base) && overrides(legacy, "getActualState", IBlockState.class, legacyconnector.v1_12_2.net.minecraft.world.IBlockAccess.class, legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos.class)) {
                int meta = legacy.getMetaFromState(base);
                for (var property : legacy.getBlockState().getProperties()) {
                    boolean any = false;
                    for (Object value : property.getAllowedValues()) {
                        @SuppressWarnings({"unchecked", "rawtypes"})
                        IBlockState changed = base.withProperty((legacyconnector.v1_12_2.net.minecraft.block.properties.IProperty) property, (Comparable) value);
                        if (legacy.getMetaFromState(changed) != meta) {
                            any = true;
                            break;
                        }
                    }
                    if (!any && property.getAllowedValues().size() > 1) {
                        result = true;
                        break;
                    }
                }
            }
        } catch (RuntimeException | LinkageError e) {
            result = false;
        }
        tileHeldProperties = result;
        return result;
    }

    /**
     * The legacy state handed to a world callback. For a block whose tile entity holds a state property (see {@link #tileHeldProperties}) it carries
     * that property: a repeater of Colored Redstone swapping to its powered block builds the new state from the one it is given, and a state
     * without the colour made a red repeater (the tile entity of the new block was created with the default colour).
     */
    private IBlockState state(BlockState state, Level level, BlockPos pos) {
        IBlockState legacyState = state(state);
        if (legacyState == null || level == null || !tileHeldProperties() || IN_ACTUAL.get()[0]) return legacyState;
        IN_ACTUAL.get()[0] = true;
        try {
            IBlockState actual = legacy.getActualState(legacyState, WorldBridge1122.access(level), pos(pos));
            return actual != null ? actual : legacyState;
        } catch (RuntimeException | LinkageError e) {
            return legacyState;
        } finally {
            IN_ACTUAL.get()[0] = false;
        }
    }

    private static EntityPlayer player(Player p) {
        return p != null && EntityBridge1122.wrap(p) instanceof EntityPlayer e ? e : null;
    }

    private static legacyconnector.v1_12_2.net.minecraft.entity.Entity entity(Entity e) {
        return EntityBridge1122.wrap(e);
    }

    /** Legacy code throwing in a world callback must not crash the server: logged a few times per block, then the call is skipped. */
    private void failure(String callback, Throwable e) {
        if (failures++ < 3) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Blocks").error("{} of {} threw; the call is skipped{}", callback, legacy.getClass().getName(),
                    failures == 3 ? " (further failures of this block are not logged)" : "", e);
        }
    }

    // ------------------------------------------------------------------ interaction

    @Override
    protected ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!activated) return super.useItemOn(stack, state, level, pos, player, hand, hit);
        EntityPlayer p = player(player);
        if (p == null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        Vec3 h = hit.getLocation();
        boolean done;
        try {
            done = legacy.onBlockActivated(world(level), pos(pos), state(state, level, pos), p, hand == InteractionHand.OFF_HAND ? EnumHand.OFF_HAND : EnumHand.MAIN_HAND,
                    EnumFacing.mcc$of(hit.getDirection()), (float) (h.x - pos.getX()), (float) (h.y - pos.getY()), (float) (h.z - pos.getZ()));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("useItemOn", legacy, e, null);
            failure("onBlockActivated", e);
            done = false;
        } finally {
            Stacks1122.flushViews();
        }
        return done ? ItemInteractionResult.sidedSuccess(level.isClientSide) : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        if (!clicked) return;
        try {
            legacy.onBlockClicked(world(level), pos(pos), player(player));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("attack", legacy, e, null);
            failure("onBlockClicked", e);
        } finally {
            Stacks1122.flushViews();
        }
    }

    // ------------------------------------------------------------------ lifecycle in the world

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moving) {
        super.onPlace(state, level, pos, oldState, moving);
        if (!added || oldState.is(this)) return;
        try {
            legacy.onBlockAdded(world(level), pos(pos), state(state));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("onPlace", legacy, e, null);
            failure("onBlockAdded", e);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        // A tile entity block removed as "moving" is carried away whole (Create contraptions, Sable sub-levels copy its NBT); 1.12.2's
        // pistons never moved tile entities, so breakBlock meant destruction and would drop the inventory that also travels (a duplicate).
        boolean carried = moving && state.hasBlockEntity() && level.getBlockEntity(pos) instanceof Legacy1122BlockEntity;
        if (broken && !newState.is(this) && !carried) {
            try {
                legacy.breakBlock(world(level), pos(pos), state(state));
            } catch (RuntimeException | LinkageError e) {
                LegacyCall.failed("onRemove", legacy, e, null);
                failure("breakBlock", e);
            }
        }
        if (keepsTileEntity(state, level, pos, newState)) return;
        super.onRemove(state, level, pos, newState, moving);
    }

    /**
     * Forge's TileEntity.shouldRefresh: a tile entity that says so survives the change to another block and is hosted by it. Recreating it lost
     * what only the tile entity knew (the colour of a mod's repeater placed next to a power source, at its swap to the powered block).
     */
    private boolean keepsTileEntity(BlockState state, Level level, BlockPos pos, BlockState newState) {
        if (newState.is(this) || !state.hasBlockEntity() || !newState.hasBlockEntity()) return false;
        if (!(level.getBlockEntity(pos) instanceof Legacy1122BlockEntity host) || !host.getType().isValid(newState)) return false;
        var tile = host.mcc$legacyIfPresent();
        if (tile == null) return false;
        try {
            return !tile.shouldRefresh(world(level), pos(pos), state(state), state(newState));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("onRemove", legacy, e, null);
            failure("shouldRefresh", e);
            return false;
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, net.minecraft.world.level.block.Block neighborBlock, BlockPos from,
            boolean moving) {
        super.neighborChanged(state, level, pos, neighborBlock, from, moving);
        // what a legacy tile offers per side can depend on its neighbours: let cached capabilities (Create, pipes) re-ask
        if (!level.isClientSide && state.hasBlockEntity()) level.invalidateCapabilities(pos);
        if (!neighbor) return;
        try {
            legacy.neighborChanged(state(state, level, pos), world(level), pos(pos), StatesBridge1122.legacyBlock(neighborBlock.defaultBlockState()), pos(from));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("neighborChanged", legacy, e, null);
            failure("neighborChanged", e);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!updateTick) return;
        World w = world(level);
        try {
            legacy.updateTick(w, pos(pos), state(state, level, pos), w.rand);
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("tick", legacy, e, null);
            failure("updateTick", e);
        }
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return legacy.getTickRandomly() && randomTick;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        World w = world(level);
        try {
            legacy.randomTick(w, pos(pos), state(state, level, pos), w.rand);
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("randomTick", legacy, e, null);
            failure("randomTick", e);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!displayTick) return;
        try {
            legacy.randomDisplayTick(state(state), world(level), pos(pos), new Random(random.nextLong()));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("animateTick", legacy, e, null);
            failure("randomDisplayTick", e);
        }
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, net.minecraft.world.item.ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!placedBy) return;
        try {
            var p = placer == null ? null : entity(placer);
            legacy.onBlockPlacedBy(world(level), pos(pos), state(state), p instanceof EntityLivingBase l ? l : null, Stacks1122.view(stack));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("setPlacedBy", legacy, e, null);
            failure("onBlockPlacedBy", e);
        } finally {
            Stacks1122.flushViews();
        }
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (harvested && !removed) {
            try {
                legacy.onBlockHarvested(world(level), pos(pos), state(state), player(player));
            } catch (RuntimeException | LinkageError e) {
                LegacyCall.failed("playerWillDestroy", legacy, e, null);
                failure("onBlockHarvested", e);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest,
            net.minecraft.world.level.material.FluidState fluid) {
        if (!removed) return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
        // the mod's removedByPlayer calls onBlockHarvested itself, as Forge's did
        try {
            return legacy.removedByPlayer(state(state), world(level), pos(pos), player(player), willHarvest);
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("onDestroyedByPlayer", legacy, e, null);
            failure("removedByPlayer", e);
            return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
        }
    }

    @Override
    public void destroy(LevelAccessor level, BlockPos pos, BlockState state) {
        super.destroy(level, pos, state);
        if (!playerDestroy || !(level instanceof Level l)) return;
        try {
            legacy.onPlayerDestroy(world(l), pos(pos), state(state));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("destroy", legacy, e, null);
            failure("onPlayerDestroy", e);
        }
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
        boolean handled = super.triggerEvent(state, level, pos, id, param);
        if (!event) {
            // BlockContainer.eventReceived passed the event to the tile entity
            if (legacy instanceof legacyconnector.v1_12_2.net.minecraft.block.BlockContainer) {
                BlockEntity be = level.getBlockEntity(pos);
                return be != null && be.triggerEvent(id, param) || handled;
            }
            return handled;
        }
        try {
            return legacy.eventReceived(state(state), world(level), pos(pos), id, param) || handled;
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("triggerEvent", legacy, e, null);
            failure("eventReceived", e);
            return handled;
        }
    }

    // ------------------------------------------------------------------ entities

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!collision) return;
        try {
            legacy.onEntityCollision(world(level), pos(pos), state(state), entity(entity));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("entityInside", legacy, e, null);
            failure("onEntityCollision", e);
        }
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (!walk) {
            super.stepOn(level, pos, state, entity);
            return;
        }
        try {
            legacy.onEntityWalk(world(level), pos(pos), entity(entity));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("stepOn", legacy, e, null);
            failure("onEntityWalk", e);
        }
    }

    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, float distance) {
        if (!fallen) {
            super.fallOn(level, state, pos, entity, distance);
            return;
        }
        try {
            legacy.onFallenUpon(world(level), pos(pos), entity(entity), distance);
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("fallOn", legacy, e, null);
            failure("onFallenUpon", e);
            super.fallOn(level, state, pos, entity, distance);
        }
    }

    /**
     * A block of the water material that is no fluid block (underwater plants, corals): 1.12 counted it as water (entities swam in it, it
     * stood in the sea it was placed in); here it holds a water source, as a waterlogged block does, so water is drawn around it, entities
     * swim in it, and breaking it leaves the water behind instead of a hole the neighbouring plants fall into.
     */
    @Override
    protected net.minecraft.world.level.material.FluidState getFluidState(BlockState state) {
        return underwater ? net.minecraft.world.level.material.Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    /** Forge's per-state {@code getSoundType(state, world, pos, entity)} (blocks whose sounds depend on their variant). */
    @Override
    public net.minecraft.world.level.block.SoundType getSoundType(BlockState state, LevelReader level, BlockPos pos, Entity entity) {
        if (!soundType || !(level instanceof Level l)) return super.getSoundType(state, level, pos, entity);
        try {
            var legacySound = legacy.getSoundType(state(state), world(l), pos(pos), entity == null ? null : entity(entity));
            if (legacySound != null) return legacySound.mcc$toModern();
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("getSoundType", legacy, e, null);
            failure("getSoundType", e);
        }
        return super.getSoundType(state, level, pos, entity);
    }

    /** {@code Block.onLanded}: what an entity's vertical motion becomes when it lands on the block (slime-like bouncing blocks). */
    @Override
    public void updateEntityAfterFallOn(net.minecraft.world.level.BlockGetter getter, Entity entity) {
        if (!landed) {
            super.updateEntityAfterFallOn(getter, entity);
            return;
        }
        try {
            legacy.onLanded(world(entity.level()), entity(entity));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("updateEntityAfterFallOn", legacy, e, null);
            failure("onLanded", e);
            super.updateEntityAfterFallOn(getter, entity);
        }
    }

    // ------------------------------------------------------------------ vanilla base class rules: glass, ladders, bone meal

    /** BlockBreakable (glass, ice): the faces between two of the same block in the same state are not drawn. */
    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacent, net.minecraft.core.Direction direction) {
        if (legacy instanceof legacyconnector.v1_12_2.net.minecraft.block.BlockBreakable b && b.mcc$hidesSimilarNeighbours() && adjacent.is(this)
                && adjacent.getValue(META).equals(state.getValue(META))) {
            return true;
        }
        if (sideRendered && !legacySideRendered(state, adjacent, direction)) return true;
        return super.skipRendering(state, adjacent, direction);
    }

    /**
     * The block's own {@code shouldSideBeRendered} for a face (translucent blocks that hide the faces between two of themselves: Candy World's
     * gummy blocks). The modern rule sees only the two states, so the legacy code is shown a view of just these two blocks; it can hide a face,
     * never draw one the modern occlusion culls.
     */
    private boolean legacySideRendered(BlockState state, BlockState adjacent, net.minecraft.core.Direction direction) {
        try {
            var getter = new TwoBlocks(state, adjacent, BlockPos.ZERO.relative(direction));
            return legacy.shouldSideBeRendered(state(state), org.kylepitcock.legacyconnector.v1_12_2.bridge.WorldBridge1122.access(getter), pos(BlockPos.ZERO),
                    EnumFacing.byIndex(direction.get3DDataValue()));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("shouldSideBeRendered", legacy, e, null);
            failure("shouldSideBeRendered", e);
            return true;
        }
    }

    /** A block view of one block at the origin and one neighbour; air everywhere else. */
    private record TwoBlocks(BlockState self, BlockState neighbour, BlockPos neighbourPos) implements net.minecraft.world.level.BlockGetter {
        @Override
        public net.minecraft.world.level.block.entity.BlockEntity getBlockEntity(BlockPos pos) {
            return null;
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            if (pos.equals(BlockPos.ZERO)) return self;
            if (pos.equals(neighbourPos)) return neighbour;
            return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        }

        @Override
        public net.minecraft.world.level.material.FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Override
        public int getHeight() {
            return 384;
        }

        @Override
        public int getMinBuildHeight() {
            return -64;
        }
    }

    @Override
    public boolean isLadder(BlockState state, LevelReader level, BlockPos pos, LivingEntity entity) {
        if (legacy instanceof legacyconnector.v1_12_2.net.minecraft.block.BlockLadder) return true;
        // Forge's Block.isLadder(state, world, pos, entity): mods override it on any block (ladders that are not BlockLadder)
        try {
            var living = entity == null ? null
                    : entity(entity) instanceof legacyconnector.v1_12_2.net.minecraft.entity.EntityLivingBase l ? l : null;
            if (legacy.isLadder(state(state), WorldBridge1122.access(level), pos(pos), living)) return true;
        } catch (RuntimeException | LinkageError e) {
            failure("isLadder", e);
        }
        return super.isLadder(state, level, pos, entity);
    }

    /** IGrowable blocks (crops, saplings): bone meal asks and grows them through the legacy code. */
    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        if (!(legacy instanceof legacyconnector.v1_12_2.net.minecraft.block.IGrowable g) || !(level instanceof Level l)) return false;
        try {
            return g.canGrow(world(l), pos(pos), state(state), l.isClientSide);
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("isValidBonemealTarget", legacy, e, null);
            failure("canGrow", e);
            return false;
        }
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        if (!(legacy instanceof legacyconnector.v1_12_2.net.minecraft.block.IGrowable g)) return false;
        try {
            World w = world(level);
            return g.canUseBonemeal(w, w.rand, pos(pos), state(state));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("isBonemealSuccess", legacy, e, null);
            failure("canUseBonemeal", e);
            return false;
        }
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        if (!(legacy instanceof legacyconnector.v1_12_2.net.minecraft.block.IGrowable g)) return;
        try {
            World w = world(level);
            g.grow(w, w.rand, pos(pos), state(state));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("performBonemeal", legacy, e, null);
            failure("grow", e);
        }
    }

    // ------------------------------------------------------------------ shape, pistons, breaking speed

    private final net.minecraft.world.phys.shapes.VoxelShape[] staticShapes = new net.minecraft.world.phys.shapes.VoxelShape[16];
    private final boolean[] staticKnown = new boolean[16];

    /** The legacy block's state-only bounds as a shape (null: none, keep the modern one). */
    private net.minecraft.world.phys.shapes.VoxelShape staticShape(BlockState state) {
        int m = state.getValue(META);
        if (staticKnown[m]) return staticShapes[m];
        net.minecraft.world.phys.shapes.VoxelShape shape = null;
        try {
            var b = legacy.mcc$staticBounds(state(state));
            if (b != null) {
                shape = b.minX <= 0 && b.minY <= 0 && b.minZ <= 0 && b.maxX >= 1 && b.maxY >= 1 && b.maxZ >= 1 ? net.minecraft.world.phys.shapes.Shapes.block()
                        : net.minecraft.world.phys.shapes.Shapes.box(Math.max(0, b.minX), Math.max(0, b.minY), Math.max(0, b.minZ), Math.min(1, b.maxX),
                                Math.min(1, b.maxY), Math.min(1, b.maxZ));
            }
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("staticShape", legacy, e, null);
            shape = null;
        }
        staticShapes[m] = shape;
        staticKnown[m] = true;
        return shape;
    }

    @Override
    protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter getter, BlockPos pos,
            net.minecraft.world.phys.shapes.CollisionContext context) {
        Level level = levelOf(getter);
        if (tracedBoxes && level != null && !IN_LEGACY_SHAPE.get()[0] && level.getBlockState(pos).is(this)) {
            // the block is selected through its collision boxes (1.12 stairs: collisionRayTrace over each box), so they are its outline
            var b = collisionBoxes(state, level, pos, null);
            if (b != null && !b.isEmpty()) return b;
        }
        if (rayTraced && level != null && !IN_LEGACY_SHAPE.get()[0] && level.getBlockState(pos).is(this)) {
            var b = sampledShape(state, level, pos);
            if (b != null && !b.isEmpty()) return b;
        }
        if (bounds && !IN_LEGACY_SHAPE.get()[0]) {
            var b = legacyBox(state, getter, pos, false);
            if (b != null) return b;
        }
        var s = staticShape(state);
        return s != null ? s : super.getShape(state, getter, pos, context);
    }

    /**
     * The level behind a shape query: the level itself, or the chunk entity movement asks (BlockCollisions passes the chunk as the getter: the
     * mod's collision boxes were never asked while walking, and the empty-world bounds, a full cube for stairs, were walked against).
     */
    private static Level levelOf(net.minecraft.world.level.BlockGetter getter) {
        if (getter instanceof Level level) return level;
        if (getter instanceof net.minecraft.world.level.chunk.LevelChunk chunk) return chunk.getLevel();
        return null;
    }

    private static final int SAMPLES = 16;
    /** Sampled shapes by position for the client and the server world (a few ticks old at most: attachments change rarely, the outline is asked every frame). */
    private final java.util.concurrent.ConcurrentHashMap<Long, Sampled> sampledClient = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.concurrent.ConcurrentHashMap<Long, Sampled> sampledServer = new java.util.concurrent.ConcurrentHashMap<>();

    // Blocks are registry singletons shared by every level. Identical position/state/tick values in two
    // dimensions need not have the same tile-dependent ray shape. A weak reference avoids retaining a closed world.
    private record Sampled(java.lang.ref.WeakReference<Level> level, long tick, BlockState state, net.minecraft.world.phys.shapes.VoxelShape shape) {}

    /**
     * The shape a block that is selected by its own collisionRayTrace has: rays along the three axes from both sides, a 16 x 16 grid each, give the
     * voxels it hits between the entry and the exit of each line. The shape is kept for ten ticks. Null when the block never answers.
     */
    private net.minecraft.world.phys.shapes.VoxelShape sampledShape(BlockState state, Level level, BlockPos pos) {
        var cache = level.isClientSide ? sampledClient : sampledServer;
        long now = level.getGameTime();
        Long key = pos.asLong();
        Sampled old = cache.get(key);
        if (old != null && old.level.get() == level && old.state == state && now - old.tick < 10 && now >= old.tick) return old.shape;
        boolean[] guard = IN_LEGACY_SHAPE.get();
        guard[0] = true;
        net.minecraft.world.phys.shapes.VoxelShape shape = null;
        try {
            int n = SAMPLES;
            boolean[][][] grid = new boolean[n][n][n];
            boolean any = false;
            var w = world(level);
            var lp = pos(pos);
            var ls = state(state);
            for (int axis = 0; axis < 3; axis++) {
                int a1 = (axis + 1) % 3, a2 = (axis + 2) % 3;
                for (int u = 0; u < n; u++) {
                    for (int v = 0; v < n; v++) {
                        double[] hit = new double[2];
                        boolean[] got = new boolean[2];
                        for (int dir = 0; dir < 2; dir++) {
                            double[] s0 = new double[3], e0 = new double[3];
                            s0[a1] = e0[a1] = (u + 0.5) / n;
                            s0[a2] = e0[a2] = (v + 0.5) / n;
                            s0[axis] = dir == 0 ? -0.25 : 1.25;
                            e0[axis] = dir == 0 ? 1.25 : -0.25;
                            var r = legacy.collisionRayTrace(ls, w, lp,
                                    new legacyconnector.v1_12_2.net.minecraft.util.math.Vec3d(pos.getX() + s0[0], pos.getY() + s0[1], pos.getZ() + s0[2]),
                                    new legacyconnector.v1_12_2.net.minecraft.util.math.Vec3d(pos.getX() + e0[0], pos.getY() + e0[1], pos.getZ() + e0[2]));
                            if (r == null || r.hitVec == null) continue;
                            double[] h = {r.hitVec.x - pos.getX(), r.hitVec.y - pos.getY(), r.hitVec.z - pos.getZ()};
                            hit[dir] = h[axis];
                            got[dir] = true;
                        }
                        if (!got[0] && !got[1]) continue;
                        // the line from the entry to the exit; one hit alone marks the voxel it is in
                        double lo = got[0] ? hit[0] : hit[1], hi = got[1] ? hit[1] : hit[0];
                        if (hi < lo) {
                            double t = lo;
                            lo = hi;
                            hi = t;
                        }
                        int i0 = Math.max(0, Math.min(n - 1, (int) Math.floor((lo + 0.0005) * n))), i1 = Math.max(0, Math.min(n - 1, (int) Math.floor((hi - 0.0005) * n)));
                        if (i1 < i0) i1 = i0;
                        for (int i = i0; i <= i1; i++) {
                            int[] c = new int[3];
                            c[axis] = i;
                            c[a1] = u;
                            c[a2] = v;
                            grid[c[0]][c[1]][c[2]] = true;
                            any = true;
                        }
                    }
                }
            }
            if (any) {
                List<net.minecraft.world.phys.shapes.VoxelShape> boxes = new ArrayList<>();
                double d = 1.0D / n;
                for (int y = 0; y < n; y++) {
                    for (int z = 0; z < n; z++) {
                        int x = 0;
                        while (x < n) {
                            if (!grid[x][y][z]) {
                                x++;
                                continue;
                            }
                            int start = x;
                            while (x < n && grid[x][y][z]) x++;
                            boxes.add(net.minecraft.world.phys.shapes.Shapes.box(start * d, y * d, z * d, x * d, (y + 1) * d, (z + 1) * d));
                        }
                    }
                }
                shape = net.minecraft.world.phys.shapes.Shapes.empty();
                shape = net.minecraft.world.phys.shapes.Shapes.or(shape, boxes.toArray(new net.minecraft.world.phys.shapes.VoxelShape[0])).optimize();
            }
        } catch (RuntimeException | LinkageError e) {
            failure("collisionRayTrace", e);
            shape = null;
        } finally {
            guard[0] = false;
        }
        if (cache.size() > 512) cache.clear();
        if (shape != null) cache.put(key, new Sampled(new java.lang.ref.WeakReference<>(level), now, state, shape));
        return shape;
    }

    /** A legacy block-relative box (getBoundingBox or getCollisionBoundingBox at the position) as a shape; null when it cannot be had. */
    private net.minecraft.world.phys.shapes.VoxelShape legacyBox(BlockState state, net.minecraft.world.level.BlockGetter getter, BlockPos pos, boolean collision) {
        boolean[] guard = IN_LEGACY_SHAPE.get();
        guard[0] = true;
        try {
            var access = WorldBridge1122.access(getter);
            var ls = state(state);
            var b = collision ? legacy.getCollisionBoundingBox(ls, access, pos(pos)) : legacy.getBoundingBox(ls, access, pos(pos));
            if (b == null) return net.minecraft.world.phys.shapes.Shapes.empty();
            if (b.minX <= 0 && b.minY <= 0 && b.minZ <= 0 && b.maxX >= 1 && b.maxY >= 1 && b.maxZ >= 1 && b.maxX <= 1 && b.maxY <= 1 && b.maxZ <= 1) {
                return net.minecraft.world.phys.shapes.Shapes.block();
            }
            return net.minecraft.world.phys.shapes.Shapes.create(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ);
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("legacyBox", legacy, e, null);
            failure(collision ? "getCollisionBoundingBox" : "getBoundingBox", e);
            return null;
        } finally {
            guard[0] = false;
        }
    }

    /** Forge's {@code isFireSource}: fire on top of the block (peat, netherrack-likes) burns on without fuel. */
    @Override
    public boolean isFireSource(BlockState state, net.minecraft.world.level.LevelReader level, BlockPos pos, net.minecraft.core.Direction side) {
        if (!fireSource || !(level instanceof Level l)) return super.isFireSource(state, level, pos, side);
        try {
            return legacy.isFireSource(world(l), pos(pos), legacyconnector.v1_12_2.net.minecraft.util.EnumFacing.mcc$of(side));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("isFireSource", legacy, e, null);
            return false;
        }
    }

    /**
     * 1.12 asked {@code isTopSolid} (an opaque full cube by the block's own answers, not its collision box) where fire, torches and plants need a
     * solid top, so a block with a lower collision box (peat: 14/16) still carried fire. The modern check reads this shape, so such a block supports
     * as a full block.
     */
    @Override
    protected net.minecraft.world.phys.shapes.VoxelShape getBlockSupportShape(BlockState state, net.minecraft.world.level.BlockGetter getter, BlockPos pos) {
        if (collisionBox && !collisionList && !IN_LEGACY_SHAPE.get()[0]) {
            try {
                var ls = state(state);
                var box = legacyBox(state, getter, pos, true);
                if (box != null && !box.isEmpty() && box.max(net.minecraft.core.Direction.Axis.Y) < 1.0 && legacy.isTopSolid(ls)) {
                    return net.minecraft.world.phys.shapes.Shapes.block();
                }
            } catch (RuntimeException | LinkageError e) {
                // the default shape
            }
        }
        return super.getBlockSupportShape(state, getter, pos);
    }

    /** Several collision boxes (machines, pipes, frames): what the mod's addCollisionBoxToList adds for a mask around the block. */
    @Override
    protected net.minecraft.world.phys.shapes.VoxelShape getCollisionShape(BlockState state, net.minecraft.world.level.BlockGetter getter, BlockPos pos,
            net.minecraft.world.phys.shapes.CollisionContext context) {
        if (collisionBox && !collisionList && !IN_LEGACY_SHAPE.get()[0]) {
            var b = legacyBox(state, getter, pos, true);
            if (b != null) return b;
        }
        Level level = levelOf(getter);
        if (!collisionList || level == null || IN_LEGACY_SHAPE.get()[0]) return super.getCollisionShape(state, getter, pos, context);
        if (!level.getBlockState(pos).is(this)) {
            // a candidate state asked about before it is in the world (BlockItem.canPlace): 1.12 asked getCollisionBoundingBox then, never
            // addCollisionBoxToList, and the mod's tile entity does not exist yet (RFTools' shield blocks read it there)
            if (collisionBox) {
                var b = legacyBox(state, getter, pos, true);
                if (b != null) return b;
            }
            return super.getCollisionShape(state, getter, pos, context);
        }
        var entity = context instanceof net.minecraft.world.phys.shapes.EntityCollisionContext ec && ec.getEntity() != null ? entity(ec.getEntity()) : null;
        var shape = collisionBoxes(state, level, pos, entity);
        return shape != null ? shape : super.getCollisionShape(state, getter, pos, context);
    }

    /**
     * What the mod's addCollisionBoxToList adds for a mask around the block, as one shape (null when it failed). The state given is the
     * stored one, so the call says it is not the actual state, as 1.12's World.getCollisionBoxes did (stairs and fences work out their
     * shape and connections from it).
     */
    private net.minecraft.world.phys.shapes.VoxelShape collisionBoxes(BlockState state, Level level, BlockPos pos,
            legacyconnector.v1_12_2.net.minecraft.entity.Entity entity) {
        List<legacyconnector.v1_12_2.net.minecraft.util.math.AxisAlignedBB> boxes = new ArrayList<>();
        var mask = new legacyconnector.v1_12_2.net.minecraft.util.math.AxisAlignedBB(pos.getX() - 1, pos.getY() - 1, pos.getZ() - 1, pos.getX() + 2,
                pos.getY() + 2, pos.getZ() + 2);
        boolean[] guard = IN_LEGACY_SHAPE.get();
        guard[0] = true;
        try {
            legacy.addCollisionBoxToList(state(state), world(level), pos(pos), mask, boxes, entity, false);
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("collisionBoxes", legacy, e, null);
            failure("addCollisionBoxToList", e);
            return null;
        } finally {
            guard[0] = false;
        }
        var shape = net.minecraft.world.phys.shapes.Shapes.empty();
        for (var b : boxes) {
            if (b == null) continue;
            shape = net.minecraft.world.phys.shapes.Shapes.or(shape, net.minecraft.world.phys.shapes.Shapes.create(b.minX - pos.getX(), b.minY - pos.getY(),
                    b.minZ - pos.getZ(), b.maxX - pos.getX(), b.maxY - pos.getY(), b.maxZ - pos.getZ()));
        }
        return shape;
    }

    @Override
    public net.minecraft.world.level.material.PushReaction getPistonPushReaction(BlockState state) {
        if (!pushReaction) return super.getPistonPushReaction(state);
        try {
            var r = legacy.getPushReaction(state(state));
            return r == null ? super.getPistonPushReaction(state) : r.mcc$modern();
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("getPistonPushReaction", legacy, e, null);
            return super.getPistonPushReaction(state);
        }
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, net.minecraft.world.level.BlockGetter getter, BlockPos pos) {
        boolean[] guard = IN_LEGACY_HARDNESS.get();
        if (relativeHardness && getter instanceof Level level && !guard[0]) {
            guard[0] = true;
            try {
                return legacy.getPlayerRelativeBlockHardness(state(state), player(player), world(level), pos(pos));
            } catch (RuntimeException | LinkageError e) {
                LegacyCall.failed("getDestroyProgress", legacy, e, null);
                failure("getPlayerRelativeBlockHardness", e);
            } finally {
                guard[0] = false;
            }
        }
        return super.getDestroyProgress(state, player, getter, pos);
    }

    /** Forge's per-block rule of who gets the drops: IC2's cables are metal that any hand harvests. */
    @Override
    public boolean canHarvestBlock(BlockState state, net.minecraft.world.level.BlockGetter getter, BlockPos pos, Player player) {
        if (harvestRule) {
            try {
                return legacy.canHarvestBlock(WorldBridge1122.access(getter), pos(pos), player(player));
            } catch (RuntimeException | LinkageError e) {
                LegacyCall.failed("canHarvestBlock", legacy, e, null);
                failure("canHarvestBlock", e);
            }
        }
        return super.canHarvestBlock(state, getter, pos, player);
    }

    // ------------------------------------------------------------------ redstone

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        if (!comparator) return false;
        try {
            return legacy.hasComparatorInputOverride(state(state));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("hasAnalogOutputSignal", legacy, e, null);
            return false;
        }
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        try {
            return legacy.getComparatorInputOverride(state(state), world(level), pos(pos));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("getAnalogOutputSignal", legacy, e, null);
            failure("getComparatorInputOverride", e);
            return 0;
        }
    }

    // ------------------------------------------------------------------ drops

    /** The drops the legacy block gives at a position (its default rule unless the mod changed the parts it is made of). */
    public List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> legacyDrops(World world, legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos pos,
            IBlockState state, int fortune) {
        try {
            if (dropsList) {
                // Forge asked the List form, which by default fills through the NonNullList one: a mod may override either (IC2's machines
                // and cables override the List form, whose drops were never asked)
                var drops = legacy.getDrops(world, pos, state, fortune);
                return drops == null ? List.of() : drops;
            }
            return legacy.mcc$defaultDrops(state, fortune);
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("legacyDrops", legacy, e, null);
            failure("getDrops", e);
            return List.of();
        }
    }

    @Override
    protected List<net.minecraft.world.item.ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        ServerLevel level = params.getLevel();
        Vec3 origin = params.getOptionalParameter(LootContextParams.ORIGIN);
        if (origin == null) return List.of();
        BlockPos pos = BlockPos.containing(origin);
        net.minecraft.world.item.ItemStack tool = params.getOptionalParameter(LootContextParams.TOOL);
        int fortune = 0;
        boolean silk = false;
        if (tool != null && !tool.isEmpty()) {
            var enchants = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
            fortune = EnchantmentHelper.getItemEnchantmentLevel(enchants.getOrThrow(Enchantments.FORTUNE), tool);
            silk = EnchantmentHelper.getItemEnchantmentLevel(enchants.getOrThrow(Enchantments.SILK_TOUCH), tool) > 0;
        }
        final int fortuneLevel = fortune;
        World w = world(level);
        IBlockState legacyState = state(state);
        Entity breaker = params.getOptionalParameter(LootContextParams.THIS_ENTITY);
        List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> drops;
        try {
            if (silk && legacy.canSilkHarvest(w, pos(pos), legacyState, breaker instanceof Player p ? player(p) : null)) {
                drops = new ArrayList<>();
                drops.add(legacy.mcc$silkTouchDrop(legacyState));
            } else {
                drops = dropWithChance
                        ? legacyconnector.v1_12_2.net.minecraft.block.Block.mcc$captureSpawns(() -> legacy.dropBlockAsItemWithChance(w, pos(pos), legacyState, 1.0F, fortuneLevel))
                        : legacyDrops(w, pos(pos), legacyState, fortune);
            }
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("getDrops", legacy, e, null);
            failure("getDrops", e);
            return List.of();
        }
        List<net.minecraft.world.item.ItemStack> out = new ArrayList<>();
        for (var s : drops) if (s != null && !s.isEmpty()) out.add(Stacks1122.toModern(s));
        return out;
    }

    /** A mod's own harvestBlock replaces the modern harvesting (exhaustion and drops), as in 1.12. */
    @Override
    public void playerDestroy(Level level, Player player, BlockPos pos, BlockState state, BlockEntity blockEntity, net.minecraft.world.item.ItemStack tool) {
        if (!harvest) {
            super.playerDestroy(level, player, pos, state, blockEntity, tool);
            return;
        }
        try {
            var te = blockEntity instanceof Legacy1122BlockEntity host ? host.legacy() : null;
            legacy.harvestBlock(world(level), player(player), pos(pos), state(state), te, Stacks1122.view(tool));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("playerDestroy", legacy, e, null);
            failure("harvestBlock", e);
        } finally {
            Stacks1122.flushViews();
        }
    }

    private Boolean subtypeItems;

    /** The block's item has several subtypes: the pick-block key gives the one of the clicked state (getItem: damageDropped), not the first. */
    private boolean hasSubtypeItems() {
        Boolean b = subtypeItems;
        if (b == null) {
            var item = org.kylepitcock.legacyconnector.v1_12_2.bridge.ItemBridge1122.itemOf(legacy);
            if (item == null) return false;
            subtypeItems = b = org.kylepitcock.legacyconnector.v1_12_2.bridge.ItemBridge1122.variants(item).size() > 1;
        }
        return b;
    }

    @Override
    public net.minecraft.world.item.ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return cloneItemStack(level, pos, state, null, null);
    }

    /** Forge's pick-block with the player and the hit, which mods read (IC2 Classic's cables check whether the player sneaks). */
    @Override
    public net.minecraft.world.item.ItemStack getCloneItemStack(BlockState state, net.minecraft.world.phys.HitResult target, LevelReader level,
            BlockPos pos, Player player) {
        return cloneItemStack(level, pos, state, target, player);
    }

    private net.minecraft.world.item.ItemStack cloneItemStack(LevelReader level, BlockPos pos, BlockState state, net.minecraft.world.phys.HitResult target,
            Player player) {
        if (pickBlock && level instanceof Level l) {
            try {
                var at = target != null ? target.getLocation() : net.minecraft.world.phys.Vec3.atCenterOf(pos);
                var side = target instanceof net.minecraft.world.phys.BlockHitResult b ? legacyconnector.v1_12_2.net.minecraft.util.EnumFacing.mcc$of(b.getDirection())
                        : legacyconnector.v1_12_2.net.minecraft.util.EnumFacing.UP;
                var hit = new legacyconnector.v1_12_2.net.minecraft.util.math.RayTraceResult(
                        new legacyconnector.v1_12_2.net.minecraft.util.math.Vec3d(at.x, at.y, at.z), side, pos(pos));
                var s = legacy.getPickBlock(state(state), hit, world(l), pos(pos), player == null ? null : player(player));
                if (s != null && !s.isEmpty()) return Stacks1122.toModern(s);
            } catch (RuntimeException | LinkageError e) {
                LegacyCall.failed("getPickBlock", legacy, e, null);
                failure("getPickBlock", e);
            }
        }
        if ((pickItem || hasSubtypeItems()) && level instanceof Level l) {
            try {
                var s = legacy.getItem(world(l), pos(pos), state(state));
                if (s != null && !s.isEmpty()) return Stacks1122.toModern(s);
            } catch (RuntimeException | LinkageError e) {
                LegacyCall.failed("getPickBlock", legacy, e, null);
                failure("getItem", e);
            }
        }
        return super.getCloneItemStack(level, pos, state);
    }

    // ------------------------------------------------------------------ hooks taking an IBlockAccess

    @Override
    protected boolean canBeReplaced(BlockState state, net.minecraft.world.item.context.BlockPlaceContext context) {
        if (!replaceable) return super.canBeReplaced(state, context);
        try {
            return legacy.isReplaceable(world(context.getLevel()), pos(context.getClickedPos()));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("canBeReplaced", legacy, e, null);
            failure("isReplaceable", e);
            return super.canBeReplaced(state, context);
        }
    }

    /**
     * EnumBlockRenderType.INVISIBLE: the block's model is not drawn (invisible helper blocks, blocks drawn by their tile entity renderer).
     * ENTITYBLOCK_ANIMATED: 1.12's chunk renderer skipped it too, only the tile entity renderer draws it (animated plants drew their
     * static block model inside the moving one).
     */
    @Override
    protected net.minecraft.world.level.block.RenderShape getRenderShape(BlockState state) {
        if (!renderType) return super.getRenderShape(state);
        try {
            var type = legacy.getRenderType(state(state));
            if (type == legacyconnector.v1_12_2.net.minecraft.util.EnumBlockRenderType.INVISIBLE) {
                return net.minecraft.world.level.block.RenderShape.INVISIBLE;
            }
            if (type == legacyconnector.v1_12_2.net.minecraft.util.EnumBlockRenderType.ENTITYBLOCK_ANIMATED) {
                return net.minecraft.world.level.block.RenderShape.ENTITYBLOCK_ANIMATED;
            }
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("getRenderShape", legacy, e, null);
            failure("getRenderType", e);
        }
        return super.getRenderShape(state);
    }

    @Override
    public int getLightEmission(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        if (!lightValue) return super.getLightEmission(state, level, pos);
        try {
            return Math.max(0, Math.min(15, legacy.getLightValue(state(state), WorldBridge1122.access(level), pos(pos))));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("getLightEmission", legacy, e, null);
            failure("getLightValue", e);
            return super.getLightEmission(state, level, pos);
        }
    }

    @Override
    protected int getLightBlock(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        if (!lightOpacity) return super.getLightBlock(state, level, pos);
        try {
            return Math.max(0, Math.min(15, legacy.getLightOpacity(state(state), WorldBridge1122.access(level), pos(pos))));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("getLightBlock", legacy, e, null);
            failure("getLightOpacity", e);
            return super.getLightBlock(state, level, pos);
        }
    }

    @Override
    public float getFriction(BlockState state, LevelReader level, BlockPos pos, Entity entity) {
        if (!slipperiness) return super.getFriction(state, level, pos, entity);
        try {
            return legacy.getSlipperiness(state(state), WorldBridge1122.access(level), pos(pos), entity == null ? null : entity(entity));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("getFriction", legacy, e, null);
            failure("getSlipperiness", e);
            return super.getFriction(state, level, pos, entity);
        }
    }

    @Override
    public float getExplosionResistance(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos, net.minecraft.world.level.Explosion explosion) {
        if (!explosionResistance || !(level instanceof Level l)) return super.getExplosionResistance(state, level, pos, explosion);
        try {
            var source = explosion == null ? null : explosion.getDirectSourceEntity();
            // the explosion math is the same in both versions: (resistance + 0.3) * 0.3 per step
            return legacy.getExplosionResistance(world(l), pos(pos), source == null ? null : entity(source), null);
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("getExplosionResistance", legacy, e, null);
            failure("getExplosionResistance", e);
            return super.getExplosionResistance(state, level, pos, explosion);
        }
    }

    // ------------------------------------------------------------------ redstone output (buttons, levers, mod emitters)

    @Override
    protected boolean isSignalSource(BlockState state) {
        if (!powerSource) return super.isSignalSource(state);
        try {
            return legacy.canProvidePower(state(state));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("isSignalSource", legacy, e, null);
            return false;
        }
    }

    @Override
    protected int getSignal(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos, net.minecraft.core.Direction direction) {
        if (!weakPower) return super.getSignal(state, level, pos, direction);
        try {
            return Math.max(0, Math.min(15, legacy.getWeakPower(state(state), WorldBridge1122.access(level), pos(pos), EnumFacing.mcc$of(direction))));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("getSignal", legacy, e, null);
            failure("getWeakPower", e);
            return 0;
        }
    }

    @Override
    protected int getDirectSignal(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos, net.minecraft.core.Direction direction) {
        if (!strongPower) return super.getDirectSignal(state, level, pos, direction);
        try {
            return Math.max(0, Math.min(15, legacy.getStrongPower(state(state), WorldBridge1122.access(level), pos(pos), EnumFacing.mcc$of(direction))));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("getDirectSignal", legacy, e, null);
            failure("getStrongPower", e);
            return 0;
        }
    }

    /** The experience a mod's block drops when broken (Forge's getExpDrop, with the tool's fortune). */
    @Override
    public int getExpDrop(BlockState state, LevelAccessor level, BlockPos pos, BlockEntity blockEntity, Entity breaker, net.minecraft.world.item.ItemStack tool) {
        if (!expDrop) return super.getExpDrop(state, level, pos, blockEntity, breaker, tool);
        try {
            int fortune = 0;
            if (tool != null && !tool.isEmpty() && level instanceof Level l) {
                var enchants = l.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
                fortune = EnchantmentHelper.getItemEnchantmentLevel(enchants.getOrThrow(Enchantments.FORTUNE), tool);
            }
            return Math.max(0, legacy.getExpDrop(state(state), WorldBridge1122.access(level), pos(pos), fortune));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("getExpDrop", legacy, e, null);
            failure("getExpDrop", e);
            return 0;
        }
    }
}
