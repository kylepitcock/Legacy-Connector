package legacyconnector.v1_12_2.net.minecraft.advancements.critereon;

import static org.junit.jupiter.api.Assertions.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import legacyconnector.v1_12_2.net.minecraft.advancements.CriteriaTriggers;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class InventoryChangeTriggerTest {
    @BeforeAll static void bootstrap() throws Exception {
        var dist = net.neoforged.fml.loading.FMLLoader.class.getDeclaredField("dist");
        dist.setAccessible(true);
        dist.set(null, net.neoforged.api.distmarker.Dist.CLIENT);
        net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), java.util.Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    @Test void exposesRegisteredVanillaTrigger() {
        assertNotNull(CriteriaTriggers.INVENTORY_CHANGED);
        assertSame(CriteriaTriggers.INVENTORY_CHANGED, CriteriaTriggers.get(new ResourceLocation("minecraft:inventory_changed")));
    }

    @Test void fullInventoryReachesModernSingleAndMultiItemPredicates() {
        Inventory inventory = new Inventory(null);
        inventory.setItem(0, new ItemStack(Items.STONE));
        inventory.setItem(1, new ItemStack(Items.DIAMOND));
        var single = new net.minecraft.advancements.critereon.InventoryChangeTrigger.TriggerInstance(
                Optional.empty(), net.minecraft.advancements.critereon.InventoryChangeTrigger.TriggerInstance.Slots.ANY,
                List.of(ItemPredicate.Builder.item().of(Items.DIAMOND).build()));
        var multi = new net.minecraft.advancements.critereon.InventoryChangeTrigger.TriggerInstance(
                Optional.empty(), net.minecraft.advancements.critereon.InventoryChangeTrigger.TriggerInstance.Slots.ANY,
                List.of(ItemPredicate.Builder.item().of(Items.STONE).build(), ItemPredicate.Builder.item().of(Items.DIAMOND).build()));
        assertFalse(single.matches(inventory, ItemStack.EMPTY, 0, 39, 2));
        List<ItemStack> candidates = new ArrayList<>();
        InventoryChangeTrigger.forEachCandidate(inventory, candidates::add);
        assertEquals(2, candidates.size());
        assertTrue(candidates.stream().anyMatch(stack -> single.matches(inventory, stack, 0, 39, 2)));
        assertTrue(candidates.stream().anyMatch(stack -> multi.matches(inventory, stack, 0, 39, 2)));
    }

    @Test void legacyListenersAreMatchedAndCanBeRemoved() throws Exception {
        var field = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        var unsafe = (sun.misc.Unsafe) field.get(null);
        var nativeAdvancements = (net.minecraft.server.PlayerAdvancements) unsafe.allocateInstance(net.minecraft.server.PlayerAdvancements.class);
        var advancements = new legacyconnector.v1_12_2.net.minecraft.advancements.PlayerAdvancements(null) {
            @Override public net.minecraft.server.PlayerAdvancements mcc$modern() { return nativeAdvancements; }
        };
        var inventory = new legacyconnector.v1_12_2.net.minecraft.entity.player.InventoryPlayer(null) {
            @Override public int getSizeInventory() { return 2; }
            @Override public legacyconnector.v1_12_2.net.minecraft.item.ItemStack getStackInSlot(int slot) {
                return legacyconnector.v1_12_2.net.minecraft.item.ItemStack.EMPTY;
            }
        };
        var trigger = CriteriaTriggers.INVENTORY_CHANGED;
        var bounds = MinMaxBounds.UNBOUNDED;
        var expected = new InventoryChangeTrigger.Instance(bounds, bounds, new MinMaxBounds(2f, 2f), new legacyconnector.v1_12_2.net.minecraft.advancements.critereon.ItemPredicate[0]);
        var nonmatching = new InventoryChangeTrigger.Instance(bounds, bounds, new MinMaxBounds(1f, 1f), new legacyconnector.v1_12_2.net.minecraft.advancements.critereon.ItemPredicate[0]);
        var matched = new legacyconnector.v1_12_2.net.minecraft.advancements.ICriterionTrigger.Listener<>(expected, null, "matched");
        var missed = new legacyconnector.v1_12_2.net.minecraft.advancements.ICriterionTrigger.Listener<>(nonmatching, null, "missed");
        int[] count = {0};
        matched.mcc$grant = () -> count[0]++;
        missed.mcc$grant = () -> fail("unmatched criterion was granted");
        trigger.addListener(advancements, matched);
        trigger.addListener(advancements, missed);
        trigger.triggerListeners(advancements, inventory);
        assertEquals(1, count[0]);
        trigger.removeListener(advancements, matched);
        trigger.triggerListeners(advancements, inventory);
        assertEquals(1, count[0]);
        trigger.addListener(advancements, matched);
        CriteriaTriggers.removeAllListenersForPlayer(advancements); // logout / reload
        trigger.triggerListeners(advancements, inventory);
        assertEquals(1, count[0]);
        trigger.addListener(advancements, matched); // new registrations after reload
        trigger.triggerListeners(advancements, inventory);
        assertEquals(2, count[0]);
        CriteriaTriggers.removeAllListenersForPlayer(advancements);
    }

    @Test void matchAllListenersBeforeGrantCallbacksMutateInventory() throws Exception {
        var field = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        var unsafe = (sun.misc.Unsafe) field.get(null);
        var nativeAdvancements = (net.minecraft.server.PlayerAdvancements) unsafe.allocateInstance(net.minecraft.server.PlayerAdvancements.class);
        var advancements = new legacyconnector.v1_12_2.net.minecraft.advancements.PlayerAdvancements(null) {
            @Override public net.minecraft.server.PlayerAdvancements mcc$modern() { return nativeAdvancements; }
        };
        boolean[] empty = {true};
        var nonempty = new legacyconnector.v1_12_2.net.minecraft.item.ItemStack(new legacyconnector.v1_12_2.net.minecraft.item.Item());
        var inventory = new legacyconnector.v1_12_2.net.minecraft.entity.player.InventoryPlayer(null) {
            @Override public int getSizeInventory() { return 1; }
            @Override public legacyconnector.v1_12_2.net.minecraft.item.ItemStack getStackInSlot(int slot) {
                return empty[0] ? legacyconnector.v1_12_2.net.minecraft.item.ItemStack.EMPTY : nonempty;
            }
        };
        var trigger = new InventoryChangeTrigger();
        var condition = new InventoryChangeTrigger.Instance(MinMaxBounds.UNBOUNDED, MinMaxBounds.UNBOUNDED,
                new MinMaxBounds(1f, 1f), new legacyconnector.v1_12_2.net.minecraft.advancements.critereon.ItemPredicate[0]);
        var a = new legacyconnector.v1_12_2.net.minecraft.advancements.ICriterionTrigger.Listener<>(condition, null, "a");
        var b = new legacyconnector.v1_12_2.net.minecraft.advancements.ICriterionTrigger.Listener<>(condition, null, "b");
        int[] count = {0};
        a.mcc$grant = b.mcc$grant = () -> { count[0]++; empty[0] = false; };
        trigger.addListener(advancements, a);
        trigger.addListener(advancements, b);
        trigger.triggerListeners(advancements, inventory);
        assertEquals(2, count[0]);
        trigger.removeAllListeners(advancements);
    }

    @Test void emptyInventoryStillFiresSlotOnlyCriteria() {
        Inventory inventory = new Inventory(null);
        var slotsOnly = new net.minecraft.advancements.critereon.InventoryChangeTrigger.TriggerInstance(
                Optional.empty(), net.minecraft.advancements.critereon.InventoryChangeTrigger.TriggerInstance.Slots.ANY, List.of());
        List<ItemStack> candidates = new ArrayList<>();
        InventoryChangeTrigger.forEachCandidate(inventory, candidates::add);
        assertEquals(1, candidates.size());
        assertTrue(candidates.get(0).isEmpty());
        assertTrue(slotsOnly.matches(inventory, candidates.get(0), 0, 41, 0));
    }
}
