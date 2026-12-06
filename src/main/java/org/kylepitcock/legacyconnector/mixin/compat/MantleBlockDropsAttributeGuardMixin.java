package org.kylepitcock.legacyconnector.mixin.compat;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mantle registers its block XP multiplier for players only, but its drop hook reads it from every living breaker. */
@Pseudo
@Mixin(targets = "slimeknights.mantle.registration.MantleAttributes", remap = false)
public abstract class MantleBlockDropsAttributeGuardMixin {
    private static final ResourceKey<Attribute> LEGACYCONNECTOR$EXPERIENCE_MULTIPLIER = ResourceKey.create(
            Registries.ATTRIBUTE, ResourceLocation.fromNamespaceAndPath("mantle", "experience_multiplier"));

    @Inject(method = "blockDrops", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void legacyconnector$skipUnregisteredExperienceMultiplier(BlockDropsEvent event, CallbackInfo ci) {
        Entity breaker = event.getBreaker();
        if (!(breaker instanceof LivingEntity living)) return;
        Holder<Attribute> attribute = BuiltInRegistries.ATTRIBUTE.getHolder(LEGACYCONNECTOR$EXPERIENCE_MULTIPLIER)
                .orElse(null);
        if (attribute != null && !living.getAttributes().hasAttribute(attribute)) {
            // The hook only modifies dropped XP. With no multiplier attribute, preserve the event's vanilla XP.
            ci.cancel();
        }
    }
}
