package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import static org.junit.jupiter.api.Assertions.*;

import legacyconnector.v1_12_2.net.minecraft.entity.monster.EntityWitch;
import legacyconnector.v1_12_2.net.minecraft.entity.monster.EntityPigZombie;
import legacyconnector.v1_12_2.net.minecraft.entity.passive.EntityCow;
import legacyconnector.v1_12_2.net.minecraft.entity.passive.EntityVillager;
import legacyconnector.v1_12_2.net.minecraft.entity.projectile.EntityTippedArrow;
import org.junit.jupiter.api.Test;

class VanillaEntityClass1122Test {
    @Test void resolvesDistinctClassesUsedAsRegistryKeys() throws Exception {
        assertSame(EntityWitch.class, Registries1122.vanillaEntityClassByName("monster.EntityWitch"));
        assertSame(EntityCow.class, Registries1122.vanillaEntityClassByName("passive.EntityCow"));
        assertSame(EntityVillager.class, Registries1122.vanillaEntityClassByName("passive.EntityVillager"));
        assertSame(EntityPigZombie.class, Registries1122.vanillaEntityClassByName("monster.EntityPigZombie"));
        assertSame(EntityTippedArrow.class, Registries1122.vanillaEntityClassByName("projectile.EntityTippedArrow"));
        Class<?> arrow = Registries1122.vanillaEntityClassByName("projectile.EntityTippedArrow");
        assertFalse(java.lang.reflect.Modifier.isAbstract(arrow.getModifiers()));
        assertNotNull(arrow.getConstructor(legacyconnector.v1_12_2.net.minecraft.world.World.class));
        assertNull(Registries1122.vanillaEntityClassByName("monster.EntityMob"));
    }
}
