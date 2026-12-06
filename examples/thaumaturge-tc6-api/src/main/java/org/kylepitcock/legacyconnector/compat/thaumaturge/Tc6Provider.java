package org.kylepitcock.legacyconnector.compat.thaumaturge;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.RegisterEvent;
import thaumcraft.api.ThaumcraftApi;

@Mod("thaumcraft")
public final class Tc6Provider {
    public Tc6Provider(IEventBus modBus) {
        ThaumcraftApi.internalMethods = new NativeMethods();
        // Native mod blocks are not bound when @Mod constructors run. Wait for the block
        // registry event so provider blocks exist before LegacyLifecycle dispatches old preInit.
        modBus.addListener((RegisterEvent event) -> {
            var registry = event.getRegistryKey().location();
            if (LegacyBlocks1122.isBlockRegistryEvent(registry.getNamespace(), registry.getPath())) {
                LegacyBlocks1122.populate();
            } else if (LegacyItemIds1122.isItemRegistryEvent(registry.getNamespace(), registry.getPath())) {
                LegacyItems1122.populate();
            }
        });
    }
}
