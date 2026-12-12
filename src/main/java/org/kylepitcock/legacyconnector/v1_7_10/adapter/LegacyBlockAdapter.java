package org.kylepitcock.legacyconnector.v1_7_10.adapter;

import org.kylepitcock.legacyconnector.core.degraded.LegacyCall;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.block.material.Material;
import legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase;
import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.util.AxisAlignedBB;
import legacyconnector.v1_7_10.net.minecraft.world.World;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.BlockAccessView;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.BlockBridge;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.EntityBridge;

/**
 * A real 1.21.1 block standing in for a 1.7.10 mod block. Metadata becomes the {@link #META} block state property;
 * every gameplay hook is forwarded to the legacy block using legacy coordinates, sides and world views. Metadata values with a
 * subtype item of their own live in flattened <em>member</em> blocks of the same legacy block ({@link #familyBase()}, see
 * {@code BlockFlattening1710}); read a state's metadata with {@link #metaOf}, never {@code getValue(META)}.
 *
 * <p>Gameplay semantics that changed and are translated here:</p>
 * <ul>
 *     <li>right click: legacy {@code onBlockActivated} ran before item use regardless of the held item; modern splits
 *     this into {@code useItemOn}/{@code useWithoutItem}, both routed to the one legacy method;</li>
 *     <li>drops: legacy blocks compute drops in code ({@code getDrops}), so loot tables are bypassed;
 *     silk touch and fortune are read from the tool's enchantment components;</li>
 *     <li>explosion resistance: legacy stored 3x the configured value and divided by 5 when used;</li>
 *     <li>random ticks: legacy random ticks called {@code updateTick}, same as scheduled ticks;</li>
 *     <li>shapes: legacy block bounds (possibly state dependent) become voxel shapes.</li>
 * </ul>
 */
public class LegacyBlockAdapter extends net.minecraft.world.level.block.Block {
    public static final IntegerProperty META = IntegerProperty.create("meta", 0, 15);

    private final Block legacy;
    /** The deepslate twin of an ore block (same legacy block, deepslate texture), or null; set by BlockBridge. */
    private LegacyBlockAdapter deepVariant;
    private LegacyBlockAdapter deepBase;
    private final boolean dynamicBounds;
    /** The mod overrides shouldSideBeRendered (translucent blocks hiding the faces between neighbours of their own kind): its answer decides the face culling. */
    private final boolean customSideRender;
    private final boolean customHardness;
    private final VoxelShape[] staticShapes = new VoxelShape[16];
    private final boolean collisionList;
    /** The mod's block answers the ray trace itself: a multipart block (RedPower's wires, covers and machines) picks the part a ray meets and leaves its bounds. */
    private final boolean ownRaycast;
    private final boolean ladder;
    private final boolean pickBlock;
    private final boolean fireSource;
    private final boolean entityDestroy;
    private final boolean customRemoval;
    /** The mod overrides harvestBlock (drops twice with an axe, awards stats...): its code runs instead of the plain drop. */
    private final boolean customHarvest;
    /** The mod overrides {@code Block.canHarvestBlock(player, meta)}: it decides itself whether the drop needs a tool (IC2's cables: always). */
    private final boolean customCanHarvest;
    private final boolean sustainsPlants;
    private final boolean customExplosion;
    private final boolean enchantBonus;
    /** The block overrides getSelectedBoundingBoxFromPool: its outline and the box the player's crosshair hits are not its block bounds. */
    private final boolean selectedBox;
    private final boolean dynamicLight;
    private static final java.util.Set<Class<?>> DROP_FAILURES = java.util.concurrent.ConcurrentHashMap.newKeySet();

    // ------------------------------------------------------------------ flattened subtypes (see BlockFlattening1710)

    /** The member being constructed: createBlockStateDefinition runs inside the Block constructor, before any field is set. */
    private static final ThreadLocal<MemberSpec> PENDING = new ThreadLocal<>();

    private record MemberSpec(LegacyBlockAdapter base, int[] metas, int key, Property<Integer> property) {}

    /** The block whose {@code meta} property holds all 16 values and whose id is the legacy block's (itself unless this is a member). */
    private final LegacyBlockAdapter familyBase;
    /** {@link #META} for the base and deepslate twins, a {@link LegacyMetaProperty} for a member owning several metas, null for one meta. */
    private final Property<Integer> metaProperty;
    /** The metadata of a member's default state (the meta its subtype item places); 0 for the base. */
    private final int keyMeta;
    /** Base only: the member that owns each metadata value (null: the base itself), set when subtypes are flattened. */
    private volatile LegacyBlockAdapter[] byMeta;
    /** Base only: its flattened members (registered whether or not flattening is switched on, so saved worlds keep them). */
    private List<LegacyBlockAdapter> members = List.of();
    /** Member only: the description id of its subtype item, so the block is named like the subtype. */
    private String memberDescription;
    /** The legacy block overrides getLocalizedName (its name is computed, not a lang key). */
    private final boolean customLocalizedName;

    protected LegacyBlockAdapter(Block legacy, BlockBehaviour.Properties properties) {
        super(properties);
        this.legacy = legacy;
        MemberSpec spec = PENDING.get();
        this.familyBase = spec == null ? this : spec.base();
        this.metaProperty = spec == null ? META : spec.property();
        this.keyMeta = spec == null ? 0 : spec.key();
        // a mod's portal block inherits the shim BlockPortal's thin slab (overrides() does not look into shim classes): without its
        // bounds-by-state the portal was a full cube
        this.customSideRender = overrides(legacy, "shouldSideBeRendered", legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess.class, int.class, int.class, int.class, int.class);
        // the vanilla shim classes' boxes count too: a mod's slab, trapdoor or ladder inherits them (upside-down slabs collided as lower ones)
        this.dynamicBounds = declaresBelowBlock(legacy, "setBlockBoundsBasedOnState", legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess.class, int.class, int.class, int.class);
        this.customHardness = overrides(legacy, "getPlayerRelativeBlockHardness", EntityPlayer.class, World.class, int.class, int.class, int.class)
                || overrides(legacy, "getBlockHardness", World.class, int.class, int.class, int.class);
        this.ownRaycast = overrides(legacy, "collisionRayTrace", World.class, int.class, int.class, int.class,
                legacyconnector.v1_7_10.net.minecraft.util.Vec3.class, legacyconnector.v1_7_10.net.minecraft.util.Vec3.class);
        this.collisionList = declaresBelowBlock(legacy, "addCollisionBoxesToList", World.class, int.class, int.class, int.class, AxisAlignedBB.class,
                java.util.List.class, legacyconnector.v1_7_10.net.minecraft.entity.Entity.class);
        this.ladder = overrides(legacy, "isLadder", legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess.class, int.class, int.class, int.class,
                EntityLivingBase.class);
        this.pickBlock = overrides(legacy, "getPickBlock", legacyconnector.v1_7_10.net.minecraft.util.MovingObjectPosition.class, World.class, int.class, int.class, int.class)
                || overrides(legacy, "getPickBlock", legacyconnector.v1_7_10.net.minecraft.util.MovingObjectPosition.class, World.class, int.class, int.class, int.class,
                        EntityPlayer.class);
        this.fireSource = overrides(legacy, "isFireSource", World.class, int.class, int.class, int.class,
                legacyconnector.v1_7_10.net.minecraftforge.common.util.ForgeDirection.class)
                // the 1.4.7 to 1.6.4 shape with the metadata (Xycraft's Fire Basin)
                || overrides(legacy, "isFireSource", World.class, int.class, int.class, int.class, int.class,
                        legacyconnector.v1_7_10.net.minecraftforge.common.util.ForgeDirection.class);
        this.entityDestroy = overrides(legacy, "canEntityDestroy", legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess.class, int.class, int.class,
                int.class, legacyconnector.v1_7_10.net.minecraft.entity.Entity.class);
        this.customCanHarvest = overrides(legacy, "canHarvestBlock", EntityPlayer.class, int.class);
        this.customHarvest = overrides(legacy, "harvestBlock", World.class, EntityPlayer.class, int.class, int.class, int.class, int.class);
        this.customRemoval = overrides(legacy, "removedByPlayer", World.class, EntityPlayer.class, int.class, int.class, int.class)
                || overrides(legacy, "removedByPlayer", World.class, EntityPlayer.class, int.class, int.class, int.class, boolean.class);
        this.sustainsPlants = overrides(legacy, "canSustainPlant", legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess.class, int.class, int.class,
                int.class, legacyconnector.v1_7_10.net.minecraftforge.common.util.ForgeDirection.class,
                legacyconnector.v1_7_10.net.minecraftforge.common.IPlantable.class);
        this.customExplosion = overrides(legacy, "onBlockExploded", World.class, int.class, int.class, int.class,
                legacyconnector.v1_7_10.net.minecraft.world.Explosion.class);
        this.selectedBox = overrides(legacy, "getSelectedBoundingBoxFromPool", World.class, int.class, int.class, int.class);
        this.enchantBonus = overrides(legacy, "getEnchantPowerBonus", World.class, int.class, int.class, int.class);
        this.dynamicLight = overrides(legacy, "getLightValue", legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess.class, int.class, int.class, int.class);
        this.customLocalizedName = overrides(legacy, "getLocalizedName");
        registerDefaultState(metaProperty == null ? stateDefinition.any() : stateDefinition.any().setValue(metaProperty, keyMeta));
    }

    public static LegacyBlockAdapter create(Block legacy) {
        BlockBehaviour.Properties p = properties(legacy);
        boolean te = legacy instanceof legacyconnector.v1_7_10.net.minecraft.block.ITileEntityProvider
                || overrides(legacy, "hasTileEntity", int.class) || overrides(legacy, "createTileEntity", World.class, int.class);
        return te ? new LegacyEntityBlockAdapter(legacy, p) : new LegacyBlockAdapter(legacy, p);
    }

    public static boolean overrides(Object obj, String name, Class<?>... params) {
        return declares(obj, true, name, params);
    }

    /** Whether any class between the object's and {@code Block} declares the method, the hand-written vanilla shim classes included. */
    private static boolean declaresBelowBlock(Object obj, String name, Class<?>... params) {
        return declares(obj, false, name, params);
    }

    private static boolean declares(Object obj, boolean modOnly, String name, Class<?>... params) {
        for (Class<?> c = obj.getClass(); c != null && c != Block.class && c != Object.class; c = c.getSuperclass()) {
            if (modOnly && c.getName().startsWith("legacyconnector.")) return false; // shim classes are not mod overrides
            try {
                Method m = c.getDeclaredMethod(name, params);
                return m != null;
            } catch (NoSuchMethodException ignored) {
            } catch (LinkageError e) {
                LegacyCall.expectedFailure("overrides", obj, e, null);
                // A declared method mentions a class that does not exist (an API the modset never provided): look in the superclass.
            }
        }
        return false;
    }

    private static BlockBehaviour.Properties properties(Block legacy) {
        Material material = legacy.getMaterial();
        // Mod materials may be built from map colours the shim does not provide yet; fall back to stone.
        var legacyColor = material == null ? null : material.getMaterialMapColor();
        BlockBehaviour.Properties p = org.kylepitcock.legacyconnector.core.host.HostProperties.block().mapColor(legacyColor == null
                ? net.minecraft.world.level.material.MapColor.STONE : legacyColor.mcc$modern());
        float hardness = legacy.mcc$hardness();
        float resistance = legacy.getExplosionResistance(null);
        if (hardness < 0) p.strength(-1.0F, 3600000.0F);
        else p.strength(hardness, resistance);
        p.sound(sound(legacy.stepSound));
        int light = legacy.getLightValue();
        if (light > 0) p.lightLevel(s -> light);
        if (!legacy.isOpaqueCube()) {
            p.noOcclusion();
            p.isViewBlocking((s, g, pos) -> false);
            p.isSuffocating((s, g, pos) -> false);
            p.isRedstoneConductor((s, g, pos) -> false);
        }
        // Material.air blocks (Railcraft's hidden residual-heat markers, force fields): not solid, not selectable,
        // not rendered - they are air that carries a tile entity.
        if (material == Material.air) p.air();
        if (!material.blocksMovement()) p.noCollission();
        // 1.7.10 flowing liquids displaced only blocks whose material does not block movement (BlockDynamicLiquid.isBlockSolid); the modern
        // fluid spreads into every block whose collision shape is smaller than ~73% of a cube (blocksMotion), which washed away
        // Traincraft's thin rails (material iron) and the trains' tracks. Blocks that block movement are solid for fluids.
        else p.forceSolidOn();
        if (legacy.getTickRandomly()) p.randomTicks();
        if (material.isReplaceable()) p.replaceable();
        if (!material.isToolNotRequired()) p.requiresCorrectToolForDrops();
        if (material.getCanBurn()) p.ignitedByLava();
        if (material.isLiquid()) p.liquid();
        if (material.getMaterialMobility() == 1) p.pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY);
        else if (material.getMaterialMobility() == 2) p.pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK);
        p.friction(legacy.slipperiness);
        p.noLootTable(); // drops are computed by the legacy code in getDrops
        // The modern default spawns mobs on every full top face, leaves included; legacy blocks answer canCreatureSpawn
        // (by default: a normal cube, so never on leaves or other see-through materials).
        p.isValidSpawn((s, g, pos, type) -> s.isFaceSturdy(g, pos, Direction.UP) && s.getLightEmission(g, pos) < 14
                && legacyAllowsSpawn(legacy, g, pos, type));
        return p;
    }

    private static boolean legacyAllowsSpawn(Block legacy, BlockGetter level, BlockPos pos, net.minecraft.world.entity.EntityType<?> type) {
        var creature = switch (type.getCategory()) {
            case MONSTER -> legacyconnector.v1_7_10.net.minecraft.entity.EnumCreatureType.monster;
            case AMBIENT -> legacyconnector.v1_7_10.net.minecraft.entity.EnumCreatureType.ambient;
            case WATER_CREATURE, WATER_AMBIENT, UNDERGROUND_WATER_CREATURE, AXOLOTLS ->
                    legacyconnector.v1_7_10.net.minecraft.entity.EnumCreatureType.waterCreature;
            default -> legacyconnector.v1_7_10.net.minecraft.entity.EnumCreatureType.creature;
        };
        try {
            return legacy.canCreatureSpawn(creature, BlockAccessView.of(level), pos.getX(), pos.getY(), pos.getZ());
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("canCreatureSpawn", legacy, e, null);
            return true;
        }
    }

    private static SoundType sound(Block.SoundType legacy) {
        if (legacy == null) return SoundType.STONE;
        return switch (legacy.soundName) {
            case "wood" -> SoundType.WOOD;
            case "gravel" -> SoundType.GRAVEL;
            case "grass" -> SoundType.GRASS;
            case "cloth" -> SoundType.WOOL;
            case "sand" -> SoundType.SAND;
            case "snow" -> SoundType.SNOW;
            case "ladder" -> SoundType.LADDER;
            case "anvil" -> SoundType.ANVIL;
            default -> legacy == Block.soundTypeGlass ? SoundType.GLASS : legacy.frequency > 1.2F ? SoundType.METAL : SoundType.STONE;
        };
    }

    /** As BlockBreakable.shouldSideBeRendered: two neighbouring glass-like blocks of the same kind draw no faces between them. */
    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacent, Direction direction) {
        return sameFamily(adjacent) && legacy instanceof legacyconnector.v1_7_10.net.minecraft.block.BlockBreakable bb && bb.mcc$hidesSimilarNeighbours()
                && metaOf(adjacent) == metaIn(state);
    }

    /**
     * 1.7.10 asked the block being drawn ({@code shouldSideBeRendered(world, x, y, z, side)} with the neighbour's coordinates and the
     * drawn face): translucent blocks whose faces touch their own kind drew none, and without this every face between two clouds showed.
     * The modern culling asks the neighbour, which here answers with the drawn block's legacy rule.
     */
    @Override
    public boolean hidesNeighborFace(BlockGetter level, BlockPos pos, BlockState state, BlockState neighborState, Direction dir) {
        if (neighborState.getBlock() instanceof LegacyBlockAdapter drawn && drawn.customSideRender) {
            try {
                // no lock: this runs on chunk mesher threads, and holding a block's lock there while the server thread holds it for a
                // world access has deadlocked before (a face-culling answer only reads blocks)
                return !drawn.legacy.shouldSideBeRendered(BlockAccessView.of(level), pos.getX(), pos.getY(), pos.getZ(), dir.getOpposite().get3DDataValue());
            } catch (RuntimeException | LinkageError e) {
                LegacyCall.failed("hidesNeighborFace", drawn.legacy, e, null);
                return false;
            }
        }
        return super.hidesNeighborFace(level, pos, state, neighborState, dir);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
        MemberSpec spec = PENDING.get();
        if (spec == null) builder.add(META);
        else if (spec.property() != null) builder.add(spec.property());
    }

    /**
     * A flattened subtype block of this (base) block: the same legacy block, owning the metadata values {@code metas}, with
     * {@code key} (the meta its subtype item places) as its default state. Same class (entity block or not) and properties.
     */
    public LegacyBlockAdapter createMember(int[] metas, int key) {
        if (familyBase != this) throw new IllegalStateException(this + " is itself a flattened member");
        PENDING.set(new MemberSpec(this, metas.clone(), key, metas.length > 1 ? new LegacyMetaProperty(metas) : null));
        try {
            BlockBehaviour.Properties p = BlockBehaviour.Properties.ofFullCopy(this);
            return this instanceof LegacyEntityBlockAdapter ? new LegacyEntityBlockAdapter(legacy, p) : new LegacyBlockAdapter(legacy, p);
        } finally {
            PENDING.remove();
        }
    }

    /** Base: records its members; {@code owners[meta]} is the member owning that meta (null: the base). Null owners: flattening off. */
    public void linkMembers(List<LegacyBlockAdapter> all, LegacyBlockAdapter[] owners) {
        this.members = List.copyOf(all);
        this.byMeta = owners == null ? null : owners.clone();
    }

    /** The legacy block's base block (its own id, all 16 metas); this unless this is a flattened member. */
    public LegacyBlockAdapter familyBase() {
        return familyBase;
    }

    /** Whether this is a flattened subtype block of another block. */
    public boolean isFlattenedMember() {
        return familyBase != this;
    }

    /** Base: its flattened members (empty for members, twins and blocks without block subtypes). */
    public List<LegacyBlockAdapter> members() {
        return members;
    }

    /** The base and its members: every modern block this legacy block's states live in (deepslate twin aside). */
    public List<LegacyBlockAdapter> familyBlocks() {
        LegacyBlockAdapter base = familyBase;
        if (base.members.isEmpty()) return List.of(base);
        List<LegacyBlockAdapter> out = new ArrayList<>(base.members.size() + 1);
        out.add(base);
        out.addAll(base.members);
        return out;
    }

    /** The metadata values this block's states hold. */
    public int[] ownMetas() {
        if (metaProperty == null) return new int[] {keyMeta};
        return metaProperty.getPossibleValues().stream().mapToInt(Integer::intValue).sorted().toArray();
    }

    /** The metadata of a member's default state; 0 for the base. */
    public int keyMeta() {
        return keyMeta;
    }

    /** A member's subtype name key, or null. */
    public String memberDescription() {
        return memberDescription;
    }

    public void setMemberDescription(String descriptionId) {
        this.memberDescription = descriptionId;
    }

    /** Whether two modern blocks hold states of the same legacy block (a base and its flattened members). */
    public static boolean sameFamily(net.minecraft.world.level.block.Block a, net.minecraft.world.level.block.Block b) {
        return a == b || a instanceof LegacyBlockAdapter x && b instanceof LegacyBlockAdapter y && x.familyBase == y.familyBase;
    }

    private boolean sameFamily(BlockState other) {
        return sameFamily(this, other.getBlock());
    }

    /** The legacy metadata of a state of any legacy block adapter (base, member or deepslate twin); 0 for other blocks. */
    public static int metaOf(BlockState state) {
        return state.getBlock() instanceof LegacyBlockAdapter a ? a.metaIn(state) : 0;
    }

    private int metaIn(BlockState state) {
        return metaProperty == null ? keyMeta : state.getValue(metaProperty);
    }

    /** The state of this very block for a meta it holds (the base holds all; otherwise the base's), ignoring the flattening. */
    private BlockState ownState(int meta) {
        if (metaProperty == META) return defaultBlockState().setValue(META, meta);
        if (metaProperty == null) return meta == keyMeta ? defaultBlockState() : familyBase.ownState(meta);
        return metaProperty.getPossibleValues().contains(meta) ? defaultBlockState().setValue(metaProperty, meta) : familyBase.ownState(meta);
    }

    /** The state legacy code means by this state's legacy block and metadata now (the flattened member's when flattening is on). */
    public BlockState canonical(BlockState state) {
        return familyBase.stateForMeta(metaIn(state));
    }

    public Object legacy() {
        return legacy;
    }

    public LegacyBlockAdapter deepVariant() {
        return deepVariant;
    }

    /** Pairs an ore block with its deepslate twin. */
    public void linkDeepVariant(LegacyBlockAdapter variant) {
        this.deepVariant = variant;
        variant.deepBase = this;
    }

    /** Whether this is the deepslate twin of another block, or one of the twin's subtype blocks. */
    public boolean isDeepVariant() {
        return familyBase.deepBase != null;
    }

    /** The block a deepslate twin stands for (itself otherwise). */
    public LegacyBlockAdapter baseBlock() {
        return familyBase.deepBase != null ? familyBase.deepBase : this;
    }

    /**
     * The modern state of this legacy block with {@code meta}: the state of the flattened member owning that meta, or of the base.
     * A deepslate twin keeps its own states.
     */
    public BlockState stateForMeta(int meta) {
        if (familyBase != this) return familyBase.stateForMeta(meta);
        int m = meta & 15;
        LegacyBlockAdapter[] owners = byMeta;
        LegacyBlockAdapter owner = owners == null ? null : owners[m];
        return owner != null ? owner.ownState(m) : defaultBlockState().setValue(META, m);
    }

    // ------------------------------------------------------------------ helpers

    protected static World world(LevelAccessor level) {
        return World.mcc$wrap(level);
    }

    protected static int meta(BlockState state) {
        return metaOf(state);
    }

    private static EntityPlayer player(Player p) {
        return p == null ? null : (EntityPlayer) EntityBridge.wrap(p);
    }

    @Override
    public String getDescriptionId() {
        if (memberDescription != null) return memberDescription;
        return legacy.getUnlocalizedName() + ".name";
    }

    /**
     * The block's name (Jade/WTHIT without a pick item, death messages, the block's stat): a legacy block that computes its name
     * in {@code getLocalizedName} is named by it, as 1.7.10 showed it; otherwise its lang key (legacy keys resolve through
     * {@code LegacyLang}).
     */
    @Override
    public net.minecraft.network.chat.MutableComponent getName() {
        if (memberDescription == null && customLocalizedName) {
            try {
                String name = legacy.getLocalizedName();
                if (name != null && !name.isEmpty()) return net.minecraft.network.chat.Component.literal(name);
            } catch (RuntimeException | LinkageError ignored) {
                LegacyCall.failed("getName", legacy, ignored, null);
                // a broken name falls back to the key
            }
        }
        if (memberDescription == null) {
            String alt = subtypeNameKey();
            if (alt != null) return net.minecraft.network.chat.Component.translatable(alt);
        }
        return super.getName();
    }

    /** The name key found for a block whose plain key has no text (see {@link #subtypeNameKey()}); remembered once found. */
    private volatile String subtypeNameKey;

    /**
     * A block that 1.7.10 named per metadata through its ItemBlock or {@code unlocalizedName.meta} keys has no text under its plain
     * {@code unlocalizedName.name} key, so Jade (which names a block without a pick item by the block alone) showed the raw key
     * (Thaumcraft's aura node: only {@code tile.blockAiry.0.name} exists). The name of its metadata 0, as the ItemBlock gave it, is
     * used then. Null when the plain key has text or no such key exists.
     */
    private String subtypeNameKey() {
        net.minecraft.locale.Language lang = net.minecraft.locale.Language.getInstance();
        String plain = getDescriptionId();
        if (lang.has(plain) || org.kylepitcock.legacyconnector.v1_7_10.bridge.LegacyLang.lookup(lang, plain) != null) return null;
        String found = subtypeNameKey;
        if (found != null) return found;
        java.util.List<String> candidates = new ArrayList<>(2);
        try {
            legacyconnector.v1_7_10.net.minecraft.item.Item item = org.kylepitcock.legacyconnector.v1_7_10.bridge.ItemBridge.fromBlock(legacy);
            if (item instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemBlock ib) {
                String n = ib.getUnlocalizedName(new ItemStack(ib, 1, 0));
                if (n != null && !n.isEmpty()) candidates.add(n + ".name");
            }
        } catch (RuntimeException | LinkageError ignored) {
            LegacyCall.failed("subtypeNameKey", legacy, ignored, null);
            // falls through to the metadata key
        }
        candidates.add(legacy.getUnlocalizedName() + ".0.name");
        for (String c : candidates) {
            if (c.equals(plain)) continue;
            if (lang.has(c) || org.kylepitcock.legacyconnector.v1_7_10.bridge.LegacyLang.lookup(lang, c) != null) {
                subtypeNameKey = c;
                return c;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ interaction

    @Override
    protected ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        return activate(level, pos, player, hit) ? ItemInteractionResult.sidedSuccess(level.isClientSide)
                : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return activate(level, pos, player, hit) ? InteractionResult.sidedSuccess(level.isClientSide) : InteractionResult.PASS;
    }

    private boolean activate(Level level, BlockPos pos, Player player, BlockHitResult hit) {
        Vec3 h = hit.getLocation();
        return legacy.onBlockActivated(world(level), pos.getX(), pos.getY(), pos.getZ(), player(player), hit.getDirection().get3DDataValue(),
                (float) (h.x - pos.getX()), (float) (h.y - pos.getY()), (float) (h.z - pos.getZ()));
    }

    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        legacy.onBlockClicked(world(level), pos.getX(), pos.getY(), pos.getZ(), player(player));
    }

    // ------------------------------------------------------------------ lifecycle in the world

    /** Positions whose onBlockAdded already ran during a captured placement (see ItemBlock.placeBlockAt); their replayed onPlace skips it once. */
    private static final java.util.Set<Long> ADDED_NOW = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public static void mcc$addedNow(Level level, BlockPos pos) {
        ADDED_NOW.add(pos.asLong() ^ ((long) System.identityHashCode(level) << 40));
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moving) {
        if (ADDED_NOW.remove(pos.asLong() ^ ((long) System.identityHashCode(level) << 40))) return;
        // a metadata change moving the state to another flattened block of the same legacy block is no new block (1.7.10's setBlockMetadata)
        if (!sameFamily(oldState)) {
            legacy.onBlockAdded(world(level), pos.getX(), pos.getY(), pos.getZ());
            if (movesTileEntity(state)) notifyTileNeighbours(level, pos);
        }
    }

    /**
     * Forge 1.7.10's {@code Block.onNeighborChange(world, x, y, z, tileX, tileY, tileZ)}: "called when a tile entity on a side of this
     * block is created or destroyed". Thermal Expansion's dynamos and machines, BuildCraft's pipes and engines and most conduit mods
     * find the machine next to them through it (the plain neighbour-block hook runs before the new tile exists): without it a dynamo
     * never fed the machine placed beside it and pipes did not connect to a newly placed chest. Deferred by a server step because
     * the host block entity is created after {@code onPlace}.
     */
    private void notifyTileNeighbours(Level level, BlockPos pos) {
        if (!(level instanceof net.minecraft.server.level.ServerLevel server)) return;
        net.minecraft.server.MinecraftServer minecraft = server.getServer();
        minecraft.tell(new net.minecraft.server.TickTask(minecraft.getTickCount(), () -> {
            if (!server.isLoaded(pos)) return;
            if (server.getBlockEntity(pos) instanceof LegacyBlockEntity host) host.legacy(); // exists before the neighbours look for it
            for (Direction d : Direction.values()) {
                BlockPos at = pos.relative(d);
                if (!server.isLoaded(at)) continue;
                if (server.getBlockState(at).getBlock() instanceof LegacyBlockAdapter neighbour) {
                    try {
                        neighbour.legacy.onNeighborChange(world(server), at.getX(), at.getY(), at.getZ(), pos.getX(), pos.getY(), pos.getZ());
                    } catch (RuntimeException | LinkageError e) {
                        legacyFailure("onNeighborChange", e);
                    }
                }
            }
        }));
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        // another flattened block of the same legacy block: a metadata change; the tile entity stays (the host type accepts the whole family)
        if (newState.getBlock() != this && sameFamily(newState)) return;
        try {
            if (!newState.is(this) && !(moving && movesTileEntity(state))) legacy.breakBlock(world(level), pos.getX(), pos.getY(), pos.getZ(), legacy, meta(state));
            if (!newState.is(this) && movesTileEntity(state)) notifyTileNeighbours(level, pos);
        } catch (RuntimeException | LinkageError e) {
            // a throwing breakBlock (ChromatiCraft's power tree aux, GeoStrata's RF crystal aux: their tile is gone or of another block) must still
            // remove the block entity, or the next block placed there would reuse the stale one (class cast exceptions in its tile code)
            legacyFailure("breakBlock", e);
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    /**
     * A block with a tile entity removed as "moving" is being carried away whole (Create contraptions, Sable/Create Aeronautics
     * sub-levels: the tile entity's NBT is copied to the new position). 1.7.10's pistons never moved tile entities, so breakBlock
     * always meant destruction; here it would drop the inventory that also travels with the block (a duplicate), so it is skipped.
     * Blocks without a tile entity still get breakBlock, as when a 1.7.10 piston pushed them.
     */
    private boolean movesTileEntity(BlockState state) {
        try {
            return legacy.hasTileEntity(meta(state));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("movesTileEntity", legacy, e, null);
            return false;
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, net.minecraft.world.level.block.Block neighbor, BlockPos from, boolean moving) {
        // what a legacy tile offers per side (canConnectEnergy, accessible slots, ...) can depend on its neighbours: let cached capabilities (Create, pipes) re-ask
        if (!level.isClientSide && state.hasBlockEntity()) level.invalidateCapabilities(pos);
        try {
            legacy.onNeighborBlockChange(world(level), pos.getX(), pos.getY(), pos.getZ(), BlockBridge.legacyBlock(neighbor.defaultBlockState()));
        } catch (RuntimeException | LinkageError e) {
            legacyFailure("onNeighborBlockChange", e);
        }
        // A light that depends on its surroundings (Xycraft's lights follow the redstone around them) changes without its block state
        // changing, and the light engine only re-reads a block's emission when the block is checked: relight after the neighbour update.
        if (dynamicLight && !level.isClientSide) org.kylepitcock.legacyconnector.core.network.LightRecheck.check(level, pos);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        World w = world(level);
        try {
            legacy.updateTick(w, pos.getX(), pos.getY(), pos.getZ(), w.rand);
        } catch (RuntimeException | LinkageError e) {
            legacyFailure("updateTick", e);
        }
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        World w = world(level);
        try {
            legacy.updateTick(w, pos.getX(), pos.getY(), pos.getZ(), w.rand);
        } catch (RuntimeException | LinkageError e) {
            legacyFailure("updateTick", e);
        }
    }

    /** Legacy block code throwing in a world callback must not crash the server; log it, a few times per block. */
    private void legacyFailure(String callback, Throwable e) {
        LegacyCall.failed(callback, legacy, e, null);
        if (failures++ < 3) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Blocks").error("{} of {} threw; the call is skipped{}", callback, legacy,
                    failures == 3 ? " (further failures of this block are not logged)" : "", e);
        }
    }

    private int failures;

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        World w = world(level);
        try {
            legacy.randomDisplayTick(w, pos.getX(), pos.getY(), pos.getZ(), new Random(random.nextLong()));
        } catch (RuntimeException | LinkageError e) {
            // particles only: a block with a metadata its effect code does not expect must not crash the client
            legacyFailure("randomDisplayTick", e);
        }
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, net.minecraft.world.item.ItemStack stack) {
        legacy.onBlockPlacedBy(world(level), pos.getX(), pos.getY(), pos.getZ(),
                placer == null ? null : (EntityLivingBase) EntityBridge.wrap(placer), ItemStack.mcc$wrap(stack));
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        legacy.onBlockHarvested(world(level), pos.getX(), pos.getY(), pos.getZ(), meta(state), player(player));
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void destroy(LevelAccessor level, BlockPos pos, BlockState state) {
        legacy.onBlockDestroyedByPlayer(world(level), pos.getX(), pos.getY(), pos.getZ(), meta(state));
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
        return legacy.onBlockEventReceived(world(level), pos.getX(), pos.getY(), pos.getZ(), id, param);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return !(level instanceof LevelAccessor acc) || legacy.canBlockStay(world(acc), pos.getX(), pos.getY(), pos.getZ());
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return legacy.getTickRandomly();
    }

    // ------------------------------------------------------------------ entities

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        legacy.onEntityCollidedWithBlock(world(level), pos.getX(), pos.getY(), pos.getZ(), EntityBridge.wrap(entity));
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        legacy.onEntityWalking(world(level), pos.getX(), pos.getY(), pos.getZ(), EntityBridge.wrap(entity));
    }

    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, float distance) {
        legacy.onFallenUpon(world(level), pos.getX(), pos.getY(), pos.getZ(), EntityBridge.wrap(entity), distance);
        super.fallOn(level, state, pos, entity, distance);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter getter, BlockPos pos) {
        if (customHardness && getter instanceof LevelAccessor level) {
            return legacy.getPlayerRelativeBlockHardness(player(player), world(level), pos.getX(), pos.getY(), pos.getZ());
        }
        return super.getDestroyProgress(state, player, getter, pos);
    }

    // ------------------------------------------------------------------ redstone

    @Override
    protected boolean isSignalSource(BlockState state) {
        return legacy.canProvidePower();
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return legacy.isProvidingWeakPower(BlockAccessView.of(level), pos.getX(), pos.getY(), pos.getZ(), direction.get3DDataValue());
    }

    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return legacy.isProvidingStrongPower(BlockAccessView.of(level), pos.getX(), pos.getY(), pos.getZ(), direction.get3DDataValue());
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return legacy.hasComparatorInputOverride();
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return legacy.getComparatorInputOverride(world(level), pos.getX(), pos.getY(), pos.getZ(), 0);
    }

    // ------------------------------------------------------------------ shape and rendering

    /**
     * A render id above the vanilla ones with no ISimpleBlockRenderingHandler behind it draws nothing in 1.7.10 (BiblioCraft
     * gives its tile-entity-rendered blocks such ids): the block is invisible, not a cube.
     */
    public static boolean drawnByNobody(int type) {
        if (type <= 41) return false;
        try {
            return legacyconnector.v1_7_10.cpw.mods.fml.client.registry.RenderingRegistry.mcc$blockHandler(type) == null;
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("drawnByNobody", LegacyBlockAdapter.class, e, null);
            return false;
        }
    }

    /**
     * 1.7.10 dimmed light passing through a block by its light opacity (0 for every non-opaque block unless the mod set
     * one) and shaded neighbours by its ambient occlusion value; the modern defaults derive both from the block's shape,
     * so full-sized non-opaque blocks (Thaumcraft's crystals and banners) cast shadows.
     */
    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        if (legacy.isOpaqueCube()) return super.getLightBlock(state, level, pos);
        // 1.7.10 stairs and half slabs are opaque to light yet lit by their neighbours (useNeighborBrightness); the modern way is light that
        // passes the empty part of the cell, as vanilla's do: left opaque, the cell stayed dark and so did the step faces inside it
        if (neighborLit()) return 0;
        try {
            return Math.min(15, Math.max(0, legacy.getLightOpacity()));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("getLightBlock", legacy, e, null);
            return super.getLightBlock(state, level, pos);
        }
    }

    /**
     * Light that depends on the metadata or the tile entity ({@code getLightValue(IBlockAccess, x, y, z)}): the block properties only
     * hold the plain {@code getLightValue()}, so RotaryCraft's floodlight beam and ChromatiCraft's crystals gave no light.
     */
    @Override
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        if (!dynamicLight || level == null || pos == null) return super.getLightEmission(state, level, pos);
        BlockGetter view = level;
        if (level instanceof net.minecraft.world.level.Level l && !onOwnThread(l)) {
            // the light engine's worker threads: the legacy code reads the chunk being lit, never the level, whose block reads
            // wait for chunks the busy server thread cannot finish (ChromatiCraft's pylon reads its tile entity: the server hung)
            var chunk = l.getChunkSource().getChunkForLighting(pos.getX() >> 4, pos.getZ() >> 4);
            if (!(chunk instanceof BlockGetter)) return super.getLightEmission(state, level, pos);
            view = new LightingView(l);
        }
        try {
            return Math.min(15, Math.max(0, legacy.getLightValue(BlockAccessView.of(view), pos.getX(), pos.getY(), pos.getZ())));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("getLightEmission", legacy, e, null);
            return super.getLightEmission(state, level, pos);
        }
    }

    /**
     * What the light engine's worker threads let legacy code read: the loaded chunks only (never the level), each position from its own chunk.
     * A chunk's own block read wraps a position of a neighbouring chunk back into itself, so a light that follows the power beside it read
     * the wrong block at a chunk border (Xycraft's lights).
     */
    private static final class LightingView implements BlockGetter {
        private final net.minecraft.world.level.Level level;

        LightingView(net.minecraft.world.level.Level level) {
            this.level = level;
        }

        private BlockGetter chunk(BlockPos pos) {
            return level.getChunkSource().getChunkForLighting(pos.getX() >> 4, pos.getZ() >> 4) instanceof BlockGetter c ? c : null;
        }

        @Override
        public net.minecraft.world.level.block.entity.BlockEntity getBlockEntity(BlockPos pos) {
            BlockGetter c = chunk(pos);
            return c == null ? null : c.getBlockEntity(pos);
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            BlockGetter c = chunk(pos);
            return c == null ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState() : c.getBlockState(pos);
        }

        @Override
        public net.minecraft.world.level.material.FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Override
        public int getHeight() {
            return level.getHeight();
        }

        @Override
        public int getMinBuildHeight() {
            return level.getMinBuildHeight();
        }
    }

    private static boolean onOwnThread(net.minecraft.world.level.Level level) {
        if (level instanceof net.minecraft.server.level.ServerLevel server) return server.getServer().isSameThread();
        return com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread();
    }

    /** Whether the light this block gives can change without its block state changing ({@code getLightValue(IBlockAccess, x, y, z)}). */
    public boolean dynamicLight() {
        return dynamicLight;
    }

    @Override
    public boolean hasDynamicLightEmission(BlockState state) {
        return dynamicLight || super.hasDynamicLightEmission(state);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        if (legacy.isOpaqueCube() || !state.getFluidState().isEmpty()) return super.propagatesSkylightDown(state, level, pos);
        try {
            return legacy.getLightOpacity() == 0;
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("propagatesSkylightDown", legacy, e, null);
            return super.propagatesSkylightDown(state, level, pos);
        }
    }

    private boolean neighborLit() {
        return legacy.getUseNeighborBrightness() && !legacy.isOpaqueCube();
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return legacy != null && neighborLit() || super.useShapeForLightOcclusion(state);
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        if (legacy == null || !neighborLit()) return super.getOcclusionShape(state, level, pos);
        // asked without a world (the state cache): the closed half of a stair or slab follows from its metadata
        if (legacy instanceof legacyconnector.v1_7_10.net.minecraft.block.BlockStairs) return (meta(state) & 4) != 0 ? UPPER_HALF : LOWER_HALF;
        if (legacy instanceof legacyconnector.v1_7_10.net.minecraft.block.BlockSlab) return (meta(state) & 8) != 0 ? UPPER_HALF : LOWER_HALF;
        return Shapes.empty();
    }

    private static final VoxelShape LOWER_HALF = Shapes.box(0, 0, 0, 1, 0.5, 1);
    private static final VoxelShape UPPER_HALF = Shapes.box(0, 0.5, 0, 1, 1, 1);

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        try {
            return legacy.getAmbientOcclusionLightValue();
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("getShadeBrightness", legacy, e, null);
            return super.getShadeBrightness(state, level, pos);
        }
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        int type;
        try {
            type = legacy.getRenderType();
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("getRenderShape", legacy, e, null);
            // Called by resource reloading and rendering; a throwing legacy block must not abort either.
            return RenderShape.MODEL;
        }
        if (type == -1 || drawnByNobody(type)) return RenderShape.INVISIBLE;
        // 22 = chest: drawn entirely by the tile entity renderer.
        return type == 22 ? RenderShape.ENTITYBLOCK_ANIMATED : RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        // air and liquids are never targeted (1.7.10's canCollideCheck): a mod fluid (Thaumcraft's purifying fluid) broke at a click
        if (legacy.getMaterial() == Material.air || legacy.getMaterial().isLiquid()) return Shapes.empty();
        if (ownRaycast && context instanceof net.minecraft.world.phys.shapes.EntityCollisionContext entityContext
                && entityContext.getEntity() instanceof net.minecraft.world.entity.player.Player player && level instanceof net.minecraft.world.level.Level l) {
            VoxelShape part = targetedPart(l, pos, player);
            if (part != null) return part;
        }
        if (selectedBox && level instanceof LevelAccessor acc) {
            // IndustrialCraft 2's cables never set their block bounds (full blocks) and answer the selection box from their tile entity:
            // 1.7.10 outlined and ray traced that box (collisionRayTrace aside), here it is the shape.
            synchronized (legacy) {
                try {
                    AxisAlignedBB box = legacy.getSelectedBoundingBoxFromPool(world(acc), pos.getX(), pos.getY(), pos.getZ());
                    if (box != null) {
                        VoxelShape selected = Shapes.create(Math.max(0, box.minX - pos.getX()), Math.max(0, box.minY - pos.getY()), Math.max(0, box.minZ - pos.getZ()),
                                Math.min(1, box.maxX - pos.getX()), Math.min(1, box.maxY - pos.getY()), Math.min(1, box.maxZ - pos.getZ()));
                        // an empty selection box (Thaumcraft's aura nodes) is not drawn (see hidesOutline), but 1.7.10's ray traces (the player's
                        // crosshair too, so a wand's right-click reaches the node) still hit the block's bounds
                        if (!selected.isEmpty()) return selected;
                    }
                } catch (RuntimeException | LinkageError e) {
                    shapeFailure(e);
                }
            }
        }
        if (!dynamicBounds) {
            int m = meta(state);
            VoxelShape s = staticShapes[m];
            if (s == null) staticShapes[m] = s = boundsShape();
            return s;
        }
        // No world at all (a state cache built at resource load, e.g. MoreCulling's): legacy code that walks neighbours (Booze's grape vine) can loop forever on it
        if (!(level instanceof net.minecraft.world.level.LevelReader)) return Shapes.block();
        synchronized (legacy) {
            try {
                legacy.setBlockBoundsBasedOnState(BlockAccessView.of(level), pos.getX(), pos.getY(), pos.getZ());
                return boundsShape();
            } catch (RuntimeException | LinkageError e) {
                // Shapes are also computed without a world (state cache init, worldgen) where legacy code expects its
                // tile entity; a full block is the safe answer there.
                shapeFailure(e);
                return Shapes.block();
            }
        }
    }

    /**
     * What the player's crosshair targets in a multipart block: the part the block's own {@code collisionRayTrace} hits along the player's look (the bounds it leaves are the
     * part's), so a ray through the empty part of the cell reaches the block behind (a second wire is placed against a wall that already carries one). Empty when the ray meets
     * no part, null when the block cannot be asked (the ordinary shape then applies).
     */
    private VoxelShape targetedPart(net.minecraft.world.level.Level level, BlockPos pos, net.minecraft.world.entity.player.Player player) {
        var eye = player.getEyePosition();
        var look = player.getViewVector(1.0F);
        double reach = player.blockInteractionRange() + 1.0;
        var from = legacyconnector.v1_7_10.net.minecraft.util.Vec3.createVectorHelper(eye.x, eye.y, eye.z);
        var to = legacyconnector.v1_7_10.net.minecraft.util.Vec3.createVectorHelper(eye.x + look.x * reach, eye.y + look.y * reach, eye.z + look.z * reach);
        synchronized (legacy) {
            double x1 = legacy.getBlockBoundsMinX(), y1 = legacy.getBlockBoundsMinY(), z1 = legacy.getBlockBoundsMinZ();
            double x2 = legacy.getBlockBoundsMaxX(), y2 = legacy.getBlockBoundsMaxY(), z2 = legacy.getBlockBoundsMaxZ();
            try {
                var hit = legacy.collisionRayTrace(world(level), pos.getX(), pos.getY(), pos.getZ(), from, to);
                if (hit == null) return Shapes.empty();
                // 1.7.10 outlined the selection box asked for right after the ray trace; a block that answers one from its tile entity
                // (IC2's cables) leaves its own bounds at the full cube
                if (selectedBox) {
                    AxisAlignedBB box = legacy.getSelectedBoundingBoxFromPool(world(level), pos.getX(), pos.getY(), pos.getZ());
                    if (box != null) {
                        VoxelShape selected = Shapes.create(Math.max(0, box.minX - pos.getX()), Math.max(0, box.minY - pos.getY()), Math.max(0, box.minZ - pos.getZ()),
                                Math.min(1, box.maxX - pos.getX()), Math.min(1, box.maxY - pos.getY()), Math.min(1, box.maxZ - pos.getZ()));
                        if (!selected.isEmpty()) return selected;
                    }
                }
                double minX = legacy.getBlockBoundsMinX(), minY = legacy.getBlockBoundsMinY(), minZ = legacy.getBlockBoundsMinZ();
                double maxX = legacy.getBlockBoundsMaxX(), maxY = legacy.getBlockBoundsMaxY(), maxZ = legacy.getBlockBoundsMaxZ();
                if (maxX <= minX || maxY <= minY || maxZ <= minZ) return null;
                return Shapes.box(Math.max(0, minX), Math.max(0, minY), Math.max(0, minZ), Math.min(1, maxX), Math.min(1, maxY), Math.min(1, maxZ));
            } catch (RuntimeException | LinkageError e) {
                shapeFailure(e);
                return null;
            } finally {
                legacy.setBlockBounds((float) x1, (float) y1, (float) z1, (float) x2, (float) y2, (float) z2);
            }
        }
    }

    /** True when the block's legacy selection box is empty: the shape stays targetable (ray traces use the bounds) but no outline is drawn. */
    public boolean hidesOutline(BlockGetter level, BlockPos pos) {
        if (!selectedBox || !(level instanceof LevelAccessor acc)) return false;
        synchronized (legacy) {
            try {
                AxisAlignedBB box = legacy.getSelectedBoundingBoxFromPool(world(acc), pos.getX(), pos.getY(), pos.getZ());
                return box != null && (box.maxX - pos.getX() <= 0 || box.maxY - pos.getY() <= 0 || box.maxZ - pos.getZ() <= 0
                        || box.minX - pos.getX() >= 1 || box.minY - pos.getY() >= 1 || box.minZ - pos.getZ() >= 1
                        || box.maxX <= box.minX || box.maxY <= box.minY || box.maxZ <= box.minZ);
            } catch (RuntimeException | LinkageError e) {
                LegacyCall.failed("hidesOutline", legacy, e, null);
                return false;
            }
        }
    }

    /** Whether the block's bounds are its own for good: nothing moves them with the world. */
    public boolean staticBounds() {
        return !dynamicBounds && !ownRaycast;
    }

    private boolean reportedShapeFailure;

    private void shapeFailure(Throwable e) {
        LegacyCall.expectedFailure("shape", legacy, e, null);
        if (reportedShapeFailure) return;
        reportedShapeFailure = true;
        org.slf4j.LoggerFactory.getLogger("LegacyConnector/Blocks").debug("Legacy bounds of {} failed outside a world context: {}", legacy, e.toString());
    }

    private VoxelShape boundsShape() {
        double x1 = legacy.getBlockBoundsMinX(), y1 = legacy.getBlockBoundsMinY(), z1 = legacy.getBlockBoundsMinZ();
        double x2 = legacy.getBlockBoundsMaxX(), y2 = legacy.getBlockBoundsMaxY(), z2 = legacy.getBlockBoundsMaxZ();
        if (x1 <= 0 && y1 <= 0 && z1 <= 0 && x2 >= 1 && y2 >= 1 && z2 >= 1) return Shapes.block();
        if (x2 <= x1 || y2 <= y1 || z2 <= z1) return Shapes.empty();
        // taller than the block is allowed (fences stand 1.5 high): Botania's altar is 1.25 high and watches for items resting on its top
        return Shapes.box(Math.max(0, x1), Math.max(0, y1), Math.max(0, z1), Math.min(1, x2), Math.min(1.5, y2), Math.min(1, z2));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (!hasCollision) return Shapes.empty();
        if (collisionList && level instanceof LevelAccessor acc) {
            // Several boxes (machines, frames): collect what the legacy block adds for a mask around the block.
            java.util.List<Object> boxes = new java.util.ArrayList<>();
            AxisAlignedBB mask = AxisAlignedBB.getBoundingBox(pos.getX() - 1, pos.getY() - 1, pos.getZ() - 1, pos.getX() + 2, pos.getY() + 2, pos.getZ() + 2);
            synchronized (legacy) {
                try {
                    legacy.addCollisionBoxesToList(world(acc), pos.getX(), pos.getY(), pos.getZ(), mask, boxes, null);
                } catch (RuntimeException | LinkageError e) {
                    shapeFailure(e);
                    return Shapes.block();
                }
            }
            VoxelShape shape = Shapes.empty();
            for (Object o : boxes) {
                if (!(o instanceof AxisAlignedBB b)) continue;
                shape = Shapes.or(shape, Shapes.create(b.minX - pos.getX(), b.minY - pos.getY(), b.minZ - pos.getZ(),
                        b.maxX - pos.getX(), b.maxY - pos.getY(), b.maxZ - pos.getZ()));
            }
            return shape;
        }
        if (level instanceof LevelAccessor acc) {
            AxisAlignedBB box;
            synchronized (legacy) {
                try {
                    box = legacy.getCollisionBoundingBoxFromPool(world(acc), pos.getX(), pos.getY(), pos.getZ());
                } catch (RuntimeException | LinkageError e) {
                    shapeFailure(e);
                    return Shapes.block();
                }
            }
            if (box == null) return Shapes.empty();
            // 1.7.10 collided with flat (zero-thickness) boxes, a floor with nothing under it (Aether II's aerclouds); the modern
            // voxel shapes drop boxes thinner than 1e-7, so such a box gets a hair of thickness
            double x1 = box.minX - pos.getX(), y1 = box.minY - pos.getY(), z1 = box.minZ - pos.getZ();
            double x2 = box.maxX - pos.getX(), y2 = box.maxY - pos.getY(), z2 = box.maxZ - pos.getZ();
            if (x2 - x1 < 0.002 && x2 >= x1) x2 = x1 + 0.002;
            if (y2 - y1 < 0.002 && y2 >= y1) y2 = y1 + 0.002;
            if (z2 - z1 < 0.002 && z2 >= z1) z2 = z1 + 0.002;
            return Shapes.create(x1, y1, z1, x2, y2, z2);
        }
        return getShape(state, level, pos, context);
    }

    // ------------------------------------------------------------------ Forge hooks

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        try {
            return legacy.getFlammability(BlockAccessView.of(level), pos.getX(), pos.getY(), pos.getZ(),
                    legacyconnector.v1_7_10.net.minecraftforge.common.util.ForgeDirection.getOrientation(direction.get3DDataValue()));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("getFlammability", legacy, e, null);
            return 0;
        }
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        try {
            return legacy.getFireSpreadSpeed(BlockAccessView.of(level), pos.getX(), pos.getY(), pos.getZ(),
                    legacyconnector.v1_7_10.net.minecraftforge.common.util.ForgeDirection.getOrientation(direction.get3DDataValue()));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("getFireSpreadSpeed", legacy, e, null);
            return 0;
        }
    }

    @Override
    public boolean isFlammable(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return getFlammability(state, level, pos, direction) > 0;
    }

    @Override
    public boolean isLadder(BlockState state, LevelReader level, BlockPos pos, LivingEntity entity) {
        if (!ladder) return super.isLadder(state, level, pos, entity);
        try {
            return legacy.isLadder(BlockAccessView.of(level), pos.getX(), pos.getY(), pos.getZ(), (EntityLivingBase) EntityBridge.wrap(entity));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("isLadder", legacy, e, null);
            return false;
        }
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest,
            net.minecraft.world.level.material.FluidState fluid) {
        if (!customRemoval) return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
        try {
            return legacy.removedByPlayer(World.mcc$wrap(level), (EntityPlayer) EntityBridge.wrap(player), pos.getX(), pos.getY(), pos.getZ(), willHarvest);
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("onDestroyedByPlayer", legacy, e, null);
            return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
        }
    }

    @Override
    public net.neoforged.neoforge.common.util.TriState canSustainPlant(BlockState state, BlockGetter level, BlockPos pos, Direction facing,
            BlockState plant) {
        if (!sustainsPlants) return super.canSustainPlant(state, level, pos, facing, plant);
        legacyconnector.v1_7_10.net.minecraftforge.common.IPlantable plantable;
        if (plant.getBlock() instanceof LegacyBlockAdapter adapter) {
            if (!(adapter.legacy() instanceof legacyconnector.v1_7_10.net.minecraftforge.common.IPlantable p)) return super.canSustainPlant(state, level, pos, facing, plant);
            plantable = p;
        } else {
            // a modern plant (vanilla crops, saplings, flowers) on a legacy soil: the soil's rule answers for it as for a legacy plant of that kind
            plantable = ModernPlant.of(plant);
            if (plantable == null) return super.canSustainPlant(state, level, pos, facing, plant);
        }
        try {
            boolean ok = legacy.canSustainPlant(BlockAccessView.of(level), pos.getX(), pos.getY(), pos.getZ(),
                    legacyconnector.v1_7_10.net.minecraftforge.common.util.ForgeDirection.getOrientation(facing.get3DDataValue()), plantable);
            return ok ? net.neoforged.neoforge.common.util.TriState.TRUE : net.neoforged.neoforge.common.util.TriState.FALSE;
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("canSustainPlant", legacy, e, null);
            return net.neoforged.neoforge.common.util.TriState.DEFAULT;
        }
    }

    /** A modern plant block seen as the legacy {@code IPlantable} a soil's {@code canSustainPlant} asks about. */
    private static final class ModernPlant implements legacyconnector.v1_7_10.net.minecraftforge.common.IPlantable {
        private final BlockState plant;
        private final legacyconnector.v1_7_10.net.minecraftforge.common.EnumPlantType type;

        private ModernPlant(BlockState plant, legacyconnector.v1_7_10.net.minecraftforge.common.EnumPlantType type) {
            this.plant = plant;
            this.type = type;
        }

        static ModernPlant of(BlockState plant) {
            var block = plant.getBlock();
            if (block instanceof net.minecraft.world.level.block.NetherWartBlock) return new ModernPlant(plant, legacyconnector.v1_7_10.net.minecraftforge.common.EnumPlantType.Nether);
            if (block instanceof net.minecraft.world.level.block.CropBlock || block instanceof net.minecraft.world.level.block.StemBlock) {
                return new ModernPlant(plant, legacyconnector.v1_7_10.net.minecraftforge.common.EnumPlantType.Crop);
            }
            if (block instanceof net.minecraft.world.level.block.CactusBlock || block instanceof net.minecraft.world.level.block.DeadBushBlock) {
                return new ModernPlant(plant, legacyconnector.v1_7_10.net.minecraftforge.common.EnumPlantType.Desert);
            }
            if (block instanceof net.minecraft.world.level.block.SugarCaneBlock) return new ModernPlant(plant, legacyconnector.v1_7_10.net.minecraftforge.common.EnumPlantType.Beach);
            if (block instanceof net.minecraft.world.level.block.BushBlock) return new ModernPlant(plant, legacyconnector.v1_7_10.net.minecraftforge.common.EnumPlantType.Plains);
            return null;
        }

        @Override
        public legacyconnector.v1_7_10.net.minecraftforge.common.EnumPlantType getPlantType(legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess world, int x, int y, int z) {
            return type;
        }

        @Override
        public legacyconnector.v1_7_10.net.minecraft.block.Block getPlant(legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess world, int x, int y, int z) {
            return BlockBridge.legacyBlock(plant);
        }

        @Override
        public int getPlantMetadata(legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess world, int x, int y, int z) {
            return 0;
        }
    }

    @Override
    public void onBlockExploded(BlockState state, Level level, BlockPos pos, net.minecraft.world.level.Explosion explosion) {
        if (!customExplosion) {
            super.onBlockExploded(state, level, pos, explosion);
            return;
        }
        try {
            World world = World.mcc$wrap(level);
            var center = explosion.center();
            legacy.onBlockExploded(world, pos.getX(), pos.getY(), pos.getZ(),
                    new legacyconnector.v1_7_10.net.minecraft.world.Explosion(world, null, center.x, center.y, center.z, 4.0F));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("onBlockExploded", legacy, e, null);
            super.onBlockExploded(state, level, pos, explosion);
        }
    }

    @Override
    public float getEnchantPowerBonus(BlockState state, LevelReader level, BlockPos pos) {
        if (!enchantBonus || !(level instanceof LevelAccessor acc)) return super.getEnchantPowerBonus(state, level, pos);
        try {
            return legacy.getEnchantPowerBonus(world(acc), pos.getX(), pos.getY(), pos.getZ());
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("getEnchantPowerBonus", legacy, e, null);
            return 0.0F;
        }
    }

    // ------------------------------------------------------------------ drops

    @Override
    public boolean canHarvestBlock(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos, Player player) {
        if (customCanHarvest) {
            try {
                return legacy.canHarvestBlock(player(player), meta(state));
            } catch (RuntimeException | LinkageError e) {
                LegacyCall.failed("canHarvestBlock", legacy, e, null);
                // fall through to the default tool check
            }
        }
        return super.canHarvestBlock(state, level, pos, player);
    }

    @Override
    public void playerDestroy(Level level, Player player, BlockPos pos, BlockState state, net.minecraft.world.level.block.entity.BlockEntity be,
            net.minecraft.world.item.ItemStack tool) {
        if (customHarvest && level instanceof ServerLevel) {
            try {
                legacy.harvestBlock(World.mcc$wrap(level), (EntityPlayer) EntityBridge.wrap(player), pos.getX(), pos.getY(), pos.getZ(), meta(state));
                return;
            } catch (RuntimeException | LinkageError e) {
                LegacyCall.failed("playerDestroy", legacy, e, null);
                if (DROP_FAILURES.add(legacy.getClass())) org.slf4j.LoggerFactory.getLogger("LegacyConnector/Blocks").warn("harvestBlock of {} failed at {}; using the plain drops", legacy.getClass().getName(), pos, e);
            }
        }
        super.playerDestroy(level, player, pos, state, be, tool);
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
        World w = world(level);
        int meta = meta(state);
        Entity breaker = params.getOptionalParameter(LootContextParams.THIS_ENTITY);
        List<ItemStack> legacyDrops;
        if (silk && breaker instanceof Player p && legacy.canSilkHarvest(w, player(p), pos.getX(), pos.getY(), pos.getZ(), meta)) {
            legacyDrops = new ArrayList<>();
            ItemStack s = legacy.mcc$createStackedBlock(meta);
            if (s != null) legacyDrops.add(s);
        } else {
            try {
                legacyDrops = legacy.getDrops(w, pos.getX(), pos.getY(), pos.getZ(), meta, fortune);
            } catch (RuntimeException | LinkageError e) {
                LegacyCall.failed("getDrops", legacy, e, null);
                // drops asked for a block whose position holds something else (a Create contraption putting a RotaryCraft engine
                // back where another block now stands drops it there: its getDrops read the other block's tile entity and the
                // server crashed): the block itself
                if (DROP_FAILURES.add(legacy.getClass())) org.slf4j.LoggerFactory.getLogger("LegacyConnector/Blocks").warn("getDrops of {} failed at {}; dropping the block itself", legacy.getClass().getName(), pos, e);
                legacyDrops = new ArrayList<>();
                ItemStack s = legacy.mcc$createStackedBlock(meta);
                if (s != null) legacyDrops.add(s);
            }
        }
        List<net.minecraft.world.item.ItemStack> out = new ArrayList<>();
        if (legacyDrops != null) {
            for (ItemStack s : legacyDrops) if (s != null && s.mcc$count() > 0) out.add(s.mcc$modern());
        }
        return out;
    }

    @Override
    public net.minecraft.world.item.ItemStack getCloneItemStack(BlockState state, net.minecraft.world.phys.HitResult target, LevelReader level, BlockPos pos,
            Player player) {
        if (pickBlock && level instanceof LevelAccessor acc && target instanceof net.minecraft.world.phys.BlockHitResult hit) {
            try {
                World w = world(acc);
                var loc = hit.getLocation();
                var mop = new legacyconnector.v1_7_10.net.minecraft.util.MovingObjectPosition(pos.getX(), pos.getY(), pos.getZ(), hit.getDirection().get3DDataValue(),
                        legacyconnector.v1_7_10.net.minecraft.util.Vec3.createVectorHelper(loc.x, loc.y, loc.z));
                ItemStack picked = legacy.getPickBlock(mop, w, pos.getX(), pos.getY(), pos.getZ(), (EntityPlayer) EntityBridge.wrap(player));
                return picked == null ? net.minecraft.world.item.ItemStack.EMPTY : picked.mcc$modern();
            } catch (RuntimeException | LinkageError e) {
                LegacyCall.failed("getCloneItemStack", legacy, e, null);
                // fall through to the plain clone stack
            }
        }
        return super.getCloneItemStack(state, target, level, pos, player);
    }

    @Override
    public boolean isFireSource(BlockState state, net.minecraft.world.level.LevelReader level, BlockPos pos, net.minecraft.core.Direction side) {
        if (!fireSource || !(level instanceof LevelAccessor acc)) return super.isFireSource(state, level, pos, side);
        try {
            return legacy.isFireSource(world(acc), pos.getX(), pos.getY(), pos.getZ(), legacyconnector.v1_7_10.net.minecraftforge.common.util.ForgeDirection.mcc$of(side));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("isFireSource", legacy, e, null);
            return false;
        }
    }

    @Override
    public boolean canEntityDestroy(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos, net.minecraft.world.entity.Entity entity) {
        if (!entityDestroy) return super.canEntityDestroy(state, level, pos, entity);
        try {
            return legacy.canEntityDestroy(BlockAccessView.of(level), pos.getX(), pos.getY(), pos.getZ(), EntityBridge.wrap(entity));
        } catch (RuntimeException | LinkageError e) {
            LegacyCall.failed("canEntityDestroy", legacy, e, null);
            return true;
        }
    }

    /**
     * 1.4.7 to 1.6.4 pick block (the client's middle click): a block whose item has subtypes and whose mod says nothing of the pick damage
     * (no damageDropped, getDamageValue, idPicked or getPickBlock) is picked as the subtype of its own metadata. The base getDamageValue answers
     * damageDropped(meta), which is 0 for such a block, so every Forestry ore picked as apatite.
     */
    private boolean metadataPicks(legacyconnector.v1_7_10.net.minecraft.item.Item item) {
        if (!item.getHasSubtypes() || !(item instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemBlock)
                || legacyconnector.v1_7_10.net.minecraft.block.Block.getBlockFromItem(item) != legacy) return false;
        if (!legacyconnector.v1_6_4.net.minecraft.util.Ids.idEraClass(legacy.getClass())) return false;
        return !overrides(legacy, "damageDropped", int.class) && !overrides(legacy, "getDamageValue", World.class, int.class, int.class, int.class)
                && !overrides(legacy, "idPicked", World.class, int.class, int.class, int.class);
    }

    @Override
    public net.minecraft.world.item.ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        if (level instanceof LevelAccessor acc) {
            World w = world(acc);
            var item = legacy.getItem(w, pos.getX(), pos.getY(), pos.getZ());
            if (item != null) {
                int damage = legacy.getDamageValue(w, pos.getX(), pos.getY(), pos.getZ());
                if (damage == 0 && metadataPicks(item)) damage = w.getBlockMetadata(pos.getX(), pos.getY(), pos.getZ());
                return new ItemStack(item, 1, damage).mcc$modern();
            }
        }
        return super.getCloneItemStack(level, pos, state);
    }
}
