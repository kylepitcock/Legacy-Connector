package legacyconnector.v1_12_2.net.minecraft.world.storage.loot;

import java.util.Random;

/** 1.12.2 loot number range (a constant when min equals max); {@link #mcc$modern} is the modern number provider. */
public class RandomValueRange {
    private final float min;
    private final float max;
    private final net.minecraft.world.level.storage.loot.providers.number.NumberProvider modern;
    private final net.minecraft.world.level.storage.loot.LootPool modernPool;

    public RandomValueRange(float min, float max) {
        this.min = min;
        this.max = max;
        this.modern = null;
        this.modernPool = null;
    }

    public RandomValueRange(float value) {
        this(value, value);
    }

    private RandomValueRange(float min, float max, net.minecraft.world.level.storage.loot.providers.number.NumberProvider modern,
            net.minecraft.world.level.storage.loot.LootPool modernPool) {
        this.min = min;
        this.max = max;
        this.modern = modern;
        this.modernPool = modernPool;
    }

    /** A lossless view of a modern constant or uniform range; dynamic providers have no 1.12 range equivalent. */
    public static java.util.Optional<RandomValueRange> mcc$view(net.minecraft.world.level.storage.loot.providers.number.NumberProvider provider) {
        return mcc$view(provider, null);
    }

    public static java.util.Optional<RandomValueRange> mcc$view(net.minecraft.world.level.storage.loot.providers.number.NumberProvider provider,
            net.minecraft.world.level.storage.loot.LootPool modernPool) {
        if (provider instanceof net.minecraft.world.level.storage.loot.providers.number.ConstantValue c) {
            return java.util.Optional.of(new RandomValueRange(c.value(), c.value(), provider, modernPool));
        }
        if (provider instanceof net.minecraft.world.level.storage.loot.providers.number.UniformGenerator u
                && u.min() instanceof net.minecraft.world.level.storage.loot.providers.number.ConstantValue min
                && u.max() instanceof net.minecraft.world.level.storage.loot.providers.number.ConstantValue max) {
            return java.util.Optional.of(new RandomValueRange(min.value(), max.value(), provider, modernPool));
        }
        return java.util.Optional.empty();
    }

    public net.minecraft.world.level.storage.loot.LootPool mcc$sourcePool() {
        return modernPool;
    }

    public float getMin() {
        return min;
    }

    public float getMax() {
        return max;
    }

    public int generateInt(Random rand) {
        int lo = (int) Math.floor(min), hi = (int) Math.floor(max);
        return lo >= hi ? lo : rand.nextInt(hi - lo + 1) + lo;
    }

    public float generateFloat(Random rand) {
        return min >= max ? min : rand.nextFloat() * (max - min) + min;
    }

    public boolean isInRange(int value) {
        return value <= max && value >= min;
    }

    public net.minecraft.world.level.storage.loot.providers.number.NumberProvider mcc$modern() {
        if (modern != null) return modern;
        return min == max ? net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(min)
                : net.minecraft.world.level.storage.loot.providers.number.UniformGenerator.between(min, max);
    }

    /** Gson adapter for loot table JSON ({@code 3} or {@code {"min": 1, "max": 3}}). */
    public static class Serializer implements com.google.gson.JsonDeserializer<RandomValueRange>, com.google.gson.JsonSerializer<RandomValueRange> {
        @Override
        public RandomValueRange deserialize(com.google.gson.JsonElement json, java.lang.reflect.Type type, com.google.gson.JsonDeserializationContext context) {
            if (json.isJsonPrimitive()) return new RandomValueRange(json.getAsFloat());
            var o = json.getAsJsonObject();
            return new RandomValueRange(o.get("min").getAsFloat(), o.get("max").getAsFloat());
        }

        @Override
        public com.google.gson.JsonElement serialize(RandomValueRange range, java.lang.reflect.Type type, com.google.gson.JsonSerializationContext context) {
            if (range.min == range.max) return new com.google.gson.JsonPrimitive(range.min);
            var o = new com.google.gson.JsonObject();
            o.addProperty("min", range.min);
            o.addProperty("max", range.max);
            return o;
        }
    }
}
