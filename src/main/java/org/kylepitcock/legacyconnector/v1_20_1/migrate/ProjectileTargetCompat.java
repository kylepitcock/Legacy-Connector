package org.kylepitcock.legacyconnector.v1_20_1.migrate;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Helpers of {@code mixin-targets.tsv} for the projectile weapons (common side: they run on a dedicated server): 1.20.1's
 * {@code CrossbowItem.shootProjectile(level, shooter, hand, crossbow, ammo, soundPitch, creative, velocity, inaccuracy, angle)} took the ammo stack and
 * built the projectile itself; 1.21.1's {@code shootProjectile(shooter, projectile, index, velocity, inaccuracy, angle, target)} gets the projectile
 * {@code ProjectileWeaponItem.shoot} already made from the ammo. A 1.20.1 handler gets the old arguments back from the shooter and the projectile.
 */
public final class ProjectileTargetCompat {
    private ProjectileTargetCompat() {}

    public static Level shooterLevel(LivingEntity shooter) {
        return shooter.level();
    }

    /** The hand holding a crossbow (a mod's crossbow item counts; the off hand only when the main hand holds none). */
    public static InteractionHand crossbowHand(LivingEntity shooter) {
        return ProjectileUtil.getWeaponHoldingHand(shooter, item -> item instanceof CrossbowItem);
    }

    /** The crossbow stack in that hand. */
    public static ItemStack crossbowOf(LivingEntity shooter) {
        return shooter.getItemInHand(crossbowHand(shooter));
    }

    /**
     * The ammo stack the projectile was made from: an arrow keeps it as its pickup item (an item that is no arrow, loaded through a widened ammo
     * predicate, becomes a plain arrow carrying that stack), a firework rocket as its item.
     */
    public static ItemStack ammoOf(Projectile projectile) {
        if (projectile instanceof AbstractArrow arrow) return arrow.getPickupItemStackOrigin();
        if (projectile instanceof ItemSupplier supplier) return supplier.getItem();
        return ItemStack.EMPTY;
    }

    /** The per-projectile sound pitch 1.21.1 no longer passes (it plays one shot sound): the neutral pitch. */
    public static float soundPitch() {
        return 1.0F;
    }

    /** 1.20.1's {@code isCreative} flag of the shot: the shooter has infinite materials. */
    public static boolean creative(LivingEntity shooter) {
        return shooter instanceof Player player && player.hasInfiniteMaterials();
    }

    /**
     * A 1.20.1 handler that cancelled {@code shootProjectile} replaced the shot (it spawned its own entity); 1.21.1's caller still adds the projectile
     * it built: removed, the level refuses it, so no stray unshot arrow (carrying the ammo stack) lies at the shooter's feet.
     */
    public static void discardIfCancelled(CallbackInfo ci, Projectile projectile) {
        if (ci.isCancelled() && projectile != null) projectile.discard();
    }
}
