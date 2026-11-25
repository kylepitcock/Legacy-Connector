package org.kylepitcock.legacyconnector.core;

import static org.junit.jupiter.api.Assertions.*;

import legacyconnector.v1_12_2.net.minecraft.item.ItemArmor.ArmorMaterial;
import legacyconnector.v1_12_2.net.minecraft.util.SoundEvent;
import org.junit.jupiter.api.Test;

class ExtensibleTier1122Test {
    @Test
    void genericForgeFactoryPreservesNameTextureAndExistingOrdinal() {
        net.neoforged.fml.loading.LoadingModList.of(java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        int[] protection = {1, 2, 3, 4};
        Class<?>[] signature = {String.class, int.class, int[].class, int.class, SoundEvent.class, float.class};
        Object[] args = {"test:copper", 18, protection, 9, null, 1.5F};
        var tier = (ArmorMaterial) LegacyEnums.addClassConstant(ArmorMaterial.class, "TestCopper", signature, args);
        assertEquals("TestCopper", tier.name());
        assertEquals("test:copper", tier.getName());
        assertEquals(1.5F, tier.getToughness());
        assertSame(tier, ArmorMaterial.values()[tier.ordinal()]);
        assertSame(tier, ArmorMaterial.valueOf("TestCopper"));
        assertSame(tier, LegacyEnums.addClassConstant(ArmorMaterial.class, "TestCopper", args));
        assertSame(ArmorMaterial.CHAIN, ArmorMaterial.valueOf("CHAIN"));
    }
}
