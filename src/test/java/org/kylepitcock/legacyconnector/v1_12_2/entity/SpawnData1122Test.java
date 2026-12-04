package org.kylepitcock.legacyconnector.v1_12_2.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import legacyconnector.v1_12_2.net.minecraft.entity.passive.EntityVillager;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.registry.IEntityAdditionalSpawnData;
import net.minecraft.SharedConstants;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.EntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SpawnData1122Test {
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
    void initialMetadataArrivesBeforeTheModsAdditionalSpawnPayload() throws ReflectiveOperationException {
        var source = new SpawnVillager();
        source.setProfession(42);
        var target = new SpawnVillager();
        var host = host();
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        try {
            SpawnData1122.write(host, source, buf);
            assertSame(target, SpawnData1122.read(host, target, buf));
            assertEquals(42, target.professionAtRead);
            assertEquals(42, target.getProfession());
            assertEquals(12345, target.payload);
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }

    @Test
    void anUnboundHostStillConsumesItsEntireSpawnRecord() throws ReflectiveOperationException {
        var host = host();
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        try {
            SpawnData1122.write(host, null, buf);
            assertNull(SpawnData1122.read(host, null, buf));
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }

    private static EntityHost1122 host() throws ReflectiveOperationException {
        var unsafeField = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        var host = (EntityHost1122) ((sun.misc.Unsafe) unsafeField.get(null)).allocateInstance(EntityHost1122.class);
        var type = net.minecraft.world.entity.Entity.class.getDeclaredField("type");
        type.setAccessible(true);
        type.set(host, EntityType.PIG);
        return host;
    }

    private static final class SpawnVillager extends EntityVillager implements IEntityAdditionalSpawnData {
        int professionAtRead;
        int payload;

        SpawnVillager() {
            super((net.minecraft.world.entity.LivingEntity) null);
            entityInit();
        }

        @Override
        public void writeSpawnData(ByteBuf buf) {
            buf.writeInt(12345);
        }

        @Override
        public void readSpawnData(ByteBuf buf) {
            professionAtRead = getProfession();
            payload = buf.readInt();
        }
    }
}
