package org.kylepitcock.legacyconnector.v1_7_10.entity;

import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.entity.IEntityWithComplexSpawn;
import org.kylepitcock.legacyconnector.v1_7_10.bridge.EntityBridge;

/** Host of a non-living legacy entity (projectiles, orbs, special items, ...). */
public class LegacyEntityHost extends net.minecraft.world.entity.Entity implements LegacyHost, IEntityWithComplexSpawn {
    static final EntityDataAccessor<CompoundTag> WATCHER = SynchedEntityData.defineId(LegacyEntityHost.class, EntityDataSerializers.COMPOUND_TAG);

    private Entity legacy;
    private float width = -1.0F;
    private float height = -1.0F;

    public LegacyEntityHost(EntityType<? extends LegacyEntityHost> type, Level level, Entity adopted) {
        super(type, level);
        if (adopted != null) {
            legacy = adopted;
        } else {
            Class<?> cls = LegacyHosts.classFor(type);
            if (cls != null) legacy = LegacyHosts.construct(cls, this, level);
        }
        if (legacy != null) {
            EntityBridge.bind(legacy, this);
            if (!level.isClientSide()) entityData.set(WATCHER, legacy.mcc$dataWatcher().mcc$toTag());
        }
    }

    /** 1.7.10 mods set {@code isImmuneToFire = true} on the entity (Witchery's Elle wades into lava); the modern type is fire immune only by its builder. */
    @Override
    public boolean fireImmune() {
        return (legacy != null && legacy.isImmuneToFire) || super.fireImmune();
    }

    @Override
    public float maxUpStep() {
        return legacy != null ? legacy.mcc$localStepHeight() : super.maxUpStep();
    }

    @Override
    public Entity mcc$legacy() {
        return legacy;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(WATCHER, new CompoundTag());
    }

    @Override
    public void mcc$syncWatcher(CompoundTag values) {
        entityData.set(WATCHER, values);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (accessor == WATCHER && legacy != null && level().isClientSide()) legacy.mcc$dataWatcher().mcc$fromTag(entityData.get(WATCHER));
    }

    private boolean notifyingDead;

    @Override
    public void remove(net.minecraft.world.entity.Entity.RemovalReason reason) {
        legacyconnector.v1_7_10.net.minecraft.entity.EntityTracker.mcc$noteRemoved(legacy, level());
        super.remove(reason);
        if (level() != null && level().isClientSide()) notifyClientRemoved();
    }

    /** 1.7.10's WorldClient.removeEntityFromWorld called entity.setDead(), where entities stop looping sounds and client helpers. */
    void notifyClientRemoved() {
        if (legacy == null || notifyingDead) return;
        notifyingDead = true;
        try {
            legacy.setDead();
        } catch (RuntimeException | LinkageError ignored) {
        } finally {
            notifyingDead = false;
        }
    }

    // ------------------------------------------------------------------ ticking

    @Override
    public void tick() {
        if (legacy == null) {
            if (!level().isClientSide()) discard();
            return;
        }
        try {
            legacy.onUpdate();
            failedTicks = 0;
        } catch (RuntimeException | LinkageError e) {
            if (LegacyHosts.tickFailed(this, legacy.getClass(), e, ++failedTicks)) discard();
        }
    }

    private int failedTicks;

    private static final ThreadLocal<Boolean> NAMING = ThreadLocal.withInitial(() -> false);

    @Override
    protected net.minecraft.network.chat.Component getTypeName() {
        var name = LegacyHosts.displayName(getType());
        if (name != null) return name;
        // an entity no mod registered under a name (a visual trail spawned straight into the world): the legacy name or class, not the shared type's raw key
        if (legacy != null) {
            // the shim's default getCommandSenderName asks this entity for its name again: answer the class on that re-entry (a StackOverflowError otherwise)
            String own = null;
            if (!NAMING.get()) {
                NAMING.set(true);
                try { own = legacy.getCommandSenderName(); } catch (RuntimeException ignored) { } finally { NAMING.set(false); }
            }
            if (own != null && !own.isBlank() && !own.startsWith("entity.")) return net.minecraft.network.chat.Component.literal(own);
            return net.minecraft.network.chat.Component.literal(legacy.getClass().getSimpleName());
        }
        return super.getTypeName();
    }

    @Override
    public void mcc$superTick() {
        super.tick();
    }

    @Override
    public void baseTick() {
        if (legacy == null) super.baseTick();
        else legacy.onEntityUpdate();
    }

    @Override
    public void mcc$superBaseTick() {
        super.baseTick();
    }

    // ------------------------------------------------------------------ damage and interaction

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (legacy == null) return false;
        return legacy.attackEntityFrom(legacyconnector.v1_7_10.net.minecraft.util.DamageSource.mcc$wrap(source), amount);
    }

    @Override
    public boolean mcc$superHurt(DamageSource source, float amount) {
        return super.hurt(source, amount);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (legacy == null || hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        var p = (legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer) EntityBridge.wrap(player);
        return legacy.interactFirst(p) ? InteractionResult.sidedSuccess(level().isClientSide()) : InteractionResult.PASS;
    }

    /** Entity events from World.setEntityState (a TNT cart priming on the client); modern non-living entities have none of their own. */
    @Override
    public void handleEntityEvent(byte id) {
        if (legacy != null) legacy.handleHealthUpdate(id);
        else super.handleEntityEvent(id);
    }

    /** Legacy carts push and are pushed by their own rule (EntityMinecart.applyEntityCollision). */
    @Override
    public void push(net.minecraft.world.entity.Entity other) {
        if (legacy instanceof legacyconnector.v1_7_10.net.minecraft.entity.item.EntityMinecart) {
            var wrapped = EntityBridge.wrap(other);
            if (wrapped != null) legacy.applyEntityCollision(wrapped);
        } else {
            super.push(other);
        }
    }

    @Override
    public void playerTouch(Player player) {
        if (legacy != null) legacy.onCollideWithPlayer((legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer) EntityBridge.wrap(player));
    }

    @Override
    public boolean isPickable() {
        if (legacy == null) return false;
        // an entity no mod registered under a name is a visual effect (iChunUtil's trails, spawned straight into the world): never a target
        // for the crosshair, Jade or projectiles unless its class says otherwise itself
        if (LegacyHosts.displayName(getType()) == null && !declaresCollision(legacy.getClass())) return false;
        return legacy.canBeCollidedWith();
    }

    private static final java.util.Map<Class<?>, Boolean> DECLARES_COLLISION = new java.util.concurrent.ConcurrentHashMap<>();

    /** True when the mod's own class (not the shim's Entity) defines {@code canBeCollidedWith}. */
    private static boolean declaresCollision(Class<?> c) {
        return DECLARES_COLLISION.computeIfAbsent(c, k -> {
            for (Class<?> x = k; x != null && x != Object.class; x = x.getSuperclass()) {
                if (x.getName().startsWith("legacyconnector.")) return false;
                try {
                    x.getDeclaredMethod("canBeCollidedWith");
                    return true;
                } catch (NoSuchMethodException ignored) {
                    // keep looking up the mod's own hierarchy
                }
            }
            return false;
        });
    }

    @Override
    public boolean isAttackable() {
        return isPickable() && super.isAttackable();
    }

    /**
     * A legacy entity class the client cannot construct (no {@code (World)} constructor, as the mod's own update and render hook entities have) was
     * never tracked in 1.4.7 either: only registered mod entities were sent. Sending it made the client fail to build it and log an error per spawn
     * (Xycraft's multiblock hooks). An unregistered subclass of a vanilla entity was sent as that vanilla entity (a mod's fireball without a
     * {@code (World)} constructor), so a fallback type is sent when the client can build the class or such a superclass, and only for classes the old
     * tracker knew ({@link LegacyHosts#sentToClients}).
     */
    @Override
    public boolean broadcastToPlayer(net.minecraft.server.level.ServerPlayer player) {
        return (legacy == null || (LegacyHosts.isFallback(getType())
                ? LegacyHosts.sentToClients(legacy.getClass()) && LegacyHosts.clientClass(legacy.getClass()) != null : SPAWNABLE.get(legacy.getClass())))
                && super.broadcastToPlayer(player);
    }

    private static final ClassValue<Boolean> SPAWNABLE = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> cls) {
            try {
                cls.getDeclaredConstructor(legacyconnector.v1_7_10.net.minecraft.world.World.class);
                return true;
            } catch (NoSuchMethodException e) {
                return false;
            }
        }
    };

    @Override
    public boolean isPushable() {
        return legacy != null && legacy.canBePushed();
    }

    // ------------------------------------------------------------------ falling, the void, lightning, riding

    private final LegacyHookState hooks = new LegacyHookState();

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        if (legacy == null || hooks.inFall) return super.causeFallDamage(distance, multiplier, source);
        return hooks.fall(legacy, distance, multiplier, source);
    }

    @Override
    public void mcc$superFall(float distance) {
        hooks.superFall(distance, (d, m, s) -> super.causeFallDamage(d, m, s), damageSources().fall());
    }

    @Override
    protected void onBelowWorld() {
        if (legacy == null) super.onBelowWorld();
        else legacy.mcc$kill();
    }

    @Override
    public void mcc$superKill() {
        super.onBelowWorld();
    }

    @Override
    public void thunderHit(net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.LightningBolt bolt) {
        if (legacy == null) super.thunderHit(level, bolt);
        else legacy.onStruckByLightning(LegacyHookState.wrapBolt(bolt));
    }

    @Override
    public void mcc$superThunderHit(net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.LightningBolt bolt) {
        super.thunderHit(level, bolt);
    }

    @Override
    protected void positionRider(net.minecraft.world.entity.Entity passenger, net.minecraft.world.entity.Entity.MoveFunction callback) {
        if (legacy != null && LegacyHookState.customRider(legacy)) legacy.updateRiderPosition();
        else super.positionRider(passenger, callback);
    }

    @Override
    public void mcc$superPositionRider(net.minecraft.world.entity.Entity passenger) {
        super.positionRider(passenger, net.minecraft.world.entity.Entity::setPos);
    }

    @Override
    public void rideTick() {
        if (legacy != null && LegacyHosts.overrides(legacy.getClass(), "updateRidden")) legacy.updateRidden();
        else super.rideTick();
    }

    @Override
    public void mcc$superRideTick() {
        super.rideTick();
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
        if (legacy != null && LegacyHookState.customLerp(legacy)) legacy.setPositionAndRotation2(x, y + legacy.mcc$yShift(), z, yaw, pitch, steps);
        else super.lerpTo(x, y, z, yaw, pitch, steps);
    }

    /**
     * Client: the server's velocity packet. 1.7.10 delivered it through setVelocity, which interpolating projectiles override
     * (they keep the packet's velocity next to the interpolated position and restore it on every position update).
     */
    @Override
    public void lerpMotion(double x, double y, double z) {
        if (legacy != null && LegacyHosts.overrides(legacy.getClass(), "setVelocity", double.class, double.class, double.class)) legacy.setVelocity(x, y, z);
        else super.lerpMotion(x, y, z);
    }

    @Override
    public void mcc$superLerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
        super.lerpTo(x, y, z, yaw, pitch, steps);
    }

    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        if (legacy != null && LegacyHookState.customStepSound(legacy)) {
            legacy.mcc$playStepSound(pos.getX(), pos.getY(), pos.getZ(), org.kylepitcock.legacyconnector.v1_7_10.bridge.BlockBridge.legacyBlock(state));
        } else {
            super.playStepSound(pos, state);
        }
    }

    @Override
    public boolean isPushedByFluid() {
        if (legacy != null && LegacyHosts.overrides(legacy.getClass(), "isPushedByWater")) return legacy.isPushedByWater();
        return super.isPushedByFluid();
    }

    // ------------------------------------------------------------------ size

    @Override
    public void mcc$setSize(float width, float height) {
        if (width == this.width && height == this.height) return;
        this.width = width;
        this.height = height;
        refreshDimensions();
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return width > 0 ? EntityDimensions.scalable(width, height) : super.getDimensions(pose);
    }

    // ------------------------------------------------------------------ saving and spawn data

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (legacy != null && !LegacyHosts.bareTag(tag)) {
            try {
                legacy.mcc$readEntityFromNBT(new NBTTagCompound(tag));
                legacy.mcc$loadExtended(new NBTTagCompound(tag));
            } catch (RuntimeException | LinkageError e) {
                LegacyHosts.nbtFailure(this, "reading", e);
            }
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (legacy != null) {
            // a throwing writeEntityToNBT must not fail the chunk save: the last good legacy keys are saved instead
            lastGoodNbt = org.kylepitcock.legacyconnector.core.NbtSaveGuard.guardInPlace(tag, lastGoodNbt, () -> {
                legacy.mcc$writeEntityToNBT(new NBTTagCompound(tag));
                legacy.mcc$saveExtended(new NBTTagCompound(tag));
            }, legacy, net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(getType()), blockPosition().toShortString());
        }
    }

    /** The legacy keys of this entity's last successful save (see NbtSaveGuard). */
    private CompoundTag lastGoodNbt;

    @Override
    public void writeSpawnData(RegistryFriendlyByteBuf buf) {
        LegacySpawnData.write(this, legacy, buf);
    }

    @Override
    public void readSpawnData(RegistryFriendlyByteBuf buf) {
        Entity read = LegacySpawnData.read(this, legacy, buf);
        if (legacy == null && read != null) {
            legacy = read;
            EntityBridge.bind(legacy, this);
        }
    }
}
