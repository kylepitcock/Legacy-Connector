package legacyconnector.v1_7_10.net.minecraft.entity.passive;

import java.util.Random;
import legacyconnector.v1_7_10.net.minecraft.entity.EntityAgeable;
import legacyconnector.v1_7_10.net.minecraft.world.World;

/** 1.7.10 sheep state: fleece colour (low four bits) and the sheared flag (bit 16) in watcher slot 16. */
public class EntitySheep extends EntityAnimal implements legacyconnector.v1_7_10.net.minecraftforge.common.IShearable {
    public static final float[][] fleeceColorTable = {{1.0F, 1.0F, 1.0F}, {0.85F, 0.5F, 0.2F}, {0.7F, 0.3F, 0.85F}, {0.4F, 0.6F, 0.85F}, {0.9F, 0.9F, 0.2F},
            {0.5F, 0.8F, 0.1F}, {0.95F, 0.5F, 0.65F}, {0.3F, 0.3F, 0.3F}, {0.6F, 0.6F, 0.6F}, {0.3F, 0.5F, 0.6F}, {0.5F, 0.25F, 0.7F}, {0.2F, 0.3F, 0.7F},
            {0.4F, 0.3F, 0.2F}, {0.4F, 0.5F, 0.2F}, {0.6F, 0.2F, 0.2F}, {0.1F, 0.1F, 0.1F}};

    /** View of a modern vanilla mob (mods test and cast vanilla mobs against this class). */
    public EntitySheep(net.minecraft.world.entity.LivingEntity modern) {
        super(modern);
    }

    public EntitySheep(World world) {
        super(world);
        setSize(0.9F, 1.3F);
        mcc$vanillaTasks();
    }

    /** The AI of the 1.7.10 constructor: mods' subclasses inherit it (and some look the tasks up to replace them). */
    private void mcc$vanillaTasks() {
        tasks.addTask(0, new legacyconnector.v1_7_10.net.minecraft.entity.ai.EntityAISwimming(this));
        tasks.addTask(1, new legacyconnector.v1_7_10.net.minecraft.entity.ai.EntityAIPanic(this, 1.25D));
        tasks.addTask(2, new legacyconnector.v1_7_10.net.minecraft.entity.ai.EntityAIMate(this, 1.0D));
        tasks.addTask(3, new legacyconnector.v1_7_10.net.minecraft.entity.ai.EntityAITempt(this, 1.1D, legacyconnector.v1_7_10.net.minecraft.init.Items.wheat, false));
        tasks.addTask(5, new legacyconnector.v1_7_10.net.minecraft.entity.ai.EntityAIEatGrass(this));
        tasks.addTask(4, new legacyconnector.v1_7_10.net.minecraft.entity.ai.EntityAIFollowParent(this, 1.1D));
        tasks.addTask(6, new legacyconnector.v1_7_10.net.minecraft.entity.ai.EntityAIWander(this, 1.0D));
        tasks.addTask(7, new legacyconnector.v1_7_10.net.minecraft.entity.ai.EntityAIWatchClosest(this, legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer.class, 6.0F));
        tasks.addTask(8, new legacyconnector.v1_7_10.net.minecraft.entity.ai.EntityAILookIdle(this));
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(legacyconnector.v1_7_10.net.minecraft.entity.SharedMonsterAttributes.maxHealth).setBaseValue(8.0D);
        getEntityAttribute(legacyconnector.v1_7_10.net.minecraft.entity.SharedMonsterAttributes.movementSpeed).setBaseValue(0.23000000417232513D);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataWatcher.addObject(16, (byte) 0);
    }

    public int getFleeceColor() {
        if (mcc$entity instanceof net.minecraft.world.entity.animal.Sheep s && !mcc$hosted()) return s.getColor().getId();
        return dataWatcher.getWatchableObjectByte(16) & 15;
    }

    public void setFleeceColor(int color) {
        if (mcc$entity instanceof net.minecraft.world.entity.animal.Sheep s && !mcc$hosted()) {
            s.setColor(net.minecraft.world.item.DyeColor.byId(color & 15));
            return;
        }
        byte flags = dataWatcher.getWatchableObjectByte(16);
        dataWatcher.updateObject(16, (byte) (flags & 240 | color & 15));
    }

    public boolean getSheared() {
        if (mcc$entity instanceof net.minecraft.world.entity.animal.Sheep s && !mcc$hosted()) return s.isSheared();
        return (dataWatcher.getWatchableObjectByte(16) & 16) != 0;
    }

    public void setSheared(boolean sheared) {
        if (mcc$entity instanceof net.minecraft.world.entity.animal.Sheep s && !mcc$hosted()) {
            s.setSheared(sheared);
            return;
        }
        byte flags = dataWatcher.getWatchableObjectByte(16);
        dataWatcher.updateObject(16, (byte) (sheared ? flags | 16 : flags & -17));
    }

    /** The colour of a newly spawned sheep: mostly white, a few dark, and rare pink or brown. */
    public static int getRandomSheepColor(Random random) {
        int roll = random.nextInt(100);
        return roll < 5 ? 15 : roll < 10 ? 7 : roll < 15 ? 8 : roll < 18 ? 12 : random.nextInt(500) == 0 ? 6 : 0;
    }

    @Override
    public EntityAgeable createChild(EntityAgeable mate) {
        EntitySheep child = new EntitySheep(worldObj());
        child.setFleeceColor(rand.nextBoolean() && mate instanceof EntitySheep other ? other.getFleeceColor() : getFleeceColor());
        return child;
    }

    @Override
    public int getTalkInterval() {
        return 120;
    }

    private World worldObj() {
        return mcc$world();
    }

    /** 1.7.10: the task AI (mods' subclasses inherit it: their walking speed follows the move helper). */
    @Override
    public boolean isAIEnabled() {
        return true;
    }

    /** How far the head is lowered while eating grass (0 up .. 1 down), for the sheep model. */
    public float getHeadRotationPointY(float partialTicks) {
        if (mcc$entity instanceof net.minecraft.world.entity.animal.Sheep s && !mcc$hosted()) return s.getHeadEatPositionScale(partialTicks);
        return 0.0F;
    }

    /** The head's pitch (radians), nodding while eating grass. */
    public float getHeadRotationAngleX(float partialTicks) {
        if (mcc$entity instanceof net.minecraft.world.entity.animal.Sheep s && !mcc$hosted()) return s.getHeadEatAngleScale(partialTicks);
        return legacyconnector.v1_7_10.net.minecraft.entity.Entity.mcc$get$rotationPitch(this) / (180.0F / (float) Math.PI);
    }

    /** Forge: a fleeced adult sheep can be sheared. */
    @Override
    public boolean isShearable(legacyconnector.v1_7_10.net.minecraft.item.ItemStack item, legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess world, int x, int y,
            int z) {
        if (mcc$entity instanceof net.minecraft.world.entity.animal.Sheep s && !mcc$hosted()) return s.readyForShearing();
        return !getSheared() && !isChild();
    }

    /** Forge: shearing drops 1-3 wool of the fleece colour (the modern sheep drops its own). */
    @Override
    public java.util.ArrayList<legacyconnector.v1_7_10.net.minecraft.item.ItemStack> onSheared(legacyconnector.v1_7_10.net.minecraft.item.ItemStack item,
            legacyconnector.v1_7_10.net.minecraft.world.IBlockAccess world, int x, int y, int z, int fortune) {
        java.util.ArrayList<legacyconnector.v1_7_10.net.minecraft.item.ItemStack> drops = new java.util.ArrayList<>();
        if (mcc$entity instanceof net.minecraft.world.entity.animal.Sheep s && !mcc$hosted()) {
            s.shear(net.minecraft.sounds.SoundSource.PLAYERS);
            return drops;
        }
        setSheared(true);
        int n = 1 + rand.nextInt(3);
        drops.add(new legacyconnector.v1_7_10.net.minecraft.item.ItemStack(legacyconnector.v1_7_10.net.minecraft.init.Blocks.wool, n, getFleeceColor()));
        playSound("mob.sheep.shear", 1.0F, 1.0F);
        return drops;
    }
}
