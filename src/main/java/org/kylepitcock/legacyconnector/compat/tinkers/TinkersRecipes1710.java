package org.kylepitcock.legacyconnector.compat.tinkers;

import com.google.gson.JsonObject;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Map;
import java.util.function.Supplier;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraftforge.fluids.FluidStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import org.kylepitcock.legacyconnector.core.LegacyConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Compat label: keyed by the mod id {@code tconstruct}. When the native Tinkers' Construct is installed, the smeltery melting and the
 * casting table and basin recipes that Tinkers' Construct 1.7.10 and its add-ons registered through {@code Smeltery.addMelting} and
 * {@code LiquidCasting.addCastingRecipe} become native data pack recipes of the native serializers. Only entries whose fluid and items
 * exist natively are written; the others are counted in the log. Switch: {@code bridges.tconstruct1710.enabled}.
 */
public final class TinkersRecipes1710 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Tinkers");
    private static final String CRAFTING = "tconstruct.library.crafting.";

    private TinkersRecipes1710() {}

    public static void register() {
        org.kylepitcock.legacyconnector.core.pack.GeneratedPack.addRecipeContributor(TinkersRecipes1710::contribute);
    }

    private static boolean nativeTinkers() {
        return BuiltInRegistries.RECIPE_SERIALIZER.containsKey(ResourceLocation.fromNamespaceAndPath("tconstruct", "melting"));
    }

    static void contribute(PackType type, Map<String, Supplier<byte[]>> out) {
        if (type != PackType.SERVER_DATA || !LegacyConfig.bridgeEnabled("tconstruct1710") || !nativeTinkers()) return;
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        try {
            int[] counts = new int[4]; // melting written, casting written, skipped, total
            Class<?> smeltery = Class.forName(CRAFTING + "Smeltery", true, loader);
            Map<?, ?> melting = (Map<?, ?>) smeltery.getMethod("getSmeltingList").invoke(null);
            Map<?, ?> temperatures = (Map<?, ?>) smeltery.getMethod("getTemperatureList").invoke(null);
            for (Map.Entry<?, ?> entry : melting.entrySet()) {
                counts[3]++;
                Object wrapper = entry.getKey();
                Item item = (Item) field(wrapper, "item");
                int meta = (Integer) field(wrapper, "meta");
                Integer temperature = (Integer) temperatures.get(wrapper);
                String itemId = itemId(new ItemStack(item, 1, meta));
                String fluid = fluidId((FluidStack) entry.getValue());
                if (itemId == null || fluid == null || temperature == null) {
                    counts[2]++;
                    continue;
                }
                FluidStack result = (FluidStack) entry.getValue();
                put(out, "tinkers_melting_" + counts[0]++, TinkersJson1710.melting(itemId, fluid, result.amount, temperature));
            }
            Class<?> registry = Class.forName("tconstruct.library.TConstructRegistry", true, loader);
            for (boolean basin : new boolean[] {false, true}) {
                Object casting = registry.getMethod(basin ? "getBasinCasting" : "getTableCasting").invoke(null);
                Method list = casting.getClass().getMethod("getCastingRecipes");
                for (Object recipe : (Collection<?>) list.invoke(casting)) {
                    counts[3]++;
                    FluidStack metal = (FluidStack) field(recipe, "castingMetal");
                    ItemStack output = (ItemStack) field(recipe, "output");
                    ItemStack cast = (ItemStack) field(recipe, "cast");
                    String fluid = fluidId(metal);
                    String outputId = output == null ? null : itemId(output);
                    String castId = cast == null ? null : itemId(cast);
                    if (fluid == null || outputId == null || cast != null && castId == null) {
                        counts[2]++;
                        continue;
                    }
                    put(out, "tinkers_casting_" + (basin ? "basin_" : "table_") + counts[1]++, TinkersJson1710.casting(basin, castId,
                            (Boolean) field(recipe, "consumeCast"), fluid, metal.amount, outputId, (Integer) field(recipe, "coolTime")));
                }
            }
            if (counts[3] > 0) {
                LOG.info("Tinkers' Construct 1.7.10 registrations: {} melting and {} casting recipes written for the native mod, {} of {} skipped "
                        + "(no native fluid or item)", counts[0], counts[1], counts[2], counts[3]);
            }
        } catch (ClassNotFoundException ignored) {
            // no legacy Tinkers' Construct API loaded
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LOG.warn("Could not read the legacy Tinkers' Construct smeltery registrations", e);
        }
    }

    private static Object field(Object owner, String name) throws ReflectiveOperationException {
        Field f = owner.getClass().getField(name);
        return f.get(owner);
    }

    private static String itemId(ItemStack legacy) {
        var modern = ItemStack.mcc$toModern(legacy);
        if (modern.isEmpty()) return null;
        return BuiltInRegistries.ITEM.getKey(modern.getItem()).toString();
    }

    private static String fluidId(FluidStack stack) {
        if (stack == null || stack.getFluid() == null) return null;
        return TinkersJson1710.nativeFluid(stack.getFluid().getName(),
                id -> BuiltInRegistries.FLUID.containsKey(ResourceLocation.parse(id)));
    }

    private static void put(Map<String, Supplier<byte[]>> out, String name, JsonObject json) {
        byte[] bytes = json.toString().getBytes(StandardCharsets.UTF_8);
        out.put("data/legacyconnector/recipe/" + name + ".json", () -> bytes);
    }
}
