package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import java.util.Collection;
import java.util.Random;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.world.storage.loot.LootContext;
import legacyconnector.v1_12_2.net.minecraft.world.storage.loot.LootEntry;
import legacyconnector.v1_12_2.net.minecraft.world.storage.loot.conditions.LootCondition;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer;

/** A legacy view of a native entry that keeps the original native object for reconstruction. */
public final class OpaqueNativeLootEntry extends LootEntry {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/Loot1122");
    private static final java.util.concurrent.atomic.AtomicInteger ROLL_FAILURES = new java.util.concurrent.atomic.AtomicInteger();
    private final LootPoolEntryContainer nativeEntry;
    private final String originalName;
    private final int originalWeight;
    private final int originalQuality;
    private final LootCondition[] originalConditions;
    private final boolean syntheticName;

    private OpaqueNativeLootEntry(LootPoolEntryContainer nativeEntry, String name, int weight, int quality, boolean syntheticName) {
        super(weight, quality, new LootCondition[0], name);
        this.nativeEntry = nativeEntry;
        this.originalName = name;
        this.originalWeight = weight;
        this.originalQuality = quality;
        this.originalConditions = this.conditions;
        this.syntheticName = syntheticName;
    }

    static OpaqueNativeLootEntry create(LootPoolEntryContainer entry, String name, boolean syntheticName)
            throws ReflectiveOperationException {
        int weight = 1, quality = 0;
        if (entry instanceof LootPoolSingletonContainer) {
            var w = LootPoolSingletonContainer.class.getDeclaredField("weight");
            var q = LootPoolSingletonContainer.class.getDeclaredField("quality");
            w.setAccessible(true);
            q.setAccessible(true);
            weight = w.getInt(entry);
            quality = q.getInt(entry);
        }
        return new OpaqueNativeLootEntry(entry, name, weight, quality, syntheticName);
    }

    /** Synthetic names identify otherwise unnamed native entries only within this pool snapshot. */
    public boolean mcc$hasSyntheticName() { return syntheticName; }

    /** False when legacy code edited state which cannot safely be transferred to the native entry. */
    public boolean mcc$canRebuild() {
        return java.util.Objects.equals(originalName, entryName) && weight == originalWeight
                && quality == originalQuality && conditions == originalConditions && conditions.length == 0;
    }

    LootPoolEntryContainer mcc$nativeEntry() {
        if (!mcc$canRebuild()) throw new UnsupportedOperationException("Cannot apply legacy edits to an opaque native loot entry: " + originalName);
        return nativeEntry;
    }

    /**
     * Expand the native entry when called directly by legacy code. Rebuilding a native pool is
     * preferred: composite entries can expand to several choices, whose weights are normally
     * combined with the other entries of that pool.
     */
    @Override public void addLoot(Collection<ItemStack> stacks, Random rand, LootContext context) {
        if (nativeEntry instanceof Loot1122.LegacyEntry)
            throw new UnsupportedOperationException("Cannot directly roll a staged legacy loot entry");
        try {
            var params = context == null ? null : context.mcc$params();
            if (params == null) throw new IllegalStateException("Native loot parameters are unavailable");
            var nativeContext = new net.minecraft.world.level.storage.loot.LootContext.Builder(params).create(java.util.Optional.empty());
            var choices = new java.util.ArrayList<net.minecraft.world.level.storage.loot.entries.LootPoolEntry>();
            nativeEntry.expand(nativeContext, choices::add);
            int total = 0;
            for (var choice : choices) total += Math.max(0, choice.getWeight(context.getLuck()));
            if (total <= 0) return;
            int pick = rand.nextInt(total);
            for (var choice : choices) {
                pick -= Math.max(0, choice.getWeight(context.getLuck()));
                if (pick < 0) {
                    choice.createItemStack(stack -> stacks.add(Stacks1122.fromModern(stack)), nativeContext);
                    return;
                }
            }
        } catch (RuntimeException | LinkageError failure) {
            int count = ROLL_FAILURES.incrementAndGet();
            if (count <= 3 || count % 200 == 0)
                LOG.warn("Could not directly roll native loot entry {} ({} failures so far)", originalName, count, failure);
        }
    }
}
