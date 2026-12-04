package org.kylepitcock.legacyconnector.v1_7_10.bridge;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound;
import legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntity;
import legacyconnector.v1_7_10.net.minecraft.world.World;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.kylepitcock.legacyconnector.core.registry.LegacyRegistrar;
import org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter;
import org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyBlockEntity;
import org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyEntityBlockAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Legacy tile entity id mappings and the single modern block entity type ({@code legacyconnector:legacy_tile_1_7_10}) that
 * hosts every legacy tile entity. One type suffices because the legacy class is recorded in the saved NBT.
 */
public final class TileEntityBridge {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/TileEntities");
    private static final Map<String, Class<? extends TileEntity>> BY_ID = new HashMap<>();
    private static final Map<Class<?>, String> IDS = new HashMap<>();
    private static BlockEntityType<LegacyBlockEntity> type;

    private TileEntityBridge() {}

    /** Prefix of the id a tile entity class gets when nothing registered it (see {@link #idOrFallback}). */
    private static final String FALLBACK = "mcc:";
    /** Class loaders of the registered tile entity classes: where a fallback id finds its class again after a restart. */
    private static final java.util.Set<ClassLoader> LOADERS = new java.util.LinkedHashSet<>();

    /**
     * Registers a tile entity class under {@code id} and answers the id it is saved under. 1.4.7 to 1.7.10 had one tile entity table, where a
     * second class for an id was a mod bug; a pack that holds two versions of a mod (both register the same name for different classes) or two mods
     * that picked the same name must still save both, so the later class gets {@code id@className}: the first keeps the plain id, as before.
     */
    public static synchronized String addMapping(Class<?> cls, String id) {
        String known = IDS.get(cls);
        if (id.equals(known)) return known;
        String use = id;
        if (BY_ID.containsKey(id) && BY_ID.get(id) != cls) {
            use = id + "@" + cls.getName();
            LOG.warn("Legacy tile entity id {} is taken by {}: {} saves as {}", id, BY_ID.get(id).getName(), cls.getName(), use);
            if (BY_ID.containsKey(use)) return use;
        }
        @SuppressWarnings("unchecked")
        Class<? extends TileEntity> te = (Class<? extends TileEntity>) cls;
        BY_ID.put(use, te);
        IDS.put(cls, use);
        if (cls.getClassLoader() != null) LOADERS.add(cls.getClassLoader());
        return use;
    }

    /**
     * The id a tile entity class is saved under: its registered one, else (a class nothing registered: a subclass a mod's block creates, a
     * registration that failed) {@code mcc:className}, which {@link #createAndLoad} resolves through the class loaders of the registered tiles. The game
     * threw here ("is missing a mapping"), which dropped the tile's data; this keeps it, and the id is a function of the class, so it survives a restart.
     */
    public static synchronized String idOrFallback(Class<?> cls) {
        String id = IDS.get(cls);
        if (id != null) return id;
        id = FALLBACK + cls.getName();
        LOG.warn("Legacy tile entity class {} has no registered id: it saves as {}", cls.getName(), id);
        @SuppressWarnings("unchecked")
        Class<? extends TileEntity> te = (Class<? extends TileEntity>) cls;
        BY_ID.put(id, te);
        IDS.put(cls, id);
        return id;
    }

    private static synchronized Class<? extends TileEntity> resolveFallback(String id) {
        if (!id.startsWith(FALLBACK)) return null;
        String name = id.substring(FALLBACK.length());
        java.util.List<ClassLoader> loaders = new java.util.ArrayList<>(LOADERS);
        loaders.add(Thread.currentThread().getContextClassLoader());
        for (ClassLoader l : loaders) {
            if (l == null) continue;
            try {
                Class<?> c = Class.forName(name, false, l);
                if (TileEntity.class.isAssignableFrom(c)) {
                    @SuppressWarnings("unchecked")
                    Class<? extends TileEntity> te = (Class<? extends TileEntity>) c;
                    BY_ID.put(id, te);
                    IDS.putIfAbsent(c, id);
                    return te;
                }
            } catch (ClassNotFoundException | LinkageError ignored) {
                // the next loader
            }
        }
        return null;
    }

    public static synchronized void addAlias(String alias, String id) {
        Class<? extends TileEntity> cls = BY_ID.get(id);
        if (cls != null) BY_ID.putIfAbsent(alias, cls);
    }

    public static synchronized String idOf(Class<?> cls) {
        return IDS.get(cls);
    }

    /** Creates a registered tile with its constructor defaults, before the mod's description packet supplies its client state. */
    public static TileEntity create(String id) {
        Class<? extends TileEntity> cls;
        synchronized (TileEntityBridge.class) {
            cls = BY_ID.get(id);
        }
        if (cls == null) cls = resolveFallback(id);
        if (cls == null) {
            LOG.warn("Skipping legacy tile entity with unknown id {}", id);
            return null;
        }
        try {
            var ctor = cls.getDeclaredConstructor();
            ctor.setAccessible(true);
            return ctor.newInstance();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LOG.error("Failed to create legacy tile entity {}", cls.getName(), e);
            return null;
        }
    }

    public static TileEntity createAndLoad(NBTTagCompound tag) {
        TileEntity te = create(tag.getString("id"));
        if (te == null) return null;
        try {
            te.readFromNBT(tag);
            return te;
        } catch (RuntimeException | LinkageError e) {
            LOG.error("Failed to load legacy tile entity {}", te.getClass().getName(), e);
            return null;
        }
    }

    public static BlockEntityType<LegacyBlockEntity> type() {
        return type;
    }

    /** Registers the host block entity type once all legacy blocks exist (end of legacy loading). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void registerType(List<LegacyBlockAdapter> adapters) {
        if (type != null) return;
        var blocks = adapters.stream().filter(a -> a instanceof LegacyEntityBlockAdapter).toArray(net.minecraft.world.level.block.Block[]::new);
        BlockEntityType<LegacyBlockEntity> built = BlockEntityType.Builder.of(LegacyBlockEntity::new, blocks).build(null);
        LegacyRegistrar.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("legacyconnector", "legacy_tile_1_7_10"),
                (BlockEntityType<?>) built);
        type = built;
    }

    /** Views of vanilla/modern block entities, kept per block entity so identity is stable for legacy code. */
    private static final Map<net.minecraft.world.level.block.entity.BlockEntity, TileEntity> VIEWS =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    static {
        org.kylepitcock.legacyconnector.core.ViewSweeper.register("1.7.10 block entity", VIEWS, org.kylepitcock.legacyconnector.core.ViewLiveness::blockEntityGone);
    }

    /**
     * The block entity at {@code pos}. Legacy generators probe for tile entities everywhere; a generation region warns
     * for every block that will have one but has none yet (hundreds of thousands of lines), so it asks the chunk and
     * only falls back to the region when the chunk holds pending data for the position.
     */
    static net.minecraft.world.level.block.entity.BlockEntity blockEntityAt(net.minecraft.world.level.LevelAccessor level, BlockPos pos) {
        if (level instanceof net.minecraft.server.level.WorldGenRegion region) {
            var chunk = region.getChunk(pos);
            var be = chunk.getBlockEntity(pos);
            if (be != null) return be;
            var pending = chunk.getBlockEntityNbt(pos);
            if (pending == null) return null;
            // the placeholder queued when an entity block was placed: build it here, as the region does, but quietly when
            // the legacy block has no tile entity for this metadata (the region warns: Thaumcraft's hilltop stones, IE ores)
            if ("DUMMY".equals(pending.getString("id"))) {
                var state = chunk.getBlockState(pos);
                if (!(state.getBlock() instanceof net.minecraft.world.level.block.EntityBlock eb)) return null;
                be = eb.newBlockEntity(pos, state);
                if (be != null) chunk.setBlockEntity(be);
                return be;
            }
            return region.getBlockEntity(pos);
        }
        // A tile entity invalidated while the server saves and stops (Galacticraft's wire network splitting) asks for its neighbours: the chunk
        // system no longer runs its load tasks then, and a blocking getChunk would never return (the server hung in "Saving worlds").
        if (level instanceof net.minecraft.server.level.ServerLevel server && !server.getServer().isRunning()) {
            var loaded = server.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            return loaded == null ? null : loaded.getBlockEntity(pos);
        }
        return level.getBlockEntity(pos);
    }

    public static TileEntity legacyAt(World world, BlockPos pos) {
        var be = blockEntityAt(world.mcc$level(), pos);
        if (be == null && world.mcc$level() instanceof net.minecraft.server.level.ServerLevel stopping && !stopping.getServer().isRunning()) return null;
        if (be == null && world.mcc$level() instanceof net.minecraft.world.level.Level live) {
            // 1.7.10's Chunk.func_150806_e creates the tile entity of a block that has one on the first request: a block's onBlockAdded asks for it
            // (ReactorCraft's steam line, many pipes) before the modern chunk has made the block entity
            var state = live.getBlockState(pos);
            if (state.getBlock() instanceof org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyEntityBlockAdapter a && state.hasBlockEntity()) {
                be = a.newBlockEntity(pos, state);
                if (be != null) live.setBlockEntity(be);
            }
        }
        if (be == null) return stateView(world, pos);
        if (be instanceof LegacyBlockEntity l) {
            TileEntity te = l.legacy(world);
            // A tile entity placed while a chunk is generated has no level yet: it lives in the world it was asked through.
            if (te != null && te.worldObj == null) {
                te.worldObj = world;
                te.xCoord = pos.getX();
                te.yCoord = pos.getY();
                te.zCoord = pos.getZ();
            }
            return te;
        }
        TileEntity view = VIEWS.computeIfAbsent(be, TileEntityBridge::view);
        if (view != null) {
            view.worldObj = world;
            view.xCoord = pos.getX();
            view.yCoord = pos.getY();
            view.zCoord = pos.getZ();
            if (view instanceof legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityChest chest) {
                chest.mcc$refresh();
                chest.numPlayersUsing = net.minecraft.world.level.block.entity.ChestBlockEntity.getOpenCount(world.mcc$level(), pos);
                linkDoubleChest(world, pos, chest);
            } else if (view instanceof legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntitySign sign) {
                sign.mcc$refresh();
            } else if (view instanceof legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityFurnace furnace) {
                furnace.mcc$refresh();
            }
        }
        return view;
    }

    /**
     * A modern double chest is two block entities of 27 slots, as 1.7.10's were two tile entities: the half that sits beside this one is
     * set in the matching {@code adjacentChest*} field, which is where Thaumcraft's golems (InventoryUtils.getDoubleChest) and other mods
     * look for the other half (without it they only ever saw one half).
     */
    private static void linkDoubleChest(World world, BlockPos pos, legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityChest chest) {
        chest.adjacentChestXNeg = chest.adjacentChestXPos = chest.adjacentChestZNeg = chest.adjacentChestZPos = null;
        chest.adjacentChestChecked = true;
        var level = world.mcc$level();
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof net.minecraft.world.level.block.ChestBlock)
                || state.getValue(net.minecraft.world.level.block.ChestBlock.TYPE) == net.minecraft.world.level.block.state.properties.ChestType.SINGLE) return;
        net.minecraft.core.Direction d = net.minecraft.world.level.block.ChestBlock.getConnectedDirection(state);
        BlockPos other = pos.relative(d);
        if (!(blockEntityAt(level, other) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity otherBe)) return;
        TileEntity v = VIEWS.computeIfAbsent(otherBe, TileEntityBridge::view);
        if (!(v instanceof legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityChest oc)) return;
        oc.worldObj = world;
        oc.xCoord = other.getX();
        oc.yCoord = other.getY();
        oc.zCoord = other.getZ();
        oc.mcc$refresh();
        switch (d) {
            case WEST -> chest.adjacentChestXNeg = oc;
            case EAST -> chest.adjacentChestXPos = oc;
            case NORTH -> chest.adjacentChestZNeg = oc;
            default -> chest.adjacentChestZPos = oc;
        }
    }

    /**
     * 1.7.10 note blocks and flower pots had tile entities; their modern blocks keep that state in the block itself. Legacy code
     * asking a live world for one gets a view over the block (a new one each time: it reads the block when made).
     */
    private static TileEntity stateView(World world, BlockPos pos) {
        var level = world.mcc$liveLevel();
        if (level == null) return null;
        var block = level.getBlockState(pos).getBlock();
        TileEntity view;
        if (block instanceof net.minecraft.world.level.block.NoteBlock) {
            view = new legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityNote(level, pos);
        } else if (block instanceof net.minecraft.world.level.block.FlowerPotBlock) {
            view = new legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityFlowerPot(level, pos);
        } else {
            return null;
        }
        view.worldObj = world;
        view.xCoord = pos.getX();
        view.yCoord = pos.getY();
        view.zCoord = pos.getZ();
        return view;
    }

    /** A legacy view over a vanilla or foreign block entity (a fresh one; the cached one is TileEntityBridge.legacyAt). */
    public static TileEntity viewOf(net.minecraft.world.level.block.entity.BlockEntity be) {
        return view(be);
    }

    private static TileEntity view(net.minecraft.world.level.block.entity.BlockEntity be) {
        TileEntity view = null;
        if (be instanceof net.minecraft.world.level.block.entity.SpawnerBlockEntity spawner) {
            view = new legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityMobSpawner(spawner);
        } else if (be instanceof net.minecraft.world.level.block.piston.PistonMovingBlockEntity moving) {
            view = new legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityPiston(moving);
        } else if (be instanceof net.minecraft.world.level.block.entity.HopperBlockEntity hopper) {
            view = new legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityHopper(hopper);
        } else if (be instanceof net.minecraft.world.level.block.entity.DispenserBlockEntity dispenser) {
            view = dispenser instanceof net.minecraft.world.level.block.entity.DropperBlockEntity
                    ? new legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityDropper(dispenser)
                    : new legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityDispenser(dispenser);
        } else if (be instanceof net.minecraft.world.level.block.entity.BeaconBlockEntity beacon) {
            view = new legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityBeacon(beacon);
        } else if (be instanceof net.minecraft.world.level.block.entity.SkullBlockEntity skull) {
            var head = new legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntitySkull();
            head.mcc$sync(skull);
            view = head;
        } else if (be instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) {
            view = new legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityChest(chest);
        } else if (be instanceof net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity furnace) {
            view = new legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityFurnace(furnace);
        } else if (be instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign) {
            view = new legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntitySign(sign);
        } else if (be instanceof net.minecraft.world.level.block.entity.CommandBlockEntity command) {
            view = new legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityCommandBlock(command);
        } else if (be instanceof net.minecraft.world.level.block.entity.BrewingStandBlockEntity stand) {
            view = new legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityBrewingStand(stand);
        } else if (be instanceof net.minecraft.world.level.block.entity.JukeboxBlockEntity jukebox) {
            view = new legacyconnector.v1_7_10.net.minecraft.block.BlockJukebox.TileEntityJukebox(jukebox);
        } else if (be instanceof net.minecraft.world.level.block.entity.EnchantingTableBlockEntity table) {
            view = new legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityEnchantmentTable(table);
        } else if (be instanceof net.minecraft.world.level.block.entity.ComparatorBlockEntity comparator) {
            view = new legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityComparator(comparator);
        } else if (be instanceof net.minecraft.world.Container c) {
            view = new VanillaInventoryTile(c);
        } else if (ModernCapabilityTile.offers(be)) {
            // another NeoForge mod's machine: legacy generators and pumps push into IEnergyHandler/IFluidHandler neighbours
            view = ModernCapabilityTile.of(be);
        }
        if (view != null) view.mcc$host = be;
        return view;
    }

    /** Called before legacy code changes the block at {@code pos}: writes back reflective edits to chest views. */
    public static void beforeBlockChange(World world, BlockPos pos) {
        var be = blockEntityAt(world.mcc$level(), pos);
        if (be == null) return;
        TileEntity view = VIEWS.get(be);
        if (view instanceof legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityChest chest) chest.mcc$flush();
        else if (view instanceof legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntitySign sign) sign.mcc$flush();
    }

    /** Legacy setBlock with the same block and another metadata: the tile entity refreshes as in 1.7.10 (setBlockMetadata does not). */
    public static void beforeSetBlock(World world, BlockPos pos, net.minecraft.world.level.block.state.BlockState next) {
        if (!(next.getBlock() instanceof org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter)) return;
        var current = world.mcc$level().getBlockState(pos);
        // the same legacy block: the same modern block or another flattened subtype block of it
        if (!org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter.sameFamily(current.getBlock(), next.getBlock())) return;
        var be = blockEntityAt(world.mcc$level(), pos);
        if (be instanceof LegacyBlockEntity l) {
            l.refreshForMeta(org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter.metaOf(current),
                    org.kylepitcock.legacyconnector.v1_7_10.adapter.LegacyBlockAdapter.metaOf(next));
        }

    }

    public static void setAt(World world, BlockPos pos, TileEntity te) {
        var be = blockEntityAt(world.mcc$level(), pos);
        if (be instanceof LegacyBlockEntity l) {
            l.replaceLegacy(te);
            if (te != null && te.worldObj == null) te.worldObj = world;
        } else if (te instanceof legacyconnector.v1_7_10.net.minecraft.tileentity.TileEntityPiston piston && world.mcc$level() != null
                && world.mcc$level().getBlockState(pos).getBlock() instanceof net.minecraft.world.level.block.piston.MovingPistonBlock) {
            // a mod's piston moving a block: the legacy moving piston becomes the modern one
            var level = world.mcc$level();
            var modern = piston.mcc$toModern(pos, level.getBlockState(pos));
            if (modern != null && modern != be && level instanceof net.minecraft.world.level.Level live) live.setBlockEntity(modern);
        } else if (te != null) {
            LOG.debug("Legacy setTileEntity at {} ignored: block there does not host legacy tile entities", pos);
        }
    }
}
