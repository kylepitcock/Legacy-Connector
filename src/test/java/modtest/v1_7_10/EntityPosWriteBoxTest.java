package modtest.v1_7_10;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound;
import legacyconnector.v1_7_10.net.minecraft.world.World;
import org.junit.jupiter.api.Test;

/** Mod entities overriding {@code moveEntity} write posX/posY/posZ after offsetting their bounding box, so pos writes must not reset the box. */
class EntityPosWriteBoxTest {
    @org.junit.jupiter.api.BeforeAll
    static void bootstrap() throws Exception {
        var dist = net.neoforged.fml.loading.FMLLoader.class.getDeclaredField("dist");
        dist.setAccessible(true);
        dist.set(null, net.neoforged.api.distmarker.Dist.CLIENT);
        net.neoforged.fml.loading.LoadingModList.of(java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    private static class PlainEntity extends Entity {
        PlainEntity() {
            super((World) null);
        }

        @Override
        public void entityInit() {}

        @Override
        public void readEntityFromNBT(NBTTagCompound tag) {}

        @Override
        public void writeEntityToNBT(NBTTagCompound tag) {}
    }

    private static final class CustomMoveEntity extends PlainEntity {
        @Override
        public void moveEntity(double dx, double dy, double dz) {}
    }

    @Test
    void customMoveEntityOptsOutOfBoxResetOnPosWrite() {
        assertTrue(new PlainEntity().mcc$posWriteMovesBox());
        assertFalse(new CustomMoveEntity().mcc$posWriteMovesBox());
    }

    @Test
    void field70135KDefaultsToTrue() {
        assertTrue(new PlainEntity().field_70135_K);
    }

    @Test
    void hostlessEntityKeepsPersistentBoundingBoxAcrossOffsetsAndSetPosition() {
        PlainEntity fx = new PlainEntity();
        fx.setSize(0.2F, 0.2F);
        fx.setPosition(1.0D, 10.0D, 2.0D);
        var box = Entity.mcc$get$boundingBox(fx);
        assertSame(box, Entity.mcc$get$boundingBox(fx));

        box.offset(0.0D, 0.5D, 0.0D);
        assertEquals(10.5D, Entity.mcc$get$boundingBox(fx).minY, 1e-6D);

        fx.setPosition(1.0D, 12.0D, 2.0D);
        assertEquals(12.0D, Entity.mcc$get$boundingBox(fx).minY, 1e-6D);
    }

    @Test
    void nonLivingHostPreservesStepHeight() throws Exception {
        PlainEntity hostless = new PlainEntity();
        Entity.mcc$set$stepHeight(hostless, 1.5F);
        assertEquals(1.5F, Entity.mcc$get$stepHeight(hostless), 1e-6F);

        var f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        var unsafe = (sun.misc.Unsafe) f.get(null);
        var host = (org.kylepitcock.legacyconnector.v1_7_10.entity.LegacyEntityHost)
                unsafe.allocateInstance(org.kylepitcock.legacyconnector.v1_7_10.entity.LegacyEntityHost.class);
        var legacyField = org.kylepitcock.legacyconnector.v1_7_10.entity.LegacyEntityHost.class.getDeclaredField("legacy");
        legacyField.setAccessible(true);

        PlainEntity hosted = new PlainEntity();
        hosted.mcc$entity = host;
        legacyField.set(host, hosted);

        Entity.mcc$set$stepHeight(hosted, 1.5F);
        assertEquals(1.5F, Entity.mcc$get$stepHeight(hosted), 1e-6F);
        assertEquals(1.5F, host.maxUpStep(), 1e-6F);

        Entity.mcc$set$stepHeight(hosted, 0.6F);
        assertEquals(0.6F, Entity.mcc$get$stepHeight(hosted), 1e-6F);
        assertEquals(0.6F, host.maxUpStep(), 1e-6F);
    }

    @Test
    void clientRemoveNotifiesLegacySetDeadWithoutRecursing() throws Exception {
        var f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        var unsafe = (sun.misc.Unsafe) f.get(null);
        var host = (org.kylepitcock.legacyconnector.v1_7_10.entity.LegacyEntityHost)
                unsafe.allocateInstance(org.kylepitcock.legacyconnector.v1_7_10.entity.LegacyEntityHost.class);
        var legacyField = org.kylepitcock.legacyconnector.v1_7_10.entity.LegacyEntityHost.class.getDeclaredField("legacy");
        legacyField.setAccessible(true);
        var notify = org.kylepitcock.legacyconnector.v1_7_10.entity.LegacyEntityHost.class.getDeclaredMethod("notifyClientRemoved");
        notify.setAccessible(true);

        int[] deadCalls = {0};
        PlainEntity legacy = new PlainEntity() {
            @Override
            public void setDead() {
                deadCalls[0]++;
                try {
                    notify.invoke(host);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }
        };
        legacyField.set(host, legacy);

        notify.invoke(host);
        assertEquals(1, deadCalls[0]);
    }
}
