package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import java.util.Optional;
import java.util.Random;
import legacyconnector.v1_12_2.net.minecraft.world.storage.loot.LootContext;
import legacyconnector.v1_12_2.net.minecraft.world.storage.loot.conditions.LootCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/** Legacy view of a modern loot condition, retaining the original predicate on reconstruction. */
public final class NativeLootCondition1122 implements LootCondition {
    private final LootItemCondition modern;

    public NativeLootCondition1122(LootItemCondition modern) {
        this.modern = java.util.Objects.requireNonNull(modern);
    }

    public LootItemCondition modern() {
        return modern;
    }

    @Override
    public boolean testCondition(Random random, LootContext context) {
        var current = context.mcc$source();
        if (current == null) {
            var params = context.mcc$params();
            if (params == null) throw new IllegalStateException("Cannot test a modern loot condition without a server context");
            current = new net.minecraft.world.level.storage.loot.LootContext.Builder(params).create(Optional.empty());
        }
        return modern.test(current);
    }
}
