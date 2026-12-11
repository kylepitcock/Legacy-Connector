package legacyconnector.v1_12_2.net.minecraft.entity.item;

import legacyconnector.v1_12_2.net.minecraft.entity.Entity;
import legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound;
import legacyconnector.v1_12_2.net.minecraft.world.World;

/**
 * 1.12.2 boat. A view (and {@code new EntityBoat(world, x, y, z)}) is a modern boat: type, damage, hurt time and direction, paddles read
 * and change the modern one, which floats and steers as usual. A mod's subclass keeps the 1.12 state and gets the parts of the 1.12 boat it
 * inherits: boarding, a solid hull, floating, gliding and the rider's paddling.
 */
public class EntityBoat extends Entity {
    private float mcc$damage;
    private int mcc$timeSinceHit;
    private int mcc$forwardDirection = 1;
    private Type mcc$type = Type.OAK;
    private final boolean[] mcc$paddles = new boolean[2];
    @Deprecated
    public Status status;
    @Deprecated
    public Status previousStatus;
    public float outOfControlTicks;
    public float[] paddlePositions = new float[2];
    // the 1.12 boat's private state: subclasses that tune the boat (IC2's) reach it by reflection and need the fields to exist
    private float momentum;
    private double lastYd;
    private double waterLevel;
    private float boatGlide;
    private float deltaRotation;
    private boolean leftInputDown;
    private boolean rightInputDown;
    private boolean forwardInputDown;
    private boolean backInputDown;

    public EntityBoat(World world) {
        super(world);
        preventEntitySpawning = true;
        setSize(1.375F, 0.5625F);
    }

    public EntityBoat(World world, double x, double y, double z) {
        this(world);
        setPosition(x, y, z);
        mcc$set$motionX(this, 0.0D);
        mcc$set$motionY(this, 0.0D);
        mcc$set$motionZ(this, 0.0D);
        mcc$set$prevPosX(this, x);
        mcc$set$prevPosY(this, y);
        mcc$set$prevPosZ(this, z);
    }

    protected EntityBoat(net.minecraft.world.entity.Entity modern) {
        super(modern);
    }

    private static final java.lang.reflect.Method MCC$TICK_LERP = mcc$method(net.minecraft.world.entity.vehicle.Boat.class, "tickLerp");
    private static final java.lang.reflect.Method MCC$CONTROL = mcc$method(net.minecraft.world.entity.vehicle.Boat.class, "controlBoat");
    private static final java.lang.reflect.Method MCC$FLOAT = mcc$method(net.minecraft.world.entity.vehicle.Boat.class, "floatBoat");

    private boolean mcc$invoke(java.lang.reflect.Method method) {
        var b = mcc$boat();
        if (b == null || method == null) return false;
        try {
            method.invoke(b);
            return true;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    /** Steps towards the position and rotation the server sent (client interpolation of the modern boat). */
    protected void tickLerp() {
        mcc$invoke(MCC$TICK_LERP);
    }

    /** Applies the paddling input of the controlling passenger (the modern boat's controls). */
    protected void controlBoat() {
        if (mcc$invoke(MCC$CONTROL) || !mcc$hosted() || !(mcc$entity.getControllingPassenger() instanceof net.minecraft.world.entity.LivingEntity rider)) return;
        boolean forward = rider.zza > 0.1F;
        boolean back = rider.zza < -0.1F;
        boolean left = rider.xxa > 0.1F;
        boolean right = rider.xxa < -0.1F;
        float thrust = 0.0F;
        if (left) mcc$turn -= 1.0F;
        if (right) mcc$turn += 1.0F;
        if (right != left && !forward && !back) thrust += 0.005F;
        float yaw = mcc$get$rotationYaw(this) + mcc$turn;
        mcc$set$rotationYaw(this, yaw);
        if (forward) thrust += 0.04F;
        if (back) thrust -= 0.005F;
        mcc$set$motionX(this, mcc$get$motionX(this) + Math.sin(-yaw * Math.PI / 180.0D) * thrust);
        mcc$set$motionZ(this, mcc$get$motionZ(this) + Math.cos(yaw * Math.PI / 180.0D) * thrust);
        setPaddleState(right && !left || forward, left && !right || forward);
    }

    /** Buoyancy, gravity and drag of the boat for its status (in water, under water, on land, in air). */
    protected void updateMotion() {
        if (mcc$invoke(MCC$FLOAT) || mcc$entity == null) return;
        double surface = mcc$waterSurface();
        boolean afloat = surface > mcc$entity.getY();
        float drag = afloat ? 0.9F : mcc$get$onGround(this) ? Math.max(0.3F, Math.min(0.98F, getBoatGlide())) * 0.91F : 0.9F;
        mcc$set$motionX(this, mcc$get$motionX(this) * drag);
        mcc$set$motionZ(this, mcc$get$motionZ(this) * drag);
        mcc$turn *= drag;
        double motionY = mcc$get$motionY(this) + (hasNoGravity() ? 0.0D : -0.04D);
        if (afloat) {
            double submerged = (surface - mcc$entity.getY()) / Math.max(0.1F, mcc$entity.getBbHeight());
            motionY = (motionY + Math.min(1.0D, submerged) * 0.0615D) * 0.75D;
        }
        mcc$set$motionY(this, motionY);
    }

    private net.minecraft.world.entity.vehicle.Boat mcc$boat() {
        return !mcc$hosted() && mcc$entity instanceof net.minecraft.world.entity.vehicle.Boat b ? b : null;
    }

    public static Status mcc$get$status(EntityBoat e) {
        return e.mcc$base$getBoatStatus();
    }

    public static void mcc$set$status(EntityBoat e, Status v) {
    }

    public static Status mcc$get$previousStatus(EntityBoat e) {
        return e.mcc$base$getBoatStatus();
    }

    public static void mcc$set$previousStatus(EntityBoat e, Status v) {
    }

    @Override
    protected void entityInit() {
    }

    /** How far the boat turns per tick (the paddling's momentum). */
    private float mcc$turn;

    @Override
    public void onUpdate() {
        var m = mcc$entity;
        if (!mcc$hosted() || m == null) {
            super.onUpdate();
            return;
        }
        if (getTimeSinceHit() > 0) setTimeSinceHit(getTimeSinceHit() - 1);
        if (getDamageTaken() > 0.0F) setDamageTaken(getDamageTaken() - 1.0F);
        super.onUpdate();
        // as the modern boat: the side that steers it (the rider's client, else the server) moves it, the other follows
        if (!m.isControlledByLocalInstance()) {
            m.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            return;
        }
        updateMotion();
        if (m.level().isClientSide && m.getControllingPassenger() != null) controlBoat();
        move(legacyconnector.v1_12_2.net.minecraft.entity.MoverType.SELF, mcc$get$motionX(this), mcc$get$motionY(this), mcc$get$motionZ(this));
    }

    @Override
    public boolean processInitialInteract(legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer player,
            legacyconnector.v1_12_2.net.minecraft.util.EnumHand hand) {
        if (!mcc$hosted() || player == null || player.isSneaking()) return false;
        if (!mcc$entity.level().isClientSide) player.startRiding(this);
        return true;
    }

    @Override
    public legacyconnector.v1_12_2.net.minecraft.util.math.AxisAlignedBB getCollisionBoundingBox() {
        return getEntityBoundingBox();
    }

    @Override
    public legacyconnector.v1_12_2.net.minecraft.util.math.AxisAlignedBB getCollisionBox(Entity other) {
        return other != null && other.canBePushed() ? other.getEntityBoundingBox() : null;
    }

    @Override
    public void updatePassenger(Entity passenger) {
        if (!mcc$hosted() || passenger == null || passenger.mcc$entity == null) {
            super.updatePassenger(passenger);
            return;
        }
        passenger.mcc$entity.setPos(mcc$entity.getX(), mcc$entity.getY() + getMountedYOffset() + passenger.getYOffset(), mcc$entity.getZ());
        passenger.mcc$entity.setYRot(passenger.mcc$entity.getYRot() + mcc$turn);
        applyYawToEntity(passenger);
    }

    /** The height of the water the hull sits in, or negative infinity out of water. */
    private double mcc$waterSurface() {
        var m = mcc$entity;
        var level = m.level();
        var box = m.getBoundingBox();
        double surface = Double.NEGATIVE_INFINITY;
        var pos = new net.minecraft.core.BlockPos.MutableBlockPos();
        for (int x = net.minecraft.util.Mth.floor(box.minX); x <= net.minecraft.util.Mth.floor(box.maxX); x++) {
            for (int y = net.minecraft.util.Mth.floor(box.minY - 0.001D); y <= net.minecraft.util.Mth.floor(box.maxY); y++) {
                for (int z = net.minecraft.util.Mth.floor(box.minZ); z <= net.minecraft.util.Mth.floor(box.maxZ); z++) {
                    var fluid = level.getFluidState(pos.set(x, y, z));
                    if (fluid.is(net.minecraft.tags.FluidTags.WATER)) surface = Math.max(surface, y + fluid.getHeight(level, pos));
                }
            }
        }
        return surface;
    }

    @Override
    protected boolean canTriggerWalking() {
        return false;
    }

    @Override
    public boolean canBeCollidedWith() {
        return !mcc$get$isDead(this);
    }

    @Override
    public boolean canBePushed() {
        return true;
    }

    @Override
    public double getMountedYOffset() {
        return -0.1D;
    }

    @Override
    public legacyconnector.v1_12_2.net.minecraft.util.SoundCategory getSoundCategory() {
        return legacyconnector.v1_12_2.net.minecraft.util.SoundCategory.NEUTRAL;
    }

    public void setDamageTaken(float damage) {
        var b = mcc$boat();
        if (b != null) b.setDamage(damage);
        mcc$damage = damage;
    }

    public float getDamageTaken() {
        var b = mcc$boat();
        return b != null ? b.getDamage() : mcc$damage;
    }

    public void setTimeSinceHit(int time) {
        var b = mcc$boat();
        if (b != null) b.setHurtTime(time);
        mcc$timeSinceHit = time;
    }

    public int getTimeSinceHit() {
        var b = mcc$boat();
        return b != null ? b.getHurtTime() : mcc$timeSinceHit;
    }

    public void setForwardDirection(int direction) {
        var b = mcc$boat();
        if (b != null) b.setHurtDir(direction);
        mcc$forwardDirection = direction;
    }

    public int getForwardDirection() {
        var b = mcc$boat();
        return b != null ? b.getHurtDir() : mcc$forwardDirection;
    }

    public void setBoatType(Type type) {
        if (type == null) return;
        var b = mcc$boat();
        if (b != null) b.setVariant(type.mcc$modern());
        mcc$type = type;
    }

    public Type getBoatType() {
        var b = mcc$boat();
        return b != null ? Type.mcc$of(b.getVariant()) : mcc$type;
    }

    public void setPaddleState(boolean left, boolean right) {
        var b = mcc$boat();
        if (b != null) b.setPaddleState(left, right);
        mcc$paddles[0] = left;
        mcc$paddles[1] = right;
    }

    /** How far a paddle has turned, interpolated between ticks (0 when it is not rowing). */
    public float getRowingTime(int paddle, float partialTicks) {
        return getPaddleState(paddle)
                ? (float) legacyconnector.v1_12_2.net.minecraft.util.math.MathHelper.clampedLerp(paddlePositions[paddle] - 0.39269909262657166D, paddlePositions[paddle], partialTicks)
                : 0.0F;
    }

    public boolean getPaddleState(int side) {
        var b = mcc$boat();
        return b != null ? b.getPaddleState(side) : mcc$paddles[side];
    }

    public Status getBoatStatus() {
        return mcc$base$getBoatStatus();
    }

    /** The value of {@link #getBoatStatus()}, for the phantom field accessor (mods override the getter to read the field). */
    private Status mcc$base$getBoatStatus() {
        var m = mcc$entity;
        if (m == null) return Status.ON_LAND;
        if (m.isUnderWater()) return m.level().getFluidState(m.blockPosition().above()).isSource() ? Status.UNDER_WATER : Status.UNDER_FLOWING_WATER;
        if (m.isInWater()) return Status.IN_WATER;
        return m.onGround() ? Status.ON_LAND : Status.IN_AIR;
    }


    /** The boat item of its wood. */
    public legacyconnector.v1_12_2.net.minecraft.item.Item getItemBoat() {
        String name = switch (getBoatType()) {
            case SPRUCE -> "spruce_boat";
            case BIRCH -> "birch_boat";
            case JUNGLE -> "jungle_boat";
            case ACACIA -> "acacia_boat";
            case DARK_OAK -> "dark_oak_boat";
            default -> "boat";
        };
        return legacyconnector.v1_12_2.net.minecraft.item.Item.getByNameOrId("minecraft:" + name);
    }

    protected legacyconnector.v1_12_2.net.minecraft.util.SoundEvent getPaddleSound() {
        Status s = getBoatStatus();
        var sound = s == Status.IN_WATER || s == Status.UNDER_WATER || s == Status.UNDER_FLOWING_WATER ? net.minecraft.sounds.SoundEvents.BOAT_PADDLE_WATER
                : s == Status.ON_LAND ? net.minecraft.sounds.SoundEvents.BOAT_PADDLE_LAND : null;
        return org.kylepitcock.legacyconnector.v1_12_2.entity.Sounds1122.legacy(sound);
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound tag) {
        if (mcc$boat() == null) tag.setString("Type", getBoatType().getName());
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound tag) {
        if (mcc$boat() == null && tag.hasKey("Type", 8)) setBoatType(Type.getTypeFromString(tag.getString("Type")));
    }

    /** Where the boat is: in or under water, on land, in the air. */
    public enum Status {
        IN_WATER, UNDER_WATER, UNDER_FLOWING_WATER, ON_LAND, IN_AIR
    }

    /** The 1.12 boat woods (metadata = the planks' metadata). */
    public enum Type {
        OAK(0, "oak"), SPRUCE(1, "spruce"), BIRCH(2, "birch"), JUNGLE(3, "jungle"), ACACIA(4, "acacia"), DARK_OAK(5, "dark_oak");

        private final int metadata;
        private final String name;

        Type(int metadata, String name) {
            this.metadata = metadata;
            this.name = name;
        }

        public String getName() {
            return name;
        }

        public int getMetadata() {
            return metadata;
        }

        @Override
        public String toString() {
            return name;
        }

        public static Type byId(int id) {
            return id < 0 || id >= values().length ? OAK : values()[id];
        }

        public static Type getTypeFromString(String name) {
            for (Type t : values()) if (t.name.equals(name)) return t;
            return OAK;
        }

        public net.minecraft.world.entity.vehicle.Boat.Type mcc$modern() {
            return net.minecraft.world.entity.vehicle.Boat.Type.byName(name);
        }

        public static Type mcc$of(net.minecraft.world.entity.vehicle.Boat.Type modern) {
            return modern == null ? OAK : getTypeFromString(modern.getName());
        }
    }

    /** The average slipperiness of the blocks the boat's underside touches (how far it glides on ice and land). */
    public float getBoatGlide() {
        var m = mcc$entity;
        var level = m == null ? null : m.level();
        if (level == null) return 0.0F;
        var box = m.getBoundingBox();
        var lower = new net.minecraft.world.phys.AABB(box.minX, box.minY - 0.001D, box.minZ, box.maxX, box.minY, box.maxZ);
        int x0 = net.minecraft.util.Mth.floor(lower.minX) - 1;
        int x1 = net.minecraft.util.Mth.ceil(lower.maxX) + 1;
        int y0 = net.minecraft.util.Mth.floor(lower.minY) - 1;
        int y1 = net.minecraft.util.Mth.ceil(lower.maxY) + 1;
        int z0 = net.minecraft.util.Mth.floor(lower.minZ) - 1;
        int z1 = net.minecraft.util.Mth.ceil(lower.maxZ) + 1;
        float sum = 0.0F;
        int n = 0;
        var pos = new net.minecraft.core.BlockPos.MutableBlockPos();
        for (int x = x0; x < x1; ++x) {
            for (int z = z0; z < z1; ++z) {
                for (int y = y0; y < y1; ++y) {
                    pos.set(x, y, z);
                    var state = level.getBlockState(pos);
                    if (state.isAir() || !net.minecraft.world.phys.shapes.Shapes.joinIsNotEmpty(state.getCollisionShape(level, pos).move(x, y, z),
                            net.minecraft.world.phys.shapes.Shapes.create(lower), net.minecraft.world.phys.shapes.BooleanOp.AND)) continue;
                    sum += state.getFriction(level, pos, m);
                    ++n;
                }
            }
        }
        return n == 0 ? 0.0F : sum / n;
    }

    /** Turns a passenger the way the boat turns (a rider cannot swing further than 105 degrees from the bow). */
    protected void applyYawToEntity(Entity entityToUpdate) {
        if (entityToUpdate == null) return;
        float yaw = mcc$get$rotationYaw(this);
        float diff = legacyconnector.v1_12_2.net.minecraft.util.math.MathHelper.wrapDegrees(mcc$get$rotationYaw(entityToUpdate) - yaw);
        float clamped = legacyconnector.v1_12_2.net.minecraft.util.math.MathHelper.clamp(diff, -105.0F, 105.0F);
        float change = clamped - diff;
        mcc$set$prevRotationYaw(entityToUpdate, mcc$get$prevRotationYaw(entityToUpdate) + change);
        mcc$set$rotationYaw(entityToUpdate, mcc$get$rotationYaw(entityToUpdate) + change);
        entityToUpdate.setRotationYawHead(mcc$get$rotationYaw(entityToUpdate));
    }
}
