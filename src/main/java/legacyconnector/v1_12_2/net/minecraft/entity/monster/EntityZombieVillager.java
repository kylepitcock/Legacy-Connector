package legacyconnector.v1_12_2.net.minecraft.entity.monster;

import static org.kylepitcock.legacyconnector.v1_12_2.entity.Sounds1122.legacy;

import legacyconnector.v1_12_2.net.minecraft.entity.SharedMonsterAttributes;
import legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound;
import legacyconnector.v1_12_2.net.minecraft.network.datasync.DataParameter;
import legacyconnector.v1_12_2.net.minecraft.network.datasync.DataSerializers;
import legacyconnector.v1_12_2.net.minecraft.network.datasync.EntityDataManager;
import legacyconnector.v1_12_2.net.minecraft.util.DamageSource;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import legacyconnector.v1_12_2.net.minecraft.util.SoundEvent;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import net.minecraft.sounds.SoundEvents;

/** 1.12.2 zombie villager: keeps the villager profession it had and can be cured. */
public class EntityZombieVillager extends EntityZombie {
    public EntityZombieVillager(World world) {
        super(world);
        setSize(0.6F, 1.95F);
    }

    protected EntityZombieVillager(net.minecraft.world.entity.LivingEntity modern) {
        super(modern);
    }

    /** Phantom: the player who started curing the zombie villager (the modern conversion starter). */
    @Deprecated
    public java.util.UUID converstionStarter;
    private java.util.UUID mcc$local_converstionStarter;
    private static final java.lang.reflect.Field MCC$STARTER = mcc$starterField();
    private static final java.lang.reflect.Field MCC$CONVERSION_TIME = mcc$conversionTimeField();
    private static final java.lang.reflect.Method MCC$START_CONVERTING = mcc$startConvertingMethod();

    private static java.lang.reflect.Field mcc$starterField() {
        try {
            return net.neoforged.fml.util.ObfuscationReflectionHelper.findField(net.minecraft.world.entity.monster.ZombieVillager.class, "conversionStarter");
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static java.lang.reflect.Field mcc$conversionTimeField() {
        try {
            return net.neoforged.fml.util.ObfuscationReflectionHelper.findField(net.minecraft.world.entity.monster.ZombieVillager.class, "villagerConversionTime");
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static java.lang.reflect.Method mcc$startConvertingMethod() {
        try {
            return net.neoforged.fml.util.ObfuscationReflectionHelper.findMethod(net.minecraft.world.entity.monster.ZombieVillager.class, "startConverting", java.util.UUID.class, int.class);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static java.util.UUID mcc$get$converstionStarter(EntityZombieVillager e) {
        var m = e.mcc$self();
        if (m == null || e.mcc$hosted() || MCC$STARTER == null) return e.mcc$local_converstionStarter;
        try {
            return (java.util.UUID) MCC$STARTER.get(m);
        } catch (IllegalAccessException ex) {
            return e.mcc$local_converstionStarter;
        }
    }

    public static void mcc$set$converstionStarter(EntityZombieVillager e, java.util.UUID v) {
        e.mcc$local_converstionStarter = v;
        var m = e.mcc$self();
        if (m == null || e.mcc$hosted() || MCC$STARTER == null) return;
        try {
            MCC$STARTER.set(m, v);
        } catch (IllegalAccessException ex) {
            // keeps the modern starter
        }
    }

    protected net.minecraft.world.entity.monster.ZombieVillager mcc$self() {
        return mcc$entity instanceof net.minecraft.world.entity.monster.ZombieVillager m ? m : null;
    }

    private static final DataParameter<Boolean> CONVERTING = EntityDataManager.createKey(EntityZombieVillager.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Integer> PROFESSION = EntityDataManager.createKey(EntityZombieVillager.class, DataSerializers.VARINT);
    @Deprecated
    public int conversionTime;
    private int mcc$conversionTime;

    public static int mcc$get$conversionTime(EntityZombieVillager e) {
        var m = e.mcc$self();
        if (m != null && !e.mcc$hosted() && MCC$CONVERSION_TIME != null) {
            try { return MCC$CONVERSION_TIME.getInt(m); } catch (IllegalAccessException ignored) { }
        }
        return e.mcc$conversionTime;
    }

    public static void mcc$set$conversionTime(EntityZombieVillager e, int v) {
        e.mcc$conversionTime = v;
        var m = e.mcc$self();
        if (m != null && !e.mcc$hosted() && MCC$CONVERSION_TIME != null) {
            try { MCC$CONVERSION_TIME.setInt(m, v); } catch (IllegalAccessException ignored) { }
        }
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(CONVERTING, false);
        dataManager.register(PROFESSION, 0);
    }

    public void setProfession(int profession) {
        var m = mcc$self();
        if (m != null) {
            m.setVillagerData(m.getVillagerData().setProfession(legacyconnector.v1_12_2.net.minecraft.entity.passive.EntityVillager.mcc$modernProfession(profession)));
            return;
        }
        dataManager.set(PROFESSION, profession);
    }

    public int getProfession() {
        var m = mcc$self();
        if (m != null) return legacyconnector.v1_12_2.net.minecraft.entity.passive.EntityVillager.mcc$legacyProfession(m.getVillagerData().getProfession());
        Integer p = dataManager.get(PROFESSION);
        return p == null ? 0 : Math.max(p % 6, 0);
    }

    public boolean isConverting() {
        var m = mcc$self();
        return m != null ? m.isConverting() : Boolean.TRUE.equals(dataManager.get(CONVERTING));
    }

    /** Forge 1.12's cure entry point, including its original conversion starter. */
    private void startConverting(java.util.UUID starter, int ticks) {
        var modern = mcc$self();
        if (modern != null && !mcc$hosted()) {
            if (MCC$START_CONVERTING == null) throw new IllegalStateException("Modern zombie-villager conversion method is unavailable");
            try {
                MCC$START_CONVERTING.invoke(modern, starter, ticks);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Cannot start zombie-villager conversion", e);
            }
            return;
        }
        mcc$set$converstionStarter(this, starter);
        mcc$conversionTime = ticks;
        dataManager.set(CONVERTING, true);
        removePotionEffect(legacyconnector.v1_12_2.net.minecraft.init.MobEffects.WEAKNESS);
        var world = mcc$get$world(this);
        int difficulty = world == null ? 2 : world.getDifficulty().getDifficultyId();
        addPotionEffect(new legacyconnector.v1_12_2.net.minecraft.potion.PotionEffect(
                legacyconnector.v1_12_2.net.minecraft.init.MobEffects.STRENGTH, ticks, Math.min(difficulty - 1, 0)));
        if (world != null) world.setEntityState(this, (byte) 16);
    }

    /** Hosted subclasses do not have a native ZombieVillager tick, so advance their cure here. */
    @Override public void onUpdate() {
        if (mcc$hosted() && mcc$entity instanceof net.minecraft.world.entity.Mob mob
                && mob.level() instanceof net.minecraft.server.level.ServerLevel level && mob.isAlive() && isConverting()) {
            mcc$conversionTime -= mcc$conversionProgress(mob);
            if (mcc$conversionTime <= 0 && net.neoforged.neoforge.event.EventHooks.canLivingConvert(
                    mob, net.minecraft.world.entity.EntityType.VILLAGER, timer -> mcc$conversionTime = timer)) {
                int profession = getProfession();
                var villager = mob.convertTo(net.minecraft.world.entity.EntityType.VILLAGER, false);
                if (villager != null) {
                    villager.setVillagerData(villager.getVillagerData().setProfession(
                            legacyconnector.v1_12_2.net.minecraft.entity.passive.EntityVillager.mcc$modernProfession(profession)));
                    villager.finalizeSpawn(level, level.getCurrentDifficultyAt(villager.blockPosition()), net.minecraft.world.entity.MobSpawnType.CONVERSION, null);
                    villager.refreshBrain(level);
                    villager.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.CONFUSION, 200));
                    if (!mob.isSilent()) level.levelEvent(null, 1027, mob.blockPosition(), 0);
                    net.neoforged.neoforge.event.EventHooks.onLivingConvert(mob, villager);
                    return;
                }
            }
        }
        super.onUpdate();
    }

    private int mcc$conversionProgress(net.minecraft.world.entity.Mob mob) {
        int progress = 1;
        if (rand.nextFloat() >= 0.01F) return progress;
        int found = 0;
        var pos = new net.minecraft.core.BlockPos.MutableBlockPos();
        for (int x = (int) mob.getX() - 4; x < (int) mob.getX() + 4 && found < 14; x++)
            for (int y = (int) mob.getY() - 4; y < (int) mob.getY() + 4 && found < 14; y++)
                for (int z = (int) mob.getZ() - 4; z < (int) mob.getZ() + 4 && found < 14; z++) {
                    var state = mob.level().getBlockState(pos.set(x, y, z));
                    if (state.is(net.minecraft.world.level.block.Blocks.IRON_BARS) || state.getBlock() instanceof net.minecraft.world.level.block.BedBlock) {
                        if (rand.nextFloat() < 0.3F) progress++;
                        found++;
                    }
                }
        return progress;
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        if (mcc$self() != null) return;
        tag.setInteger("Profession", getProfession());
        tag.setInteger("ConversionTime", isConverting() ? mcc$conversionTime : -1);
        if (mcc$local_converstionStarter != null) tag.setUniqueId("ConversionPlayer", mcc$local_converstionStarter);
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        if (mcc$self() != null) return;
        setProfession(tag.getInteger("Profession"));
        if (tag.hasKey("ConversionTime", 99) && tag.getInteger("ConversionTime") > -1) {
            mcc$conversionTime = tag.getInteger("ConversionTime");
            dataManager.set(CONVERTING, true);
            mcc$local_converstionStarter = tag.hasUniqueId("ConversionPlayer") ? tag.getUniqueId("ConversionPlayer") : null;
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return legacy(SoundEvents.ZOMBIE_VILLAGER_AMBIENT);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return legacy(SoundEvents.ZOMBIE_VILLAGER_HURT);
    }

    @Override
    protected SoundEvent getDeathSound() {
        return legacy(SoundEvents.ZOMBIE_VILLAGER_DEATH);
    }

    @Override
    protected SoundEvent getStepSound() {
        return legacy(SoundEvents.ZOMBIE_VILLAGER_STEP);
    }

    @Override
    protected ResourceLocation getLootTable() {
        return new ResourceLocation("minecraft", "entities/zombie_villager");
    }

    public legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry.VillagerRegistry.VillagerProfession getForgeProfession() {
        return legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry.VillagerRegistry.getById(getProfession());
    }

    public void setForgeProfession(legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry.VillagerRegistry.VillagerProfession profession) {
        int id = legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry.VillagerRegistry.getId(profession);
        if (id >= 0) setProfession(id);
    }
}
