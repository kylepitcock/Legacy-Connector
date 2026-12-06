package org.kylepitcock.legacyconnector.mixin;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.kylepitcock.legacyconnector.v1_7_10.client.LegacyAttenuation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * A legacy-namespace sound is played as its {@link LegacyAttenuation} wrapper, but the code that played it stops and checks it by the
 * original instance (the level renderer stops a jukebox's song so when the disc is ejected). The engine keys its channels by instance,
 * so stop and isActive are pointed at the wrapper that actually plays.
 */
@Mixin(SoundEngine.class)
public abstract class SoundEngineWrappedSoundMixin {
    @ModifyVariable(method = "stop(Lnet/minecraft/client/resources/sounds/SoundInstance;)V", at = @At("HEAD"), argsOnly = true)
    private SoundInstance legacyconnector$stopWrapped(SoundInstance sound) {
        return LegacyAttenuation.playing(sound);
    }

    @ModifyVariable(method = "isActive(Lnet/minecraft/client/resources/sounds/SoundInstance;)Z", at = @At("HEAD"), argsOnly = true)
    private SoundInstance legacyconnector$isActiveWrapped(SoundInstance sound) {
        return LegacyAttenuation.playing(sound);
    }
}
