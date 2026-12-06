package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/** Preserves modern loot metadata that has no corresponding 1.12 table fields. */
public final class LootMetadata1122 {
    private LootMetadata1122() {}

    @SuppressWarnings("unchecked")
    private static <T> T read(Class<?> owner, String name, Object value) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return (T) field.get(value);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            throw new IllegalStateException("Cannot read modern loot metadata " + owner.getSimpleName() + "." + name, ex);
        }
    }

    public static List<LootItemCondition> conditions(LootPool pool) {
        return List.copyOf(LootMetadata1122.<List<LootItemCondition>>read(LootPool.class, "conditions", pool));
    }

    public static List<LootItemFunction> functions(LootPool pool) {
        return List.copyOf(LootMetadata1122.<List<LootItemFunction>>read(LootPool.class, "functions", pool));
    }

    public static List<LootPool> pools(LootTable table) {
        return List.copyOf(LootMetadata1122.<List<LootPool>>read(LootTable.class, "pools", table));
    }

    public static void removePool(LootTable table, LootPool pool) {
        List<LootPool> pools = read(LootTable.class, "pools", table);
        if (!pools.remove(pool)) throw new IllegalStateException("Native loot pool is no longer present");
    }

    /** Copies the source's modern-only table metadata onto replacement pools, without mutating either input. */
    public static LootTable withReplacementPools(LootTable source, LootTable replacement) {
        List<LootPool> pools = read(LootTable.class, "pools", replacement);
        List<LootItemFunction> functions = read(LootTable.class, "functions", source);
        Optional<ResourceLocation> sequence = read(LootTable.class, "randomSequence", source);
        var builder = LootTable.lootTable().setParamSet(source.getParamSet());
        sequence.ifPresent(builder::setRandomSequence);
        for (var function : functions) builder.apply(() -> function);
        LootTable result = builder.build();
        for (var pool : pools) result.addPool(pool);
        return result;
    }
}
