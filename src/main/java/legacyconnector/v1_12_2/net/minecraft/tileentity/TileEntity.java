package legacyconnector.v1_12_2.net.minecraft.tileentity;

import legacyconnector.v1_12_2.net.minecraft.block.Block;
import legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound;
import legacyconnector.v1_12_2.net.minecraft.util.EnumFacing;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import legacyconnector.v1_12_2.net.minecraftforge.common.capabilities.Capability;
import legacyconnector.v1_12_2.net.minecraftforge.common.capabilities.ICapabilityProvider;

/** A 1.12.2 tile entity, hosted by a modern block entity once it is placed. */
public abstract class TileEntity implements ICapabilityProvider {
    protected World world;
    protected BlockPos pos = BlockPos.ORIGIN;
    protected boolean tileEntityInvalid;
    /** The modern block entity hosting this tile entity. */
    public net.minecraft.world.level.block.entity.BlockEntity mcc$host;
    /**
     * Taken out of {@code World.tickableTileEntities}: 1.12 ticked only the tile entities in that list, and mods remove theirs to stop ticking
     * on one side (CoFH's TileCore.onLoad on the client, whose machines would otherwise run their recipes there too).
     */
    public volatile boolean mcc$untickable;

    public TileEntity() {
    }

    public World getWorld() {
        return world;
    }

    public void setWorld(World world) {
        this.world = world;
    }

    public boolean hasWorld() {
        return world != null;
    }

    public BlockPos getPos() {
        return pos;
    }

    public void setPos(BlockPos pos) {
        this.pos = pos.toImmutable();
    }

    /** Reads the position and Forge's custom data (mods call super first, then read their own keys). */
    public void readFromNBT(NBTTagCompound compound) {
        if (compound.hasKey("x") && compound.hasKey("y") && compound.hasKey("z")) {
            this.pos = new BlockPos(compound.getInteger("x"), compound.getInteger("y"), compound.getInteger("z"));
        }
        if (compound.hasKey("ForgeData", 10)) this.customTileData = compound.getCompoundTag("ForgeData");
        if (compound.hasKey("ForgeCaps", 10)) mcc$readCaps(compound.getCompoundTag("ForgeCaps"));
    }

    /** Writes the registered id, the position and Forge's custom data, as 1.12 did. */
    public NBTTagCompound writeToNBT(NBTTagCompound compound) {
        String id = org.kylepitcock.legacyconnector.v1_12_2.bridge.TileEntityBridge1122.nameOf(getClass());
        if (id != null) compound.setString("id", id);
        compound.setInteger("x", pos.getX());
        compound.setInteger("y", pos.getY());
        compound.setInteger("z", pos.getZ());
        if (customTileData != null) compound.setTag("ForgeData", customTileData);
        mcc$writeCaps(compound);
        return compound;
    }

    private NBTTagCompound customTileData;
    /** The block of this tile entity, cached (updateContainingBlockInfo clears it). */
    protected Block blockType;
    protected int blockMetadata = -1;
    /** Render boxes covering everything (beacons, big multiblock renderers). */
    public static final legacyconnector.v1_12_2.net.minecraft.util.math.AxisAlignedBB INFINITE_EXTENT_AABB = new legacyconnector.v1_12_2.net.minecraft.util.math.AxisAlignedBB(
            Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY,
            Double.POSITIVE_INFINITY);

    /** Forge: data other mods may attach to any tile entity, saved under "ForgeData". */
    public NBTTagCompound getTileData() {
        if (customTileData == null) customTileData = new NBTTagCompound();
        return customTileData;
    }

    /** A block event (chest lids, note blocks) arriving at the tile entity; true when it was handled. */
    public boolean receiveClientEvent(int id, int type) {
        return false;
    }

    public void updateContainingBlockInfo() {
        blockType = null;
        blockMetadata = -1;
    }

    public double getDistanceSq(double x, double y, double z) {
        double dx = pos.getX() + 0.5D - x;
        double dy = pos.getY() + 0.5D - y;
        double dz = pos.getZ() + 0.5D - z;
        return dx * dx + dy * dy + dz * dz;
    }

    public double getMaxRenderDistanceSquared() {
        return 4096.0D;
    }

    /** The box the renderer culls with: the block itself. */
    public legacyconnector.v1_12_2.net.minecraft.util.math.AxisAlignedBB getRenderBoundingBox() {
        return new legacyconnector.v1_12_2.net.minecraft.util.math.AxisAlignedBB(pos, pos.add(1, 1, 1));
    }

    public boolean shouldRenderInPass(int pass) {
        return pass == 0;
    }

    public boolean canRenderBreaking() {
        return false;
    }

    public boolean hasFastRenderer() {
        return false;
    }

    public boolean onlyOpsCanSetNbt() {
        return false;
    }

    public void onChunkUnloadForge() {
        onChunkUnload();
    }

    public boolean restrictNBTCopy() {
        return false;
    }

    public NBTTagCompound serializeNBT() {
        return writeToNBT(new NBTTagCompound());
    }

    public void deserializeNBT(NBTTagCompound nbt) {
        readFromNBT(nbt);
    }

    /** The registered name of a tile entity class. */
    public static legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation getKey(Class<? extends TileEntity> cls) {
        String name = org.kylepitcock.legacyconnector.v1_12_2.bridge.TileEntityBridge1122.nameOf(cls);
        return name == null ? null : new legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation(name);
    }

    /** A tile entity made from saved data by its "id" (null when the id is unknown). */
    public static TileEntity create(World world, NBTTagCompound compound) {
        var cls = org.kylepitcock.legacyconnector.v1_12_2.bridge.TileEntityBridge1122.classOf(compound.getString("id"));
        if (cls == null) return null;
        try {
            var ctor = cls.getDeclaredConstructor();
            ctor.setAccessible(true);
            TileEntity te = ctor.newInstance();
            te.setWorld(world);
            te.readFromNBT(compound);
            return te;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/TileEntities").warn("Could not create the tile entity {}: {}", compound.getString("id"), e.toString());
            return null;
        }
    }

    public NBTTagCompound getUpdateTag() {
        return writeToNBT(new NBTTagCompound());
    }

    public void handleUpdateTag(NBTTagCompound tag) {
        readFromNBT(tag);
    }

    /** The packet that tells clients about this tile entity when it changes; none by default (the update tag is sent). */
    public legacyconnector.v1_12_2.net.minecraft.network.play.server.SPacketUpdateTileEntity getUpdatePacket() {
        return null;
    }

    /** Receives the packet {@link #getUpdatePacket} made, on the client. */
    public void onDataPacket(legacyconnector.v1_12_2.net.minecraft.network.NetworkManager net,
            legacyconnector.v1_12_2.net.minecraft.network.play.server.SPacketUpdateTileEntity pkt) {
    }

    public void markDirty() {
        if (mcc$host != null) mcc$host.setChanged();
    }

    public Block getBlockType() {
        if (blockType == null && mcc$host != null) blockType = org.kylepitcock.legacyconnector.v1_12_2.bridge.StatesBridge1122.legacyBlock(mcc$host.getBlockState());
        return blockType;
    }

    public int getBlockMetadata() {
        if (mcc$host == null) return blockMetadata < 0 ? 0 : blockMetadata;
        var modern = mcc$host.hasLevel() ? mcc$host.getLevel().getBlockState(mcc$host.getBlockPos()) : mcc$host.getBlockState();
        var state = org.kylepitcock.legacyconnector.v1_12_2.bridge.StatesBridge1122.toLegacy(modern);
        var block = state == null ? null : state.getBlock();
        blockMetadata = block == null ? 0 : block.getMetaFromState(state);
        return blockMetadata;
    }

    public boolean isInvalid() {
        return tileEntityInvalid;
    }

    public void invalidate() {
        this.tileEntityInvalid = true;
    }

    public void validate() {
        this.tileEntityInvalid = false;
    }

    public void onLoad() {
    }

    public void onChunkUnload() {
    }

    public boolean shouldRefresh(World world, BlockPos pos, legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState oldState,
            legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }

    /** The name shown for this tile entity (container titles); none for plain tile entities. */
    public legacyconnector.v1_12_2.net.minecraft.util.text.ITextComponent getDisplayName() {
        return null;
    }

    /** Structure placement turned the block: tile entities that store directions turn them too. */
    public void rotate(legacyconnector.v1_12_2.net.minecraft.util.Rotation rotationIn) {
    }

    public void mirror(legacyconnector.v1_12_2.net.minecraft.util.Mirror mirrorIn) {
    }

    /** Sets the world while the tile entity is created (before it is added; chunk loading). */
    protected void setWorldCreate(World worldIn) {
        this.world = worldIn;
    }

    /** 1.12's tile entity logger (mods fetch it by reflection or method handle to report load failures). */
    private static final org.apache.logging.log4j.Logger LOGGER = org.apache.logging.log4j.LogManager.getLogger();

    /** Vanilla's own registration of a tile entity class under a name. */
    public static void register(String id, Class<? extends TileEntity> clazz) {
        if (id == null || clazz == null) return;
        REGISTRY.putObject(new legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation(id), clazz);
    }

    /** Tile entity classes by id. Mods that put into it directly (instead of {@link #register}) register the class too. */
    public static final legacyconnector.v1_12_2.net.minecraft.util.registry.RegistryNamespaced<legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation, Class<? extends TileEntity>> REGISTRY =
            new legacyconnector.v1_12_2.net.minecraft.util.registry.RegistryNamespaced<>() {
                @Override
                public synchronized void putObject(legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation key, Class<? extends TileEntity> value) {
                    if (key == null || value == null) return;
                    super.putObject(key, value);
                    org.kylepitcock.legacyconnector.v1_12_2.bridge.TileEntityBridge1122.registerClass(value, key.toString());
                }
            };

    /** Places a legacy view of a game block entity at its world and position (see {@code TileViews1122}). */
    public void mcc$bind(World worldIn, BlockPos posIn, net.minecraft.world.level.block.entity.BlockEntity host) {
        this.world = worldIn;
        this.pos = posIn;
        this.mcc$host = host;
    }

    // ------------------------------------------------------------------ capabilities

    /** What AttachCapabilitiesEvent attached (Forge gathered it in the constructor; here on first use). Null until then. */
    private volatile java.util.Map<legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation, ICapabilityProvider> mcc$caps;

    /**
     * Posts {@code AttachCapabilitiesEvent<TileEntity>} once and returns what handlers attached. Mods attach capabilities to tile entities
     * this way (OpenComputers' network node: without it, cases, screens and cables never found each other's nodes and did not connect).
     */
    private java.util.Map<legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation, ICapabilityProvider> mcc$caps() {
        var caps = mcc$caps;
        if (caps != null) return caps;
        synchronized (this) {
            if (mcc$caps != null) return mcc$caps;
            caps = new java.util.LinkedHashMap<>();
            var bus = legacyconnector.v1_12_2.net.minecraftforge.common.MinecraftForge.EVENT_BUS;
            if (bus.mcc$hasListeners(legacyconnector.v1_12_2.net.minecraftforge.event.AttachCapabilitiesEvent.class)) {
                legacyconnector.v1_12_2.net.minecraftforge.fml.relauncher.Side side = world == null ? null
                        : world.isRemote ? legacyconnector.v1_12_2.net.minecraftforge.fml.relauncher.Side.CLIENT
                        : legacyconnector.v1_12_2.net.minecraftforge.fml.relauncher.Side.SERVER;
                var previousSide = legacyconnector.v1_12_2.net.minecraftforge.fml.common.FMLCommonHandler.mcc$enterEffectiveSide(side);
                try {
                    var event = new legacyconnector.v1_12_2.net.minecraftforge.event.AttachCapabilitiesEvent<>(TileEntity.class, this);
                    bus.post(event);
                    caps.putAll(event.getCapabilities());
                } catch (RuntimeException | LinkageError e) {
                    org.slf4j.LoggerFactory.getLogger("LegacyConnector/TileEntities").warn("Attaching capabilities to {} failed: {}", getClass().getName(), e.toString());
                } finally {
                    legacyconnector.v1_12_2.net.minecraftforge.fml.common.FMLCommonHandler.mcc$restoreEffectiveSide(previousSide);
                }
            }
            mcc$caps = caps;
            return caps;
        }
    }

    @Override
    public boolean hasCapability(Capability<?> capability, EnumFacing facing) {
        if (capability == null) return false;
        for (ICapabilityProvider p : mcc$caps().values()) {
            if (p.hasCapability(capability, facing)) return true;
        }
        return false;
    }

    @Override
    public <T> T getCapability(Capability<T> capability, EnumFacing facing) {
        if (capability == null) return null;
        for (ICapabilityProvider p : mcc$caps().values()) {
            T t = p.getCapability(capability, facing);
            if (t != null) return t;
        }
        return null;
    }

    /** Writes the serializable attached capabilities under "ForgeCaps" (1.12 layout). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private void mcc$writeCaps(NBTTagCompound compound) {
        var attached = mcc$caps();
        if (attached.isEmpty()) return;
        NBTTagCompound caps = new NBTTagCompound();
        attached.forEach((key, p) -> {
            if (!(p instanceof legacyconnector.v1_12_2.net.minecraftforge.common.util.INBTSerializable s)) return;
            try {
                var nbt = s.serializeNBT();
                if (nbt != null) caps.setTag(key.toString(), (legacyconnector.v1_12_2.net.minecraft.nbt.NBTBase) nbt);
            } catch (RuntimeException | LinkageError e) {
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/TileEntities").warn("Saving capability {} of {} failed: {}", key, getClass().getName(), e.toString());
            }
        });
        if (!caps.getKeySet().isEmpty()) compound.setTag("ForgeCaps", caps);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void mcc$readCaps(NBTTagCompound caps) {
        mcc$caps().forEach((key, p) -> {
            if (!(p instanceof legacyconnector.v1_12_2.net.minecraftforge.common.util.INBTSerializable s) || !caps.hasKey(key.toString())) return;
            try {
                s.deserializeNBT(caps.getTag(key.toString()));
            } catch (RuntimeException | LinkageError e) {
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/TileEntities").warn("Loading capability {} of {} failed: {}", key, getClass().getName(), e.toString());
            }
        });
    }

    /** Adds the tile entity's name and its block to a crash report section. */
    public void addInfoToCrashReport(legacyconnector.v1_12_2.net.minecraft.crash.CrashReportCategory reportCategory) {
        reportCategory.addDetail("Name", () -> getKey(getClass()) + " // " + getClass().getCanonicalName());
        if (world != null) {
            legacyconnector.v1_12_2.net.minecraft.crash.CrashReportCategory.addBlockInfo(reportCategory, pos, getBlockType(), getBlockMetadata());
            reportCategory.addDetail("Actual block", () -> String.valueOf(world.getBlockState(pos)));
        }
    }
}
