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
}
