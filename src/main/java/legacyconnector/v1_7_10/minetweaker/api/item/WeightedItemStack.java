package legacyconnector.v1_7_10.minetweaker.api.item;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class WeightedItemStack {
    private final IItemStack stack;
    private final float chance;
    public WeightedItemStack(IItemStack stack, float chance) { this.stack = stack; this.chance = chance; }
    public IItemStack getStack() { return stack; }
    public float getChance() { return chance; }
    public float getPercent() { return chance * 100; }
    public static List<IItemStack> pickRandomDrops(Random random, WeightedItemStack... drops) {
        List<IItemStack> out = new ArrayList<>();
        if (drops != null) for (WeightedItemStack d : drops) if (random.nextFloat() < d.chance) out.add(d.stack);
        return out;
    }
    @Override public int hashCode() { return 31 * java.util.Objects.hashCode(stack) + Float.hashCode(chance); }
    @Override public boolean equals(Object o) {
        return o instanceof WeightedItemStack w && java.util.Objects.equals(stack, w.stack) && chance == w.chance;
    }
}
