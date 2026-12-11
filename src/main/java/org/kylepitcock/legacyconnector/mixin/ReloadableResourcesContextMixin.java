package org.kylepitcock.legacyconnector.mixin;

import net.minecraft.commands.Commands;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.world.flag.FeatureFlagSet;
import org.kylepitcock.legacyconnector.v1_20_1.migrate.MigrateContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The data pack reload at server start runs before the server object exists: reload listeners of 1.20.1 mods (Mantle and Tinkers' Construct modifier and loot
 * modifier loaders) read enchantments and other data-driven entries through the Forge registries meanwhile. The registries of the reload are remembered for them
 * (see {@link MigrateContext}), as {@link RecipeManagerContextMixin} does for the recipe manager alone.
 */
@Mixin(ReloadableServerResources.class)
public abstract class ReloadableResourcesContextMixin {
    @Inject(method = "<init>(Lnet/minecraft/core/RegistryAccess$Frozen;Lnet/minecraft/world/flag/FeatureFlagSet;Lnet/minecraft/commands/Commands$CommandSelection;I)V",
            at = @At("TAIL"), require = 0)
    private void legacyconnector$rememberRegistries(RegistryAccess.Frozen access, FeatureFlagSet flags, Commands.CommandSelection selection, int level, CallbackInfo ci) {
        MigrateContext.remember(access);
    }
}
