package org.kylepitcock.legacyconnector.mixin.compat;

import org.kylepitcock.legacyconnector.compat.unidict.UniDictIeIntegrationCompat;
import org.kylepitcock.legacyconnector.core.LegacyMods;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** UniDict's legacy IE integration mutates 1.12 static recipe lists, not the modern IE recipe manager. */
@Pseudo
@Mixin(targets = "wanion.unidict.integration.IntegrationModule", remap = false)
public abstract class UniDictIeIntegrationGuardMixin {
    @Redirect(
            method = "init()V",
            at = @At(value = "INVOKE", target = "Lwanion/lib/module/AbstractModule$Manager;add(Ljava/lang/Class;)Z"),
            require = 0,
            remap = false)
    private boolean legacyconnector$skipUnsupportedNativeIeRecipeList(@Coerce Object manager, Class<?> integrationClass) {
        return UniDictIeIntegrationCompat.addIntegration(manager, integrationClass,
                LegacyMods.sharedWithModernMod("immersiveengineering"));
    }

    @Redirect(
            method = "prepareReflectionFromMods()V",
            at = @At(
                    value = "INVOKE",
                    target = "Llegacyconnector/v1_12_2/net/minecraftforge/fml/common/Loader;isModLoaded(Ljava/lang/String;)Z"),
            require = 0,
            remap = false)
    private boolean legacyconnector$skipUnavailableNativeIeTradeClasses(String modId) {
        if (UniDictIeIntegrationCompat.shouldTreatLegacyIeAsUnavailable(
                modId, LegacyMods.sharedWithModernMod("immersiveengineering"))) {
            return false;
        }
        return legacyconnector.v1_12_2.net.minecraftforge.fml.common.Loader.isModLoaded(modId);
    }
}
