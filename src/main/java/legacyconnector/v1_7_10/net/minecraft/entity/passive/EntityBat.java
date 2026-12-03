package legacyconnector.v1_7_10.net.minecraft.entity.passive;

import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.entity.SharedMonsterAttributes;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound;
import legacyconnector.v1_7_10.net.minecraft.util.ChunkCoordinates;
import legacyconnector.v1_7_10.net.minecraft.util.DamageSource;
import legacyconnector.v1_7_10.net.minecraft.util.MathHelper;
import legacyconnector.v1_7_10.net.minecraft.world.World;

/**
 * 1.7.10 bat: the hanging flag is bit 0 of watcher slot 16. It flies from random point to random point near itself and hangs
 * under solid blocks until a player comes close; mods' bats extend it and rely on that flight (Hardcore Ender Expansion's
 * vampire bats stood still).
 */
public class EntityBat extends EntityAmbientCreature {
    private ChunkCoordinates spawnPosition;

    /** View of a modern vanilla mob (mods test and cast vanilla mobs against this class). */
    public EntityBat(net.minecraft.world.entity.LivingEntity modern) {
        super(modern);
    }

    public EntityBat(World world) {
        super(world);
        setSize(0.5F, 0.9F);
        setIsBatHanging(true);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataWatcher.addObject(16, (byte) 0);
    }

    public boolean getIsBatHanging() {
        return (dataWatcher.getWatchableObjectByte(16) & 1) != 0;
    }

    public void setIsBatHanging(boolean hanging) {
        byte flags = dataWatcher.getWatchableObjectByte(16);
        dataWatcher.updateObject(16, (byte) (hanging ? flags | 1 : flags & -2));
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.maxHealth).setBaseValue(6.0D);
    }

    @Override
    public boolean isAIEnabled() {
        return true;
    }

    @Override
    protected float getSoundVolume() {
        return 0.1F;
    }

    @Override
    protected float getSoundPitch() {
        return super.getSoundPitch() * 0.95F;
    }

    @Override
    protected String getLivingSound() {
        return getIsBatHanging() && rand.nextInt(4) != 0 ? null : "mob.bat.idle";
    }

    @Override
    protected String getHurtSound() {
        return "mob.bat.hurt";
    }

    @Override
    protected String getDeathSound() {
        return "mob.bat.death";
    }

    @Override
    public boolean canBePushed() {
        return false;
    }

    @Override
    protected void collideWithEntity(Entity other) {
    }

    @Override
    protected void collideWithNearbyEntities() {
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (getIsBatHanging()) {
            mcc$set$motionX(this, 0.0D);
            mcc$set$motionY(this, 0.0D);
            mcc$set$motionZ(this, 0.0D);
            mcc$set$posY(this, MathHelper.floor_double(mcc$get$posY(this)) + 1.0D - mcc$get$height(this));
        } else {
            mcc$set$motionY(this, mcc$get$motionY(this) * 0.6000000238418579D);
        }
    }

    @Override
    protected void updateAITasks() {
        super.updateAITasks();
        World world = mcc$world();
        int x = MathHelper.floor_double(mcc$get$posX(this));
        int y = (int) mcc$get$posY(this);
        int z = MathHelper.floor_double(mcc$get$posZ(this));
        if (getIsBatHanging()) {
            if (!world.getBlock(x, y + 1, z).isNormalCube()) {
                setIsBatHanging(false);
                world.playAuxSFXAtEntity(null, 1015, (int) mcc$get$posX(this), y, (int) mcc$get$posZ(this), 0);
            } else {
                if (rand.nextInt(200) == 0) mcc$set$rotationYawHead(this, rand.nextInt(360));
                if (world.getClosestPlayerToEntity(this, 4.0D) != null) {
                    setIsBatHanging(false);
                    world.playAuxSFXAtEntity(null, 1015, (int) mcc$get$posX(this), y, (int) mcc$get$posZ(this), 0);
                }
            }
            return;
        }
        if (spawnPosition != null && (!world.isAirBlock(spawnPosition.posX, spawnPosition.posY, spawnPosition.posZ) || spawnPosition.posY < 1)) {
            spawnPosition = null;
        }
        if (spawnPosition == null || rand.nextInt(30) == 0
                || spawnPosition.getDistanceSquared((int) mcc$get$posX(this), y, (int) mcc$get$posZ(this)) < 4.0F) {
            spawnPosition = new ChunkCoordinates((int) mcc$get$posX(this) + rand.nextInt(7) - rand.nextInt(7), y + rand.nextInt(6) - 2,
                    (int) mcc$get$posZ(this) + rand.nextInt(7) - rand.nextInt(7));
        }
        double dx = spawnPosition.posX + 0.5D - mcc$get$posX(this);
        double dy = spawnPosition.posY + 0.1D - mcc$get$posY(this);
        double dz = spawnPosition.posZ + 0.5D - mcc$get$posZ(this);
        double mx = mcc$get$motionX(this) + (Math.signum(dx) * 0.5D - mcc$get$motionX(this)) * 0.10000000149011612D;
        double mz = mcc$get$motionZ(this) + (Math.signum(dz) * 0.5D - mcc$get$motionZ(this)) * 0.10000000149011612D;
        mcc$set$motionX(this, mx);
        mcc$set$motionY(this, mcc$get$motionY(this) + (Math.signum(dy) * 0.699999988079071D - mcc$get$motionY(this)) * 0.10000000149011612D);
        mcc$set$motionZ(this, mz);
        float heading = (float) (Math.atan2(mz, mx) * 180.0D / Math.PI) - 90.0F;
        float turn = MathHelper.wrapAngleTo180_float(heading - mcc$get$rotationYaw(this));
        mcc$set$moveForward(this, 0.5F);
        mcc$set$rotationYaw(this, mcc$get$rotationYaw(this) + turn);
        if (rand.nextInt(100) == 0 && world.getBlock(x, y + 1, z).isNormalCube()) setIsBatHanging(true);
    }

    @Override
    protected boolean canTriggerWalking() {
        return false;
    }

    @Override
    protected void fall(float distance) {
    }

    @Override
    protected void updateFallState(double y, boolean onGround) {
    }

    @Override
    public boolean doesEntityNotTriggerPressurePlate() {
        return true;
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (isEntityInvulnerable()) return false;
        if (!mcc$world().isRemote && getIsBatHanging()) setIsBatHanging(false);
        return super.attackEntityFrom(source, amount);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        dataWatcher.updateObject(16, tag.getByte("BatFlags"));
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setByte("BatFlags", dataWatcher.getWatchableObjectByte(16));
    }
}
