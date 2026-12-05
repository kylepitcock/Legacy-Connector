package org.kylepitcock.legacyconnector.mixin.compat;

import java.util.concurrent.atomic.AtomicBoolean;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** NeoForge owns level lifetimes; Forge 1.12's DimensionManager.setWorld cannot detach a modern level. */
@Pseudo
@Mixin(targets = "mod.acgaming.universaltweaks.tweaks.world.loading.UTUnloader", remap = false)
public abstract class UniversalTweaksDimensionUnloadMixin {
    @Unique private static final AtomicBoolean legacyconnector$reported = new AtomicBoolean();

    // The original routine emits an unload event before attempting setWorld(null). That call cannot unload a modern
    // level, so running it would repeatedly announce false unloads and destroy other mods' live world state.
    @Inject(method = {"utUnloader", "utHandleDimUnload"}, at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void legacyconnector$useNativeLevelLifecycle(CallbackInfo ci) {
        if (legacyconnector$reported.compareAndSet(false, true)) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/UniversalTweaks").info(
                    "Universal Tweaks' legacy dimension unloader is unavailable; NeoForge manages level lifetimes");
        }
        ci.cancel();
    }
}
