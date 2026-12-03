package org.kylepitcock.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import org.kylepitcock.legacyconnector.v1_20_1.migrate.EffectContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Tells the 1.20.1 {@code MobEffect} add/remove overrides which entity they run for (see {@link EffectContext}). */
@Mixin(LivingEntity.class)
public abstract class LivingEntityEffectHooks1201Mixin {
    private static final String ADD = "Lnet/minecraft/world/effect/MobEffect;addAttributeModifiers(Lnet/minecraft/world/entity/ai/attributes/AttributeMap;I)V";
    private static final String REMOVE = "Lnet/minecraft/world/effect/MobEffect;removeAttributeModifiers(Lnet/minecraft/world/entity/ai/attributes/AttributeMap;)V";

    @WrapOperation(method = {"onEffectAdded", "onEffectUpdated"}, at = @At(value = "INVOKE", target = ADD))
    private void legacyconnector$effectAdded(MobEffect effect, AttributeMap attributes, int amplifier, Operation<Void> original) {
        Object previous = EffectContext.push((LivingEntity) (Object) this, amplifier);
        try {
            original.call(effect, attributes, amplifier);
        } finally {
            EffectContext.pop(previous);
        }
    }

    @WrapOperation(method = "onEffectUpdated", at = @At(value = "INVOKE", target = REMOVE))
    private void legacyconnector$effectReplaced(MobEffect effect, AttributeMap attributes, Operation<Void> original, MobEffectInstance instance, boolean forced,
            net.minecraft.world.entity.Entity source) {
        Object previous = EffectContext.push((LivingEntity) (Object) this, instance.getAmplifier());
        try {
            original.call(effect, attributes);
        } finally {
            EffectContext.pop(previous);
        }
    }

    @WrapOperation(method = "onEffectRemoved", at = @At(value = "INVOKE", target = REMOVE))
    private void legacyconnector$effectRemoved(MobEffect effect, AttributeMap attributes, Operation<Void> original, MobEffectInstance instance) {
        Object previous = EffectContext.push((LivingEntity) (Object) this, instance.getAmplifier());
        try {
            original.call(effect, attributes);
        } finally {
            EffectContext.pop(previous);
        }
    }
}
