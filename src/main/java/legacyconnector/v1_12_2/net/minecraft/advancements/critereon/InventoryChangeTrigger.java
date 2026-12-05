package legacyconnector.v1_12_2.net.minecraft.advancements.critereon;

import legacyconnector.v1_12_2.net.minecraft.advancements.ICriterionTrigger;
import legacyconnector.v1_12_2.net.minecraft.advancements.PlayerAdvancements;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;

/**
 * Vanilla's inventory_changed trigger. Firing it fires the game's trigger (whose listeners are the game's advancements); its instances test
 * a player inventory (occupied, full and empty slot counts and items that must be in it) as 1.12 did.
 */
public class InventoryChangeTrigger implements ICriterionTrigger<InventoryChangeTrigger.Instance> {
    private static final ResourceLocation ID = new ResourceLocation("inventory_changed");
    // Key by the native object, not the short-lived legacy wrapper returned by getAdvancements().
    private static final java.util.Set<String> REPORTED = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final ThreadLocal<net.minecraft.server.level.ServerPlayer> SUPPRESS_NATIVE = new ThreadLocal<>();
    private final java.util.Map<net.minecraft.server.PlayerAdvancements, java.util.Set<ICriterionTrigger.Listener<Instance>>> listeners =
            new java.util.WeakHashMap<>();

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public void addListener(PlayerAdvancements playerAdvancementsIn, ICriterionTrigger.Listener<Instance> listener) {
        var key = playerAdvancementsIn == null ? null : playerAdvancementsIn.mcc$modern();
        if (key == null || listener == null) return;
        synchronized (listeners) { listeners.computeIfAbsent(key, k -> new java.util.HashSet<>()).add(listener); }
    }

    @Override
    public void removeListener(PlayerAdvancements playerAdvancementsIn, ICriterionTrigger.Listener<Instance> listener) {
        var key = playerAdvancementsIn == null ? null : playerAdvancementsIn.mcc$modern();
        if (key == null) return;
        synchronized (listeners) {
            var set = listeners.get(key);
            if (set != null && set.remove(listener) && set.isEmpty()) listeners.remove(key);
        }
    }

    @Override
    public void removeAllListeners(PlayerAdvancements playerAdvancementsIn) {
        var key = playerAdvancementsIn == null ? null : playerAdvancementsIn.mcc$modern();
        if (key != null) synchronized (listeners) { listeners.remove(key); }
    }

    @Override
    public Instance deserializeInstance(com.google.gson.JsonObject json, com.google.gson.JsonDeserializationContext context) {
        for (String key : json.keySet()) {
            if (!key.equals("slots") && !key.equals("items")) throw new com.google.gson.JsonSyntaxException("Unsupported inventory condition " + key);
        }
        com.google.gson.JsonObject slots = json.has("slots") ? json.getAsJsonObject("slots") : new com.google.gson.JsonObject();
        for (String key : slots.keySet()) {
            if (!key.equals("occupied") && !key.equals("full") && !key.equals("empty"))
                throw new com.google.gson.JsonSyntaxException("Unsupported inventory slot condition " + key);
        }
        return new Instance(MinMaxBounds.deserialize(slots.get("occupied")), MinMaxBounds.deserialize(slots.get("full")),
                MinMaxBounds.deserialize(slots.get("empty")), ItemPredicate.deserializeArray(json.get("items")));
    }

    public void trigger(legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayerMP player,
            legacyconnector.v1_12_2.net.minecraft.entity.player.InventoryPlayer inventory) {
        var sp = player == null ? null : player.mcc$serverPlayer();
        if (sp == null || inventory == null || inventory.player == null || inventory.player.mcc$player() == null) return;
        triggerListeners(player.getAdvancements(), inventory);
        var modernInventory = inventory.player.mcc$player().getInventory();
        // 1.12 re-evaluates the complete inventory. 1.21 optimizes one-item predicates by testing
        // only the changed stack, which the legacy two-argument API does not provide.
        forEachCandidate(modernInventory, stack -> {
            var previous = SUPPRESS_NATIVE.get();
            SUPPRESS_NATIVE.set(sp);
            try {
                net.minecraft.advancements.CriteriaTriggers.INVENTORY_CHANGED.trigger(sp, modernInventory, stack);
            } finally {
                if (previous == null) SUPPRESS_NATIVE.remove();
                else SUPPRESS_NATIVE.set(previous);
            }
        });
    }

    /** Re-evaluate legacy listeners against the supplied native inventory without re-firing its trigger. */
    public void mcc$nativeInventoryChanged(net.minecraft.server.level.ServerPlayer player, net.minecraft.world.entity.player.Inventory inventory) {
        if (player == null || inventory == null) return;
        if (SUPPRESS_NATIVE.get() == player) {
            // Consume only this forwarded invocation; nested genuine changes still reach listeners.
            SUPPRESS_NATIVE.remove();
            return;
        }
        synchronized (listeners) {
            var set = listeners.get(player.getAdvancements());
            if (set == null || set.isEmpty()) return;
        }
        var wrapped = org.kylepitcock.legacyconnector.v1_12_2.bridge.EntityBridge1122.wrap(player);
        if (!(wrapped instanceof legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayerMP legacy)) return;
        java.util.List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> stacks = new java.util.ArrayList<>();
        for (int i = 0; i < inventory.getContainerSize(); i++)
            stacks.add(org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122.fromModern(inventory.getItem(i)));
        triggerListeners(legacy.getAdvancements(), new InventorySnapshot(stacks));
    }

    void triggerListeners(PlayerAdvancements advancements, legacyconnector.v1_12_2.net.minecraft.entity.player.InventoryPlayer inventory) {
        java.util.List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> stacks = new java.util.ArrayList<>();
        for (int i = 0; i < inventory.getSizeInventory(); i++) stacks.add(inventory.getStackInSlot(i));
        triggerListeners(advancements, new InventorySnapshot(stacks));
    }

    private void triggerListeners(PlayerAdvancements advancements, InventorySnapshot inventory) {
        java.util.List<ICriterionTrigger.Listener<Instance>> snapshot;
        synchronized (listeners) {
            var set = listeners.get(advancements.mcc$modern());
            snapshot = set == null ? java.util.List.of() : java.util.List.copyOf(set);
        }
        java.util.List<ICriterionTrigger.Listener<Instance>> matched = new java.util.ArrayList<>();
        for (var listener : snapshot) {
            try {
                if (listener.getCriterionInstance().test(inventory)) matched.add(listener);
            } catch (Throwable failure) {
                reportFailure(failure);
            }
        }
        for (var listener : matched) {
            try { listener.grantCriterion(advancements); }
            catch (Throwable failure) { reportFailure(failure); }
        }
    }

    private static final class InventorySnapshot {
        final java.util.List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> present = new java.util.ArrayList<>();
        int full, empty;
        InventorySnapshot(java.util.List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> stacks) {
            for (var stack : stacks) {
                if (stack == null || stack.isEmpty()) empty++;
                else {
                    present.add(stack);
                    if (stack.getCount() >= stack.getMaxStackSize()) full++;
                }
            }
        }
    }

    private static void reportFailure(Throwable failure) {
        if (failure instanceof VirtualMachineError fatal) throw fatal;
        if (failure instanceof ThreadDeath fatal) throw fatal;
        if (REPORTED.add(failure.getClass().getName()))
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Advancements1122").warn("Legacy inventory criterion failed", failure);
    }

    static void forEachCandidate(net.minecraft.world.entity.player.Inventory inventory,
            java.util.function.Consumer<net.minecraft.world.item.ItemStack> trigger) {
        java.util.List<net.minecraft.world.item.ItemStack> candidates = new java.util.ArrayList<>();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            var stack = inventory.getItem(i);
            if (!stack.isEmpty()) candidates.add(stack.copy());
        }
        if (candidates.isEmpty()) candidates.add(net.minecraft.world.item.ItemStack.EMPTY);
        candidates.forEach(trigger);
    }

    public static class Instance extends AbstractCriterionInstance {
        private final MinMaxBounds occupied;
        private final MinMaxBounds full;
        private final MinMaxBounds empty;
        private final ItemPredicate[] items;

        public Instance(MinMaxBounds occupied, MinMaxBounds full, MinMaxBounds empty, ItemPredicate[] items) {
            super(ID);
            this.occupied = occupied;
            this.full = full;
            this.empty = empty;
            this.items = items;
        }

        /** Whether the inventory meets the slot counts and holds every listed item. */
        public boolean test(legacyconnector.v1_12_2.net.minecraft.entity.player.InventoryPlayer inventory) {
            java.util.List<legacyconnector.v1_12_2.net.minecraft.item.ItemStack> stacks = new java.util.ArrayList<>();
            for (int i = 0; i < inventory.getSizeInventory(); i++) stacks.add(inventory.getStackInSlot(i));
            return test(new InventorySnapshot(stacks));
        }

        private boolean test(InventorySnapshot inventory) {
            if (!full.test(inventory.full) || !empty.test(inventory.empty) || !occupied.test(inventory.present.size())) return false;
            if (items.length == 0) return true;
            if (inventory.present.isEmpty()) return false;
            if (items.length == 1) {
                for (var stack : inventory.present) if (items[0].test(stack)) return true;
                return false;
            }
            java.util.List<ItemPredicate> missing = new java.util.ArrayList<>(java.util.Arrays.asList(items));
            for (var stack : inventory.present) {
                missing.removeIf(p -> p.test(stack));
                if (missing.isEmpty()) return true;
            }
            return false;
        }
    }
}
