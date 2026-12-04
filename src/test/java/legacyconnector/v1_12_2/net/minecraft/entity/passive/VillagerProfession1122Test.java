package legacyconnector.v1_12_2.net.minecraft.entity.passive;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import legacyconnector.v1_12_2.net.minecraft.entity.IEntityLivingData;
import legacyconnector.v1_12_2.net.minecraft.world.DifficultyInstance;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry.VillagerRegistry;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.kylepitcock.legacyconnector.v1_12_2.bridge.Registries1122;

class VillagerProfession1122Test {
    @BeforeAll
    static void bootstrap() throws ReflectiveOperationException {
        var dist = FMLLoader.class.getDeclaredField("dist");
        dist.setAccessible(true);
        dist.set(null, Dist.CLIENT);
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void resolvesTheSynchronizedModProfessionInsteadOfWrappingItsId() {
        VillagerRegistry.mcc$registerVanilla();
        var profession = new VillagerRegistry.VillagerProfession("profession_test:miner", "profession_test:miner.png", "profession_test:zombie.png");
        Registries1122.VILLAGER_PROFESSIONS.register(profession);
        var server = new TestVillager();
        server.setProfession(profession);
        int id = VillagerRegistry.getId(profession);
        assertTrue(id >= 6);

        var client = new TestVillager();
        client.setProfession(id);
        assertEquals(id, client.getProfession());
        assertSame(profession, client.getProfessionForge());

        server.setProfession(1);
        assertSame(VillagerRegistry.LIBRARIAN, server.getProfessionForge());
        server.setProfession(Integer.MAX_VALUE);
        assertSame(VillagerRegistry.FARMER, server.getProfessionForge());
    }

    @Test
    void vanillaSpawnEntryDispatchesToTheForgeOverload() {
        var villager = new TestVillager();
        IEntityLivingData group = new IEntityLivingData() {};
        assertSame(group, villager.onInitialSpawn(null, group));
        assertTrue(villager.spawnCalled);
        assertTrue(villager.forgeCheck);
    }

    private static final class TestVillager extends EntityVillager {
        boolean spawnCalled;
        boolean forgeCheck;

        TestVillager() {
            super((net.minecraft.world.entity.LivingEntity) null);
            entityInit();
        }

        @Override
        public IEntityLivingData finalizeMobSpawn(DifficultyInstance difficulty, IEntityLivingData data, boolean check) {
            spawnCalled = true;
            forgeCheck = check;
            return data;
        }
    }
}
