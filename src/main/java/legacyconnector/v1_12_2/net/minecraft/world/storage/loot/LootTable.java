package legacyconnector.v1_12_2.net.minecraft.world.storage.loot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import legacyconnector.v1_12_2.net.minecraft.inventory.IInventory;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;

/**
 * 1.12.2 loot table. A table a mod builds holds legacy pools; a table from the server (the loot table manager, the load event)
 * is a view of the modern table: pools added to it become modern pools, {@code getPool} gives views of the modern pools, and
 * rolling it rolls the modern table (with every legacy entry added to it).
 */
public class LootTable {
    public static final LootTable EMPTY_LOOT_TABLE = new LootTable(new LootPool[0]);

    private final List<LootPool> pools;
    private boolean isFrozen;
    private final net.minecraft.world.level.storage.loot.LootTable mcc$modern;
    private boolean mcc$snapshotValid;
    private boolean mcc$staged;

    public LootTable(LootPool[] pools) {
        this.pools = new ArrayList<>(java.util.Arrays.asList(pools == null ? new LootPool[0] : pools));
        this.mcc$modern = null;
    }

    private LootTable(net.minecraft.world.level.storage.loot.LootTable modern, boolean staged, boolean vanilla, java.util.List<String> sourceNames) {
        this.mcc$staged = staged;
        this.pools = new ArrayList<>();
        this.mcc$modern = modern;
        try {
            var nativePools = org.kylepitcock.legacyconnector.v1_12_2.bridge.LootMetadata1122.pools(modern);
            java.util.Set<String> usedNames = new java.util.HashSet<>();
            int unnamed = 0;
            int position = 0;
            for (var pool : nativePools) {
                String name = sourceNames == null ? pool.getName() : sourceNames.get(position);
                position++;
                // Forge 1.12 supplies names to unnamed vanilla pools in their encounter order.
                if (name == null) name = unnamed++ == 0 ? "main" : "pool" + (unnamed - 1);
                if (!usedNames.add(name)) { pools.clear(); return; }
                var snapshot = LootPool.mcc$snapshot(pool, name, staged, vanilla);
                if (snapshot.isEmpty()) {
                    pools.clear();
                    return;
                }
                pools.add(snapshot.get());
            }
            this.mcc$snapshotValid = true;
        } catch (RuntimeException | LinkageError ex) {
            pools.clear();
        }
    }

    public static LootTable mcc$view(net.minecraft.world.level.storage.loot.LootTable modern) {
        if (modern == null || modern == net.minecraft.world.level.storage.loot.LootTable.EMPTY) return EMPTY_LOOT_TABLE;
        return new LootTable(modern, false, false, null);
    }

    public static LootTable mcc$stagedView(net.minecraft.world.level.storage.loot.LootTable modern) {
        return mcc$stagedView(modern, false);
    }

    public static LootTable mcc$stagedView(net.minecraft.world.level.storage.loot.LootTable modern, boolean vanilla) {
        return new LootTable(modern, true, vanilla, null);
    }

    public static LootTable mcc$stagedView(net.minecraft.world.level.storage.loot.LootTable modern, boolean vanilla, java.util.List<String> sourceNames) {
        return new LootTable(modern, true, vanilla, sourceNames);
    }

    public boolean mcc$hasCompleteSnapshot() { return mcc$snapshotValid; }

    /** The modern table: the one this views, or one built from the legacy pools. */
    public net.minecraft.world.level.storage.loot.LootTable mcc$modern() {
        if (mcc$modern != null && !mcc$staged) return mcc$modern;
        var table = net.minecraft.world.level.storage.loot.LootTable.lootTable().build();
        java.util.Set<String> names = new java.util.HashSet<>();
        for (LootPool p : pools) {
            // the 1.12 deserializer keeps pools of the same name; the modern table refuses them, so later ones go unnamed
            if (p.mcc$isView() || p.getName() == null || names.add(p.getName())) table.addPool(p.mcc$modern());
            else table.addPool(org.kylepitcock.legacyconnector.v1_12_2.bridge.Loot1122.modernPool(p, false));
        }
        return table;
    }

    /** A deliberate whole-table replacement must be independent of native source pools. */
    public boolean mcc$canBuildStandalone() {
        if (mcc$modern != null) return false;
        for (LootPool pool : pools) {
            if (pool.mcc$sourcePool() != null || pool.mcc$conflictingSources()
                    || !org.kylepitcock.legacyconnector.v1_12_2.bridge.Loot1122.canRebuildEntries(pool.mcc$entries())) return false;
            for (LootEntry entry : pool.mcc$entries())
                if (entry instanceof org.kylepitcock.legacyconnector.v1_12_2.bridge.OpaqueNativeLootEntry) return false;
        }
        return true;
    }

    /** Rejects a partial or edited opaque snapshot instead of silently discarding modern loot data. */
    public boolean mcc$canRebuildFrom(LootTable source) {
        if (source.mcc$modern == null || !source.mcc$snapshotValid) return false;
        for (LootPool pool : pools) {
            if (pool.mcc$conflictingSources()) return false;
            if (!org.kylepitcock.legacyconnector.v1_12_2.bridge.Loot1122.canRebuildEntries(pool.mcc$entries())) return false;
            for (LootPool original : source.pools) {
                if (java.util.Objects.equals(pool.getName(), original.getName()) && pool.mcc$sourcePool() != original.mcc$sourcePool()
                        && original.mcc$sourcePool() != null
                        && !org.kylepitcock.legacyconnector.v1_12_2.bridge.LootMetadata1122.functions(original.mcc$sourcePool()).isEmpty()) return false;
            }
        }
        return true;
    }

    public List<ItemStack> generateLootForPools(Random rand, LootContext context) {
        List<ItemStack> out = new ArrayList<>();
        if (mcc$modern != null) {
            var params = context.mcc$params();
            if (params == null) return out;
            for (var s : mcc$modern.getRandomItems(params, rand.nextLong())) out.add(org.kylepitcock.legacyconnector.v1_12_2.bridge.Stacks1122.fromModern(s));
            return out;
        }
        if (context.addLootTable(this)) {
            for (LootPool pool : pools) pool.generateLoot(out, rand, context);
            context.removeLootTable(this);
        }
        return out;
    }

    /** Spreads the generated loot over random empty slots, splitting stacks into the free space (as 1.12 did). */
    public void fillInventory(IInventory inventory, Random rand, LootContext context) {
        List<ItemStack> loot = generateLootForPools(rand, context);
        List<Integer> empty = new ArrayList<>();
        for (int i = 0; i < inventory.getSizeInventory(); i++) {
            ItemStack s = inventory.getStackInSlot(i);
            if (s == null || s.isEmpty()) empty.add(i);
        }
        Collections.shuffle(empty, rand);
        shuffleItems(loot, empty.size(), rand);
        for (ItemStack stack : loot) {
            if (empty.isEmpty()) return;
            int slot = empty.remove(empty.size() - 1);
            inventory.setInventorySlotContents(slot, stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack);
        }
    }

    private static void shuffleItems(List<ItemStack> stacks, int emptySlots, Random rand) {
        List<ItemStack> splittable = new ArrayList<>();
        stacks.removeIf(s -> s == null || s.isEmpty());
        for (var it = stacks.iterator(); it.hasNext();) {
            ItemStack s = it.next();
            if (s.getCount() > 1) {
                splittable.add(s);
                it.remove();
            }
        }
        emptySlots -= stacks.size();
        while (emptySlots > 0 && !splittable.isEmpty()) {
            ItemStack s = splittable.remove(rand.nextInt(splittable.size()));
            int n = 1 + rand.nextInt(Math.max(1, s.getCount() / 2));
            ItemStack part = s.splitStack(n);
            if (s.getCount() > 1 && rand.nextBoolean()) splittable.add(s);
            else stacks.add(s);
            if (part.getCount() > 1 && rand.nextBoolean()) splittable.add(part);
            else stacks.add(part);
            emptySlots--;
        }
        stacks.addAll(splittable);
        Collections.shuffle(stacks, rand);
    }

    public void freeze() {
        this.isFrozen = true;
        for (LootPool p : pools) p.freeze();
    }

    public boolean isFrozen() {
        return isFrozen || mcc$modern != null && mcc$modern.isFrozen();
    }

    private void checkFrozen() {
        if (isFrozen()) throw new RuntimeException("Attempted to modify LootTable after being finalized!");
    }

    /**
     * 1.12 vanilla tables name their pools "main" (or "pool1", "pool2"...); 1.21 tables have unnamed pools, so mods adding entries to
     * {@code getPool("main")} got null. Those legacy names answer the first (or numbered) pool of the modern table.
     */
    private net.minecraft.world.level.storage.loot.LootPool mcc$legacyNamedPool(String name) {
        if (name == null) return null;
        int index;
        if (name.equals("main")) index = 0;
        else if (name.matches("pool[0-9]+")) index = Integer.parseInt(name.substring(4));
        else return null;
        try {
            int unnamed = 0;
            for (var pool : org.kylepitcock.legacyconnector.v1_12_2.bridge.LootMetadata1122.pools(mcc$modern)) {
                if (pool.getName() == null && unnamed++ == index) return pool;
            }
            return null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    public LootPool getPool(String name) {
        if (mcc$modern != null) {
            for (LootPool pool : pools) if (name != null && name.equals(pool.getName())) return pool;
            if (mcc$staged) return null;
            var found = mcc$modern.getPool(name);
            return LootPool.mcc$view(found != null ? found : mcc$legacyNamedPool(name));
        }
        for (LootPool p : pools) if (name != null && name.equals(p.getName())) return p;
        return null;
    }

    /**
     * 1.12's vanilla tables name their (first) pool "main"; 1.21 tables have unnamed pools, so mods adding to "main" get the first one.
     */
    @SuppressWarnings("unchecked")
    private static net.minecraft.world.level.storage.loot.LootPool firstPool(net.minecraft.world.level.storage.loot.LootTable table) {
        try {
            var f = net.minecraft.world.level.storage.loot.LootTable.class.getDeclaredField("pools");
            f.setAccessible(true);
            var list = (List<net.minecraft.world.level.storage.loot.LootPool>) f.get(table);
            return list.isEmpty() ? null : list.get(0);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    public LootPool removePool(String name) {
        checkFrozen();
        if (mcc$modern != null && !mcc$staged) {
            LootPool snapshot = null;
            for (LootPool p : pools) if (java.util.Objects.equals(name, p.getName())) { snapshot = p; break; }
            var nativePool = snapshot != null ? snapshot.mcc$sourcePool() : mcc$modern.getPool(name);
            if (nativePool == null) nativePool = mcc$legacyNamedPool(name);
            if (nativePool == null) return null;
            org.kylepitcock.legacyconnector.v1_12_2.bridge.LootMetadata1122.removePool(mcc$modern, nativePool);
            if (snapshot != null) pools.remove(snapshot);
            return snapshot != null ? snapshot : LootPool.mcc$view(nativePool);
        }
        for (LootPool p : pools) {
            if (name != null && name.equals(p.getName())) {
                pools.remove(p);
                return p;
            }
        }
        return null;
    }

    public void addPool(LootPool pool) {
        checkFrozen();
        if (pool == null) return;
        if (mcc$modern != null && !mcc$staged) {
            mcc$modern.addPool(pool.mcc$modern());
            pools.add(pool);
            return;
        }
        for (LootPool p : pools) {
            if (p == pool || p.getName() != null && p.getName().equals(pool.getName())) {
                throw new RuntimeException("Attempted to add a duplicate pool to loot table: " + pool.getName());
            }
        }
        pools.add(pool);
    }

    /** Gson adapter for loot table JSON (its pools). */
    public static class Serializer implements com.google.gson.JsonDeserializer<LootTable>, com.google.gson.JsonSerializer<LootTable> {
        @Override
        public LootTable deserialize(com.google.gson.JsonElement element, java.lang.reflect.Type type, com.google.gson.JsonDeserializationContext context) {
            var json = element.getAsJsonObject();
            LootPool[] pools = json.has("pools") ? context.deserialize(json.get("pools"), LootPool[].class) : new LootPool[0];
            return new LootTable(pools);
        }

        @Override
        public com.google.gson.JsonElement serialize(LootTable table, java.lang.reflect.Type type, com.google.gson.JsonSerializationContext context) {
            var json = new com.google.gson.JsonObject();
            json.add("pools", context.serialize(table.pools.toArray(new LootPool[0])));
            return json;
        }
    }
}
