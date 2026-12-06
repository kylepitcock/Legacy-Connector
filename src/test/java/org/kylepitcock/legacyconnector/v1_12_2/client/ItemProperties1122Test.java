package org.kylepitcock.legacyconnector.v1_12_2.client;

import legacyconnector.v1_12_2.net.minecraft.item.Item;
import net.minecraft.SharedConstants;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ItemProperties1122Test {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @ParameterizedTest
    @ValueSource(floats = {-2.0F, -1.0F, 0.0F, 1.0F, 5.0F, 10.0F})
    void preservesLegacyPhaseValues(float phase) {
        var key = ResourceLocation.fromNamespaceAndPath("legacyconnector", "test_phase");
        var stack = new ItemStack(Items.STICK);

        ItemProperties1122.registerProperty(new Item(), stack.getItem(), key, (legacyStack, world, entity) -> phase);

        var property = ItemProperties.getProperty(stack, key);
        assertNotNull(property);
        assertEquals(phase, property.call(stack, null, null, 0));
    }
}
