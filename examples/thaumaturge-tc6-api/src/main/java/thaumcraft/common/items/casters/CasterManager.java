package thaumcraft.common.items.casters;

import legacyconnector.v1_12_2.net.minecraft.entity.EntityLivingBase;
import legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer;

/** TC6 and Thaumaturge use the same discount unit and tick-based casting cooldown. */
public final class CasterManager {
    private CasterManager() {}

    public static float getTotalVisDiscount(EntityPlayer player) {
        return com.leclowndu93150.thaumaturge.content.casters.CasterManager.getTotalVisDiscount(player.mcc$player());
    }

    public static void setCooldown(EntityLivingBase caster, int ticks) {
        com.leclowndu93150.thaumaturge.content.casters.CasterManager.setCooldown(caster.mcc$living(), ticks);
    }

    public static boolean isOnCooldown(EntityLivingBase caster) {
        return com.leclowndu93150.thaumaturge.content.casters.CasterManager.isOnCooldown(caster.mcc$living());
    }
}
