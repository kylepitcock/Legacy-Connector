package org.kylepitcock.legacyconnector.mixin;

import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The legacy home radius is a float, while the modern public setter accepts only integers. */
@Mixin(Mob.class)
public interface MobRestrictionAccess {
    @Accessor("restrictRadius") void legacyconnector$setRestrictRadius(float radius);
}
