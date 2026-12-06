package org.kylepitcock.legacyconnector.mixin.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.resources.ReloadableResourceManager;
import net.neoforged.neoforge.client.loading.ClientModLoader;
import org.kylepitcock.legacyconnector.compat.betterquesting.StencilBootstrap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClientModLoader.class, remap = false)
public abstract class BetterQuestingStencilBootstrapMixin {
    @Inject(method = "begin", at = @At("HEAD"))
    private static void legacyconnector$prepareStencil(Minecraft minecraft, PackRepository packs,
                                                        ReloadableResourceManager resources, CallbackInfo ci) {
        StencilBootstrap.prepare(minecraft);
    }
}
