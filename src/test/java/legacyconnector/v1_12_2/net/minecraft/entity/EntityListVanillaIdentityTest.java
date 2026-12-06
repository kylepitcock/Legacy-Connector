package legacyconnector.v1_12_2.net.minecraft.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;
import legacyconnector.v1_12_2.net.minecraft.entity.monster.EntityPigZombie;
import legacyconnector.v1_12_2.net.minecraft.entity.monster.EntityWitch;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry.EntityEntry;
import org.junit.jupiter.api.Test;

class EntityListVanillaIdentityTest {
    private static EntityEntry entry(Class<? extends Entity> type, String id, boolean concrete) {
        EntityEntry entry = new EntityEntry(type, id);
        entry.setRegistryName(new ResourceLocation(id));
        entry.mcc$setConcreteVanillaClass(concrete);
        return entry;
    }

    @Test void reversesConcreteVanillaIdentityWithoutSelectingSharedFallbacks() {
        var pigZombie = entry(EntityPigZombie.class, "minecraft:zombie_pigman", true);
        var witch = entry(EntityWitch.class, "minecraft:witch", true);
        var sharedOne = entry(EntityLiving.class, "minecraft:unknown_one", false);
        var sharedTwo = entry(EntityLiving.class, "minecraft:unknown_two", false);
        var entries = List.of(sharedOne, pigZombie, witch, sharedTwo);
        assertEquals(new ResourceLocation("minecraft:zombie_pigman"), EntityList.computeKey(EntityPigZombie.class, entries));
        assertEquals(new ResourceLocation("minecraft:witch"), EntityList.computeKey(EntityWitch.class, entries));
        assertEquals(new ResourceLocation("minecraft:living"), EntityList.computeKey(EntityLiving.class, entries));
        assertSame(pigZombie, EntityList.findClassEntry(EntityPigZombie.class, entries));
        assertNull(EntityList.findClassEntry(EntityLiving.class, entries));
    }

    @Test void preservesPriorityOfExplicitModRegistrations() {
        var vanilla = entry(EntityWitch.class, "minecraft:witch", true);
        var mod = entry(EntityWitch.class, "example:custom_witch", false);
        assertEquals(new ResourceLocation("example:custom_witch"), EntityList.computeKey(EntityWitch.class, List.of(vanilla, mod)));
    }
}
