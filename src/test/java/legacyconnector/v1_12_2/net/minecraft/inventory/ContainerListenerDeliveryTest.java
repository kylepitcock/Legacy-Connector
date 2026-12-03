package legacyconnector.v1_12_2.net.minecraft.inventory;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_12_2.net.minecraft.item.Item;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.util.NonNullList;
import org.junit.jupiter.api.Test;

class ContainerListenerDeliveryTest {
    static class TestContainer extends Container {
        final InventoryBasic inventory = new InventoryBasic("test", false, 1);
        TestContainer() { addSlotToContainer(new Slot(inventory, 0, 0, 0)); }
        @Override public boolean canInteractWith(EntityPlayer player) { return true; }
    }
    static class Listener implements IContainerListener {
        int slots;
        int failures;
        Runnable onSlot = () -> {};
        final List<Integer> counts = new ArrayList<>();
        @Override public void sendAllContents(Container c, NonNullList<ItemStack> items) {}
        @Override public void sendSlotContents(Container c, int slot, ItemStack stack) {
            slots++;
            if (failures-- > 0) throw new IllegalStateException("test");
            counts.add(stack.getCount());
            onSlot.run();
        }
        @Override public void sendWindowProperty(Container c, int id, int value) {}
        @Override public void sendAllWindowProperties(Container c, IInventory inventory) {}
    }
    @Test void retryOnlyTheFailedListenerWithLatestSlotValue() {
        TestContainer c = new TestContainer();
        Listener failing = new Listener(), healthy = new Listener();
        c.addListener(failing);
        c.addListener(healthy);
        failing.failures = 2;
        c.inventory.setInventorySlotContents(0, new ItemStack(new Item(), 2));
        c.detectAndSendChanges();
        assertEquals(1, failing.slots);
        assertEquals(1, healthy.slots);
        c.inventory.setInventorySlotContents(0, new ItemStack(new Item(), 3));
        c.detectAndSendChanges();
        assertEquals(2, failing.slots);
        assertEquals(2, healthy.slots);
        c.detectAndSendChanges();
        assertEquals(3, failing.slots);
        assertEquals(List.of(3), failing.counts);
        assertEquals(2, healthy.slots);
    }
    @Test void mutationDoesNotInterruptOtherListeners() {
        TestContainer c = new TestContainer();
        Listener mutating = new Listener(), healthy = new Listener();
        c.addListener(mutating);
        c.addListener(healthy);
        Listener added = new Listener();
        mutating.onSlot = () -> { c.removeListener(mutating); c.addListener(added); };
        c.inventory.setInventorySlotContents(0, new ItemStack(new Item(), 1));
        c.detectAndSendChanges();
        assertEquals(1, mutating.slots);
        assertEquals(1, healthy.slots);
        assertFalse(c.mcc$hasListener(mutating));
        assertTrue(c.mcc$hasListener(added));
        assertEquals(0, added.slots);
    }
    @Test void slotReadFailureIsNotReportedAsListenerFailure() {
        Container c = new Container() {
            { addSlotToContainer(new Slot(null, 0, 0, 0) {
                @Override public ItemStack getStack() { throw new IllegalStateException("slot read"); }
            }); }
            @Override public boolean canInteractWith(EntityPlayer player) { return true; }
        };
        IllegalStateException failure = assertThrows(IllegalStateException.class, () -> c.addListener(new Listener()));
        assertEquals("slot read", failure.getMessage());
    }
    @Test void listenerRemovingItselfDuringFailedFullSyncIsNotRetriedAfterReadding() {
        TestContainer c = new TestContainer();
        int[] fullCalls = {0};
        Listener listener = new Listener() {
            @Override public void sendAllContents(Container container, NonNullList<ItemStack> items) {
                if (++fullCalls[0] == 1) {
                    container.removeListener(this);
                    throw new IllegalStateException("removed during full sync");
                }
            }
        };
        c.addListener(listener);
        assertFalse(c.mcc$hasListener(listener));
        c.addListener(listener);
        assertTrue(c.mcc$hasListener(listener));
        assertEquals(2, fullCalls[0]);
        c.detectAndSendChanges();
        assertEquals(2, fullCalls[0]);
    }

}
