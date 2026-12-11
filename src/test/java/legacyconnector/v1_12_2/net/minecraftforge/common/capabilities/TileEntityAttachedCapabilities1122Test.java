package legacyconnector.v1_12_2.net.minecraftforge.common.capabilities;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound;
import legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagInt;
import legacyconnector.v1_12_2.net.minecraft.tileentity.TileEntity;
import legacyconnector.v1_12_2.net.minecraft.util.EnumFacing;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraftforge.common.MinecraftForge;
import legacyconnector.v1_12_2.net.minecraftforge.event.AttachCapabilitiesEvent;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.junit.jupiter.api.Test;

/**
 * Capabilities a mod attaches to tile entities with {@code AttachCapabilitiesEvent<TileEntity>} (OpenComputers' network node: without them
 * its cases and screens did not connect), and their "ForgeCaps" save data, as Forge 1.12's TileEntity did.
 */
class TileEntityAttachedCapabilities1122Test {
    private static final Capability<Object> NODE = new Capability<>("test_node", null, Object::new);
    private static final ResourceLocation KEY = new ResourceLocation("legacytest", "counter");

    static final class Probe extends TileEntity {
    }

    /** A serializable capability holding one number. */
    static final class Counter implements ICapabilitySerializable<NBTTagInt> {
        final Object node = new Object();
        int value;

        @Override
        public boolean hasCapability(Capability<?> capability, EnumFacing facing) {
            return capability == NODE;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T> T getCapability(Capability<T> capability, EnumFacing facing) {
            return capability == NODE ? (T) node : null;
        }

        @Override
        public NBTTagInt serializeNBT() {
            return new NBTTagInt(value);
        }

        @Override
        public void deserializeNBT(NBTTagInt nbt) {
            value = nbt.getInt();
        }
    }

    public static final class Attacher {
        Counter last;

        @SubscribeEvent
        public void attach(AttachCapabilitiesEvent<TileEntity> event) {
            if (event.getObject() instanceof Probe) {
                last = new Counter();
                event.addCapability(KEY, last);
            }
        }
    }

    @Test
    void attachedCapabilitiesAnswerAndAreSaved() {
        Attacher attacher = new Attacher();
        MinecraftForge.EVENT_BUS.register(attacher);
        try {
            Probe tile = new Probe();
            tile.setPos(new BlockPos(1, 2, 3));
            assertTrue(tile.hasCapability(NODE, EnumFacing.NORTH));
            assertSame(attacher.last.node, tile.getCapability(NODE, EnumFacing.NORTH));

            attacher.last.value = 7;
            NBTTagCompound saved = tile.writeToNBT(new NBTTagCompound());
            assertEquals(7, saved.getCompoundTag("ForgeCaps").getInteger(KEY.toString()));

            Probe loaded = new Probe();
            loaded.readFromNBT(saved);
            assertEquals(7, attacher.last.value);
            assertTrue(loaded.hasCapability(NODE, null));
        } finally {
            MinecraftForge.EVENT_BUS.unregister(attacher);
        }
    }

    @Test
    void withoutAHandlerThereIsNoCapability() {
        Probe tile = new Probe();
        assertFalse(tile.hasCapability(NODE, null));
        assertNull(tile.getCapability(NODE, null));
    }
}
