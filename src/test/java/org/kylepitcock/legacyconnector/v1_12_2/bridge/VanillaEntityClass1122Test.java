package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import static org.junit.jupiter.api.Assertions.*;

import legacyconnector.v1_12_2.net.minecraft.entity.monster.EntityWitch;
import legacyconnector.v1_12_2.net.minecraft.entity.monster.EntityPigZombie;
import legacyconnector.v1_12_2.net.minecraft.entity.passive.EntityCow;
import legacyconnector.v1_12_2.net.minecraft.entity.passive.EntityVillager;
import org.junit.jupiter.api.Test;

class VanillaEntityClass1122Test {
    @Test void resolvesDistinctClassesUsedAsRegistryKeys() {
        assertSame(EntityWitch.class, Registries1122.vanillaEntityClass("witch"));
        assertSame(EntityCow.class, Registries1122.vanillaEntityClass("cow"));
        assertSame(EntityVillager.class, Registries1122.vanillaEntityClass("villager"));
        assertSame(EntityPigZombie.class, Registries1122.vanillaEntityClass("zombie_pigman"));
        assertNull(Registries1122.vanillaEntityClass("unimplemented_entity"));
    }
}
