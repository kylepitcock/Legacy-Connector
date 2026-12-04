package org.kylepitcock.legacyconnector.mixin;

import legacyconnector.v1_20_1.CapsSave1201;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Forge 1.20.1's {@code ForgeCaps} of entities: the capabilities mods attached are saved and loaded with the entity (see {@link CapsSave1201}). */
@Mixin(Entity.class)
public abstract class EntityForgeCapsMixin {
    @Inject(method = "saveWithoutId", at = @At("RETURN"))
    private void legacyconnector$saveCaps(CompoundTag tag, CallbackInfoReturnable<CompoundTag> cir) {
        CapsSave1201.save(this, cir.getReturnValue());
    }

    @Inject(method = "load", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;readAdditionalSaveData(Lnet/minecraft/nbt/CompoundTag;)V"))
    private void legacyconnector$loadCaps(CompoundTag tag, CallbackInfo ci) {
        CapsSave1201.load(this, tag);
    }
}
