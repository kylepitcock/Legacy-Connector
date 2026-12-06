package org.kylepitcock.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.gui.screens.Screen;
import org.kylepitcock.legacyconnector.v1_12_2.client.ScreenEvents1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Deliver a legacy post event even when a native screen consumes the character. */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardCharacterPostMixin {
    @WrapOperation(method = {"lambda$charTyped$6", "lambda$charTyped$7"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;charTyped(CI)Z"), require = 0)
    private static boolean legacyconnector$characterPost(Screen screen, char character, int modifiers, Operation<Boolean> original) {
        boolean handled = original.call(screen, character, modifiers);
        if (handled) ScreenEvents1122.characterHandled(screen, character);
        return handled;
    }
}
