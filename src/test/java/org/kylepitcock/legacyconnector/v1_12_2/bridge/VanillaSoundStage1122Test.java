package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import legacyconnector.v1_12_2.net.minecraft.init.SoundEvents;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class VanillaSoundStage1122Test {
    @BeforeAll static void bootstrap() throws Exception {
        var dist = net.neoforged.fml.loading.FMLLoader.class.getDeclaredField("dist");
        dist.setAccessible(true);
        dist.set(null, net.neoforged.api.distmarker.Dist.CLIENT);
        net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), java.util.Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    @Test void originalSoundIdsPopulate() {
        Registries1122R.initializeVanillaSoundEvents();
        var oldName = new ResourceLocation("minecraft:entity.armorstand.break");
        var renamedModern = net.minecraft.resources.ResourceLocation.withDefaultNamespace("entity.armor_stand.break");
        var registry = Registries1122.SOUND_EVENTS;
        assertSame(SoundEvents.ENTITY_ARMORSTAND_BREAK, registry.getValue(oldName));
        assertEquals(oldName, SoundEvents.ENTITY_ARMORSTAND_BREAK.getRegistryName());
        assertSame(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.get(renamedModern), SoundEvents.ENTITY_ARMORSTAND_BREAK.mcc$modern);
        assertEquals(0, registry.getID(SoundEvents.AMBIENT_CAVE));
        assertEquals(9, registry.getID(SoundEvents.BLOCK_BREWING_STAND_BREW));
        int expectedId = 0;
        for (String legacyName : VanillaSoundIds1122.IDS.values()) {
            var registered = registry.getValue(new ResourceLocation("minecraft", legacyName));
            assertNotNull(registered, legacyName);
            assertEquals(expectedId, registry.getID(registered), legacyName);
            assertSame(registered, registry.getValue(expectedId), legacyName);
            expectedId++;
        }
        assertEquals(549, expectedId);
    }
}
