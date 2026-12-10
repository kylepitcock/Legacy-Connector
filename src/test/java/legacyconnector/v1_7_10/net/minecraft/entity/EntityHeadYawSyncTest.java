package legacyconnector.v1_7_10.net.minecraft.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;

import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound;
import legacyconnector.v1_7_10.net.minecraft.world.World;
import net.minecraft.client.player.RemotePlayer;
import org.junit.jupiter.api.Test;

/** Verifies {@link Entity#mcc$set$rotationYaw} and {@code prevRotationYaw} mirror to {@code RemotePlayer} head yaw. */
class EntityHeadYawSyncTest {
    private static final class DummyEntity extends Entity {
        DummyEntity() {
            super((World) null);
        }

        @Override
        public void entityInit() {}

        @Override
        public void readEntityFromNBT(NBTTagCompound tag) {}

        @Override
        public void writeEntityToNBT(NBTTagCompound tag) {}
    }

    @org.junit.jupiter.api.BeforeAll
    static void bootstrap() throws Exception {
        var dist = net.neoforged.fml.loading.FMLLoader.class.getDeclaredField("dist");
        dist.setAccessible(true);
        dist.set(null, net.neoforged.api.distmarker.Dist.CLIENT);
        net.neoforged.fml.loading.LoadingModList.of(java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    @Test
    void rotationYawWritesSyncRemotePlayerHeadYaw() throws Exception {
        var f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        RemotePlayer rp = (RemotePlayer) ((sun.misc.Unsafe) f.get(null)).allocateInstance(RemotePlayer.class);

        DummyEntity dummy = new DummyEntity();
        dummy.mcc$entity = rp;

        Entity.mcc$set$rotationYaw(dummy, 125.5F);
        Entity.mcc$set$prevRotationYaw(dummy, 120.25F);

        assertEquals(125.5F, rp.getYRot(), 1e-6F);
        assertEquals(125.5F, rp.getYHeadRot(), 1e-6F);
        assertEquals(120.25F, rp.yRotO, 1e-6F);
        assertEquals(120.25F, rp.yHeadRotO, 1e-6F);
    }
}
