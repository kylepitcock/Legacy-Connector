package org.kylepitcock.legacyconnector.v1_20_1.migrate;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class LegacyEnchantmentLookupTest {
    @BeforeAll
    static void bootstrapMinecraft() throws ReflectiveOperationException {
        var dist = FMLLoader.class.getDeclaredField("dist");
        dist.setAccessible(true);
        dist.set(null, Dist.CLIENT);
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void vanillaEnchantmentKeysCanBeWrappedBeforeDynamicRegistriesAreAvailable() {
        ResourceKey<Enchantment> key = ResourceKey.create(Registries.ENCHANTMENT, ResourceLocation.withDefaultNamespace("frost_walker"));

        LegacyEnchantment first = HolderCompat.enchantment(key);
        LegacyEnchantment second = LegacyEnchantments.legacy(key);

        assertEquals("enchantment.minecraft.frost_walker", first.getDescriptionId());
        assertEquals(first, second);
        assertEquals(first.hashCode(), second.hashCode());
    }
}
