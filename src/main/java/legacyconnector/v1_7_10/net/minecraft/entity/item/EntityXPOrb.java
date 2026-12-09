package legacyconnector.v1_7_10.net.minecraft.entity.item;

import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.world.World;
import net.minecraft.world.entity.ExperienceOrb;

/**
 * An experience orb: a view of the modern one. A mod's subclass with its own tick (a thrown orb that builds a portal) is a legacy
 * entity instead, which runs that tick with 1.7.10's orb movement as its {@code super.onUpdate()} (see {@code VanillaEntities}).
 */
public class EntityXPOrb extends Entity {
    public int xpOrbAge;
    /** Ticks lived, which the renderer pulses the colour with. */
    public int xpColor;
    /** Ticks before a player can pick the orb up. */
    public int field_70532_c;
    /** The worth of a hosted orb (a view keeps it in the modern orb). */
    private int mcc$ownValue;

    public EntityXPOrb(World world, double x, double y, double z, int value) {
        super(world);
        if (mcc$hosted()) setSize(0.5F, 0.5F);
        setPosition(x, y, z);
        mcc$set$motionX(this, (float) (Math.random() * 0.2D - 0.1D) * 2.0F);
        mcc$set$motionY(this, (float) (Math.random() * 0.2D) * 2.0F);
        mcc$set$motionZ(this, (float) (Math.random() * 0.2D - 0.1D) * 2.0F);
        mcc$set$xpValue(this, value);
    }

    public EntityXPOrb(ExperienceOrb modern) {
        super(modern);
    }

    /** An orb worth nothing yet (mods' orb subclasses and spawn packets construct it this way). */
    public EntityXPOrb(World world) {
        super(world);
        if (mcc$hosted()) setSize(0.5F, 0.5F);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (!mcc$hosted()) return; // the modern orb ticks itself
        if (field_70532_c > 0) --field_70532_c;
        mcc$set$motionY(this, mcc$get$motionY(this) - 0.029999999329447746D);
        var player = mcc$world().getClosestPlayerToEntity(this, 8.0D);
        if (player != null) {
            double dx = (mcc$get$posX(player) - mcc$get$posX(this)) / 8.0D;
            double dy = (mcc$get$posY(player) + player.getEyeHeight() - mcc$get$posY(this)) / 8.0D;
            double dz = (mcc$get$posZ(player) - mcc$get$posZ(this)) / 8.0D;
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            double pull = 1.0D - distance;
            if (pull > 0.0D && distance > 0.0D) {
                pull *= pull * 0.1D;
                mcc$set$motionX(this, mcc$get$motionX(this) + dx / distance * pull);
                mcc$set$motionY(this, mcc$get$motionY(this) + dy / distance * pull);
                mcc$set$motionZ(this, mcc$get$motionZ(this) + dz / distance * pull);
            }
        }
        moveEntity(mcc$get$motionX(this), mcc$get$motionY(this), mcc$get$motionZ(this));
        boolean ground = mcc$entity.onGround();
        double friction = ground ? 0.6D * 0.98D : 0.98D;
        mcc$set$motionX(this, mcc$get$motionX(this) * friction);
        mcc$set$motionY(this, mcc$get$motionY(this) * 0.9800000190734863D * (ground ? -0.8999999761581421D : 1.0D));
        mcc$set$motionZ(this, mcc$get$motionZ(this) * friction);
        ++xpColor;
        if (++xpOrbAge >= 6000) setDead();
    }

    @Override
    public void onCollideWithPlayer(legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player) {
        if (!mcc$hosted() || mcc$world().isRemote || field_70532_c > 0) return;
        player.addExperience(mcc$ownValue);
        setDead();
    }

    @Override
    protected void readEntityFromNBT(legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound tag) {
        xpOrbAge = tag.getShort("Age");
        mcc$ownValue = tag.getShort("Value");
    }

    @Override
    protected void writeEntityToNBT(legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound tag) {
        tag.setShort("Age", (short) xpOrbAge);
        tag.setShort("Value", (short) mcc$ownValue);
    }

    /** Phantom field: the experience the orb is worth (machines drain it into tanks by writing it down). */
    @Deprecated
    public int xpValue;

    private static final java.lang.reflect.Field VALUE = find();

    private static java.lang.reflect.Field find() {
        try {
            return net.neoforged.fml.util.ObfuscationReflectionHelper.findField(ExperienceOrb.class, "value");
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static int mcc$get$xpValue(EntityXPOrb e) {
        return e.mcc$entity instanceof ExperienceOrb o ? o.getValue() : e.mcc$ownValue;
    }

    public static void mcc$set$xpValue(EntityXPOrb e, int v) {
        e.mcc$ownValue = v;
        if (!(e.mcc$entity instanceof ExperienceOrb o) || VALUE == null) return;
        try {
            VALUE.setInt(o, v);
        } catch (IllegalAccessException ex) {
            // value stays
        }
    }

    public int getXpValue() {
        return mcc$get$xpValue(this);
    }

    public int getTextureByXP() {
        if (mcc$entity instanceof ExperienceOrb o) return o.getIcon();
        int[] steps = {2477, 1237, 617, 307, 149, 73, 37, 17, 7, 3};
        for (int i = 0; i < steps.length; i++) if (mcc$ownValue >= steps[i]) return steps.length - i;
        return 0;
    }

    public static int getXPSplit(int value) {
        return ExperienceOrb.getExperienceValue(value);
    }
}
