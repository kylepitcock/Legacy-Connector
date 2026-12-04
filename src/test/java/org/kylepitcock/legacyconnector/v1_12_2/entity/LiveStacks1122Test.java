package org.kylepitcock.legacyconnector.v1_12_2.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class LiveStacks1122Test {
    @BeforeAll
    static void bootstrap() throws Exception {
        var dist = net.neoforged.fml.loading.FMLLoader.class.getDeclaredField("dist");
        dist.setAccessible(true);
        dist.set(null, net.neoforged.api.distmarker.Dist.CLIENT);
        net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    @Test
    void anotherSlotKeySeesPendingTagChangesAndKeepsStackIdentity() {
        Object owner = new Object();
        Slot slot = new Slot(new ItemStack(Items.STICK, 4));
        try {
            var held = LiveStacks1122.view(owner, "hand", slot);
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("Mode", 1);
            held.setTagCompound(tag);

            var inventory = LiveStacks1122.view(owner, "inventory", slot);
            assertSame(held, inventory);
            assertEquals(1, inventory.getTagCompound().getInteger("Mode"));
            assertEquals(1, slot.stack.get(DataComponents.CUSTOM_DATA).copyTag().getInt("Mode"));

            inventory.getTagCompound().setInteger("Mode", 2);
            assertSame(inventory, LiveStacks1122.view(owner, "hand", slot));
            assertEquals(2, slot.stack.get(DataComponents.CUSTOM_DATA).copyTag().getInt("Mode"));
        } finally {
            LiveStacks1122.forget(owner, "hand");
            LiveStacks1122.forget(owner, "inventory");
        }
    }

    @Test
    void anotherSlotKeySeesAStackConsumedBeforeTheRead() {
        Object owner = new Object();
        Slot slot = new Slot(new ItemStack(Items.STICK));
        try {
            var held = LiveStacks1122.view(owner, "hand", slot);
            held.setCount(0);

            assertTrue(LiveStacks1122.view(owner, "inventory", slot).isEmpty());
            assertTrue(slot.stack.isEmpty());
        } finally {
            LiveStacks1122.forget(owner, "hand");
            LiveStacks1122.forget(owner, "inventory");
        }
    }

    @Test
    void anotherSlotKeyRetainsModernComponentsWhenOnlyTheCountChanges() {
        Object owner = new Object();
        Slot slot = new Slot(new ItemStack(Items.STICK, 4));
        slot.stack.set(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        slot.stack.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Named"));
        try {
            var held = LiveStacks1122.view(owner, "hand", slot);
            held.shrink(1);

            assertSame(held, LiveStacks1122.view(owner, "inventory", slot));
            assertEquals(3, slot.stack.getCount());
            assertEquals("Named", slot.stack.getHoverName().getString());
        } finally {
            LiveStacks1122.forget(owner, "hand");
            LiveStacks1122.forget(owner, "inventory");
        }
    }

    private static final class Slot implements LiveStacks1122.Slot {
        ItemStack stack;

        Slot(ItemStack stack) {
            this.stack = stack;
        }

        @Override
        public ItemStack get() {
            return stack;
        }

        @Override
        public void set(ItemStack stack) {
            this.stack = stack;
        }
    }
}
