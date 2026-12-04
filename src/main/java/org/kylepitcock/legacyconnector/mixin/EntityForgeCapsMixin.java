package org.kylepitcock.legacyconnector.mixin;

import legacyconnector.v1_20_1.Caps1201;
import legacyconnector.v1_20_1.CapsSave1201;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Forge 1.20.1's {@code ForgeCaps} of entities: the capabilities mods attached are saved and loaded with the entity (see {@link CapsSave1201}). */
@Mixin(Entity.class)
public abstract class EntityForgeCapsMixin implements Caps1201.Holder1201 {
    @Unique
    private Object legacyconnector$caps;

    @Override
    public Object legacyconnector$caps() {
        return legacyconnector$caps;
    }

    @Override
    public void legacyconnector$caps(Object caps) {
        legacyconnector$caps = caps;
    }

    @Inject(method = "saveWithoutId", at = @At("RETURN"))
    private void legacyconnector$saveCaps(CompoundTag tag, CallbackInfoReturnable<CompoundTag> cir) {
        CapsSave1201.save(this, cir.getReturnValue());
    }

    @Inject(method = "load", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;readAdditionalSaveData(Lnet/minecraft/nbt/CompoundTag;)V"))
    private void legacyconnector$loadCaps(CompoundTag tag, CallbackInfo ci) {
        CapsSave1201.load(this, tag);
    }
}
