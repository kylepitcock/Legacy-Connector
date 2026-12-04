package org.kylepitcock.legacyconnector.mixin;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.GeneratorOptions1122;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 1.12 mods read the generator settings from level.dat itself; the keys are added as the file is written. Inert without 1.12.2 mods. */
@Mixin(LevelStorageSource.LevelStorageAccess.class)
public abstract class LevelDatLegacyKeysMixin1122 {
    @Shadow @Final LevelStorageSource.LevelDirectory levelDirectory;

    @Inject(method = "saveLevelData", at = @At("HEAD"), require = 0)
    private void legacyconnector$legacyLevelKeys(CompoundTag tag, CallbackInfo ci) {
        GeneratorOptions1122.onSaveLevelData(this.levelDirectory.path(), tag);
    }
}
