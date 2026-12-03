package legacyconnector.v1_7_10.net.minecraft.entity.passive;

import legacyconnector.v1_7_10.net.minecraft.entity.EntityAgeable;
import legacyconnector.v1_7_10.net.minecraft.world.World;

/** 1.7.10 wolf: angry is bit 2 of watcher slot 16, collar colour is slot 20. */
public class EntityWolf extends EntityTameable {
    /** View of a modern vanilla mob (mods test and cast vanilla mobs against this class). */
    public EntityWolf(net.minecraft.world.entity.LivingEntity modern) {
        super(modern);
    }

    public EntityWolf(World world) {
        super(world);
        setSize(0.6F, 0.8F);
        mcc$vanillaTasks();
    }

    /** The AI of the 1.7.10 constructor: mods' subclasses inherit it (and some look the tasks up to replace them). */
    private void mcc$vanillaTasks() {
        tasks.addTask(2, aiSit);
        tasks.addTask(1, new legacyconnector.v1_7_10.net.minecraft.entity.ai.EntityAISwimming(this));
        tasks.addTask(3, new legacyconnector.v1_7_10.net.minecraft.entity.ai.EntityAILeapAtTarget(this, 0.4F));
        tasks.addTask(4, new legacyconnector.v1_7_10.net.minecraft.entity.ai.EntityAIAttackOnCollide(this, 1.0D, true));
        tasks.addTask(5, new legacyconnector.v1_7_10.net.minecraft.entity.ai.EntityAIFollowOwner(this, 1.0D, 10.0F, 2.0F));
        tasks.addTask(6, new legacyconnector.v1_7_10.net.minecraft.entity.ai.EntityAIMate(this, 1.0D));
        tasks.addTask(7, new legacyconnector.v1_7_10.net.minecraft.entity.ai.EntityAIWander(this, 1.0D));
        tasks.addTask(8, new legacyconnector.v1_7_10.net.minecraft.entity.ai.EntityAIBeg(this, 8.0F));
        tasks.addTask(9, new legacyconnector.v1_7_10.net.minecraft.entity.ai.EntityAIWatchClosest(this, legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer.class, 8.0F));
        tasks.addTask(9, new legacyconnector.v1_7_10.net.minecraft.entity.ai.EntityAILookIdle(this));
        targetTasks.addTask(1, new legacyconnector.v1_7_10.net.minecraft.entity.ai.EntityAIOwnerHurtByTarget(this));
        targetTasks.addTask(2, new legacyconnector.v1_7_10.net.minecraft.entity.ai.EntityAIOwnerHurtTarget(this));
        targetTasks.addTask(3, new legacyconnector.v1_7_10.net.minecraft.entity.ai.EntityAIHurtByTarget(this, true));
        targetTasks.addTask(4, new legacyconnector.v1_7_10.net.minecraft.entity.ai.EntityAITargetNonTamed(this, EntitySheep.class, 200, false));
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(legacyconnector.v1_7_10.net.minecraft.entity.SharedMonsterAttributes.maxHealth).setBaseValue(8.0D);
        getEntityAttribute(legacyconnector.v1_7_10.net.minecraft.entity.SharedMonsterAttributes.movementSpeed).setBaseValue(0.30000001192092896D);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataWatcher.addObject(18, 0.0F);
        dataWatcher.addObject(19, (byte) 0);
        dataWatcher.addObject(20, (byte) 1);
    }

    @Override
    public EntityAgeable createChild(EntityAgeable mate) {
        return new EntityWolf(mcc$world());
    }

    /** The angle of the wolf's tail: raised while it is tame and healthy, drooping as its health falls; stiff when wild. */
    public float getTailRotation() {
        if (isAngry()) return 1.5393804F;
        return isTamed() ? (0.55F - (20.0F - getHealth()) * 0.02F) * (float) Math.PI : 0.62831855F;
    }

    public boolean isAngry() {
        if (mcc$entity instanceof net.minecraft.world.entity.animal.Wolf w && !mcc$hosted()) return w.isAngry();
        return (dataWatcher.getWatchableObjectByte(16) & 2) != 0;
    }

    public void setAngry(boolean angry) {
        byte flags = dataWatcher.getWatchableObjectByte(16);
        dataWatcher.updateObject(16, (byte) (angry ? flags | 2 : flags & -3));
    }

    public int getCollarColor() {
        if (mcc$entity instanceof net.minecraft.world.entity.animal.Wolf w && !mcc$hosted()) return w.getCollarColor().getId();
        return dataWatcher.getWatchableObjectByte(20) & 15;
    }

    public void setCollarColor(int color) {
        dataWatcher.updateObject(20, (byte) (color & 15));
    }

    /** Begging: tilts its head at a player holding food (watcher slot 19; a modern wolf's own "interested" flag). */
    public void func_70918_i(boolean begging) {
        if (mcc$entity instanceof net.minecraft.world.entity.animal.Wolf w && !mcc$hosted()) w.setIsInterested(begging);
        else dataWatcher.updateObject(19, (byte) (begging ? 1 : 0));
    }

    public boolean func_70922_bv() {
        if (mcc$entity instanceof net.minecraft.world.entity.animal.Wolf w && !mcc$hosted()) return w.isInterested();
        return dataWatcher.getWatchableObjectByte(19) == 1;
    }

    /** 1.7.10: the task AI (mods' subclasses inherit it: their walking speed follows the move helper). */
    @Override
    public boolean isAIEnabled() {
        return true;
    }

    /** The head tilt (radians) of a wolf begging for food. */
    public float getInterestedAngle(float partialTicks) {
        if (mcc$entity instanceof net.minecraft.world.entity.animal.Wolf w && !mcc$hosted()) return w.getHeadRollAngle(partialTicks);
        return 0.0F;
    }

    /** The roll (radians) of a body part while the wolf shakes itself dry; {@code offset} delays the part. */
    public float getShakeAngle(float partialTicks, float offset) {
        if (mcc$entity instanceof net.minecraft.world.entity.animal.Wolf w && !mcc$hosted()) return w.getBodyRollAngle(partialTicks, offset);
        return 0.0F;
    }

    /** Whether the wolf is shaking itself dry. */
    public boolean getWolfShaking() {
        if (mcc$entity instanceof net.minecraft.world.entity.animal.Wolf w && !mcc$hosted()) return w.getBodyRollAngle(1.0F, 0.0F) != 0.0F;
        return false;
    }

    /** How dark the wet fur is drawn (1 dry). */
    public float getShadingWhileShaking(float partialTicks) {
        if (mcc$entity instanceof net.minecraft.world.entity.animal.Wolf w && !mcc$hosted()) return w.getWetShade(partialTicks);
        return 1.0F;
    }
}
