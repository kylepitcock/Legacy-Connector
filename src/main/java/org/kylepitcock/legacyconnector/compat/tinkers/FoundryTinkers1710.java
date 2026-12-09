package org.kylepitcock.legacyconnector.compat.tinkers;

import com.google.gson.JsonObject;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraftforge.fluids.Fluid;
import legacyconnector.v1_7_10.net.minecraftforge.fluids.FluidStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.neoforged.fml.ModList;
import org.kylepitcock.legacyconnector.core.LegacyConfig;
import org.kylepitcock.legacyconnector.core.pack.GeneratedPack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Compat label: keyed by the mod ids {@code tconstruct} (legacy) and {@code modernfoundry} (native, the 1.21.1 Tinkers' Construct
 * successor). Mirrors {@code FoundryMaterials1122} for the 1.7.10 lane: the legacy Tinkers' Construct library keeps running for the
 * add-ons that call it, and everything it and its add-ons register is also written as Modern Foundry data: tool materials (definition,
 * stats, traits, bow limbs), the items that make parts of a material, the molten fluid casting and melting of materials, smeltery
 * melting, casting table and basin recipes, alloys, smeltery fuels, and alternative inputs for native modifiers. Switch:
 * {@code bridges.tconstruct1710.enabled}. What has no Modern Foundry counterpart (tool types, tool parts' item classes, custom
 * modifiers, drying rack) stays in the legacy library and is counted in the log.
 */
public final class FoundryTinkers1710 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/FoundryTinkers");
    private static final String LIB = "tconstruct.library.";

    private FoundryTinkers1710() {}

    public static void register() {
        GeneratedPack.addRecipeContributor(FoundryTinkers1710::contribute);
    }

    static void contribute(PackType type, Map<String, Supplier<byte[]>> out) {
        if (type != PackType.SERVER_DATA || !LegacyConfig.bridgeEnabled("tconstruct1710")) return;
        String nativeId = NativeTinkers.id();
        if (nativeId == null) return;
        FoundryData1710.NS = nativeId;
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        try {
            Class<?> registry = Class.forName(LIB + "TConstructRegistry", true, loader);
            Writer w = new Writer(out);
            Set<String> nativeMaterials = nativeNames("tinkering/materials/definition");
            Set<String> nativeModifiers = nativeNames("tinkering/modifiers");
            Map<String, String> materialIds = materials(registry, w, nativeMaterials);
            materialItems(loader, w, materialIds);
            smeltery(loader, registry, w);
            modifiers(registry, w, nativeModifiers);
            report(loader, registry, w);
        } catch (ClassNotFoundException ignored) {
            // no legacy Tinkers' Construct library loaded
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LOG.warn("Could not read the legacy Tinkers' Construct registrations", e);
        }
    }

    /** Counts what was written and skipped, and the files. */
    private static final class Writer {
        final Map<String, Supplier<byte[]>> out;
        final Map<String, int[]> counts = new LinkedHashMap<>(); // kind -> {written, skipped}
        Writer(Map<String, Supplier<byte[]>> out) { this.out = out; }

        void written(String kind) { counts.computeIfAbsent(kind, k -> new int[2])[0]++; }
        void skipped(String kind) { counts.computeIfAbsent(kind, k -> new int[2])[1]++; }

        int next(String kind) { return counts.computeIfAbsent(kind, k -> new int[2])[0]; }

        void put(String path, JsonObject json, String kind) {
            byte[] bytes = json.toString().getBytes(StandardCharsets.UTF_8);
            out.put(path, () -> bytes);
            written(kind);
        }

        void recipe(String kind, JsonObject json) {
            put("data/legacyconnector/recipe/foundry/" + kind + "_" + next(kind) + ".json", json, kind);
        }
    }

    // ---- materials ---------------------------------------------------------------------------------------------------------------

    /** Writes the materials Modern Foundry lacks; returns the legacy material name (snake_case) to native material id for all of them. */
    private static Map<String, String> materials(Class<?> registry, Writer w, Set<String> nativeMaterials) throws ReflectiveOperationException {
        Map<?, ?> tool = (Map<?, ?>) registry.getField("toolMaterials").get(null);
        Map<?, ?> bows = (Map<?, ?>) registry.getField("bowMaterials").get(null);
        Map<String, String> ids = new LinkedHashMap<>(); // legacy material id (as string) -> native id
        for (Map.Entry<?, ?> e : tool.entrySet()) {
            Object m = e.getValue();
            String name = (String) get(m, "materialName");
            String snake = FoundryData1710.snake(name);
            if (snake.isEmpty()) {
                w.skipped("materials");
                continue;
            }
            if (nativeMaterials.contains(snake)) {
                ids.put(String.valueOf(e.getKey()), FoundryData1710.NS + ":" + snake);
                w.skipped("materials (already native)");
                continue;
            }
            Object bow = bows.get(e.getKey());
            FoundryData1710.Material material = new FoundryData1710.Material(name, (Integer) get(m, "harvestLevel"), (Integer) get(m, "durability"),
                    (Integer) get(m, "miningspeed"), (Integer) get(m, "attack"), (Float) get(m, "handleModifier"), (Integer) get(m, "reinforced"),
                    (Float) get(m, "stonebound"), bow == null ? null : (Integer) get(bow, "drawspeed"), bow == null ? null : (Float) get(bow, "flightSpeedMax"),
                    bow == null ? null : (Integer) get(bow, "durability"), true);
            String base = "data/" + FoundryData1710.MATERIAL_NS + "/tinkering/materials/";
            w.put(base + "definition/" + snake + ".json", FoundryData1710.definition(material), "materials");
            w.put(base + "stats/" + snake + ".json", FoundryData1710.stats(material), "material stats");
            JsonObject traits = FoundryData1710.traits(material);
            if (traits != null) w.put(base + "traits/" + snake + ".json", traits, "material traits");
            ids.put(String.valueOf(e.getKey()), FoundryData1710.MATERIAL_NS + ":" + snake);
        }
        return ids;
    }

    /** {@code PatternBuilder.registerMaterial / registerFullMaterial}: items that make parts of a material, and what they melt to. */
    private static void materialItems(ClassLoader loader, Writer w, Map<String, String> materialIds) throws ReflectiveOperationException {
        Class<?> builderClass = Class.forName(LIB + "crafting.PatternBuilder", true, loader);
        Object builder = builderClass.getField("instance").get(null);
        List<?> keys = (List<?>) builderClass.getField("materials").get(builder);
        Map<?, ?> sets = (Map<?, ?>) builderClass.getField("materialSets").get(builder);
        Class<?> smelteryClass = Class.forName(LIB + "crafting.Smeltery", true, loader);
        Set<String> seen = new HashSet<>();
        for (Object key : keys) {
            String setKey = (String) get(key, "key");
            Object set = sets.get(setKey);
            String materialId = set == null ? null : materialIds.get(String.valueOf(get(set, "materialID")));
            Item item = (Item) get(key, "item");
            int damage = (Integer) get(key, "damage");
            int value = (Integer) get(key, "value");
            String itemId = item == null ? null : itemId(new ItemStack(item, 1, damage));
            if (materialId == null || itemId == null) {
                w.skipped("material items");
                continue;
            }
            if (!seen.add(itemId + ">" + materialId)) continue;
            w.recipe("material", FoundryData1710.materialItem("legacyconnector:foundry/material_" + w.next("material"),
                    new FoundryData1710.MaterialItem(itemId, setKey, value), materialId));
            // The material's molten form: what the item melts into, scaled to one unit.
            FluidStack melt = (FluidStack) smelteryClass.getMethod("getSmelteryResult", ItemStack.class).invoke(null, new ItemStack(item, 1, damage));
            Integer temperature = (Integer) smelteryClass.getMethod("getLiquifyTemperature", ItemStack.class).invoke(null, new ItemStack(item, 1, damage));
            String fluid = melt == null ? null : fluidId(melt);
            if (fluid != null && temperature != null && value >= 2 && !materialId.startsWith(FoundryData1710.NS + ":")) {
                int unit = FoundryData1710.amount(melt.amount * 2 / value);
                String base = "legacyconnector:foundry/";
                w.recipe("material_fluid", FoundryData1710.materialFluid(base + "material_fluid_" + w.next("material_fluid"), fluid, unit, materialId, temperature));
                w.recipe("material_melting", FoundryData1710.materialMelting(base + "material_melting_" + w.next("material_melting"), materialId, fluid, unit, temperature));
            }
        }
    }

    // ---- smeltery ----------------------------------------------------------------------------------------------------------------

    private static void smeltery(ClassLoader loader, Class<?> registry, Writer w) throws ReflectiveOperationException {
        Class<?> smeltery = Class.forName(LIB + "crafting.Smeltery", true, loader);
        Map<?, ?> melting = (Map<?, ?>) smeltery.getMethod("getSmeltingList").invoke(null);
        Map<?, ?> temperatures = (Map<?, ?>) smeltery.getMethod("getTemperatureList").invoke(null);
        for (Map.Entry<?, ?> entry : melting.entrySet()) {
            Item item = (Item) get(entry.getKey(), "item");
            int meta = (Integer) get(entry.getKey(), "meta");
            Integer temperature = (Integer) temperatures.get(entry.getKey());
            FluidStack result = (FluidStack) entry.getValue();
            String itemId = item == null ? null : itemId(new ItemStack(item, 1, meta));
            String fluid = fluidId(result);
            if (FoundryData1710.coveredNatively(itemId)) {
                w.skipped("melting (vanilla, native has its own)");
                continue;
            }
            if (itemId == null || fluid == null || temperature == null) {
                w.skipped("melting");
                continue;
            }
            w.recipe("melting", FoundryData1710.melting("legacyconnector:foundry/melting_" + w.next("melting"), itemId, fluid, result.amount, temperature));
        }
        for (boolean basin : new boolean[] {false, true}) {
            Object casting = registry.getMethod(basin ? "getBasinCasting" : "getTableCasting").invoke(null);
            if (casting == null) continue; // the old mod creates these when it starts, and it does not run next to a native one
            for (Object recipe : (Collection<?>) casting.getClass().getMethod("getCastingRecipes").invoke(casting)) {
                FluidStack metal = (FluidStack) get(recipe, "castingMetal");
                ItemStack output = (ItemStack) get(recipe, "output");
                ItemStack cast = (ItemStack) get(recipe, "cast");
                String fluid = fluidId(metal);
                String outputId = output == null ? null : itemId(output);
                String castId = cast == null ? null : itemId(cast);
                if (FoundryData1710.coveredNatively(outputId)) {
                    w.skipped("casting (vanilla output, native has its own)");
                    continue;
                }
                if (fluid == null || outputId == null || cast != null && castId == null) {
                    w.skipped("casting");
                    continue;
                }
                String kind = basin ? "casting_basin" : "casting_table";
                w.recipe(kind, FoundryData1710.casting("legacyconnector:foundry/" + kind + "_" + w.next(kind), basin, castId,
                        (Boolean) get(recipe, "consumeCast"), fluid, metal.amount, outputId, (Integer) get(recipe, "coolTime")));
            }
        }
        for (Object alloy : (List<?>) smeltery.getMethod("getAlloyList").invoke(null)) {
            FluidStack result = (FluidStack) get(alloy, "result");
            List<String> inputs = new ArrayList<>();
            List<Integer> amounts = new ArrayList<>();
            boolean ok = fluidId(result) != null;
            for (Object mixer : (List<?>) get(alloy, "mixers")) {
                String id = fluidId((FluidStack) mixer);
                if (id == null) ok = false;
                else {
                    inputs.add(id);
                    amounts.add(((FluidStack) mixer).amount);
                }
            }
            if (!ok || inputs.size() < 2) {
                w.skipped("alloys");
                continue;
            }
            String resultId = fluidId(result);
            if (alreadyNative(resultId)) {
                w.skipped("alloys (native has its own)");
                continue;
            }
            w.recipe("alloy", FoundryData1710.alloy("legacyconnector:foundry/alloy_" + w.next("alloy"), inputs, amounts, resultId, result.amount, 700));
        }
        Field fuels = smeltery.getDeclaredField("smelteryFuels");
        fuels.setAccessible(true);
        Map<?, ?> fuelMap = (Map<?, ?>) fuels.get(smeltery.getField("instance").get(null));
        for (Map.Entry<?, ?> e : fuelMap.entrySet()) {
            Integer[] data = (Integer[]) e.getValue();
            String id = nativeFluidOf((Fluid) e.getKey());
            if (id == null || id.equals("minecraft:lava") || id.equals(FoundryData1710.NS + ":blazing_blood") || data == null || data.length < 2) {
                w.skipped("fuels");
                continue;
            }
            w.recipe("melting_fuel", FoundryData1710.fuel("legacyconnector:foundry/fuel_" + w.next("melting_fuel"), id, data[0], data[1]));
        }
    }

    // ---- modifiers ---------------------------------------------------------------------------------------------------------------

    /** Items an add-on's own 1.7.10 modifier takes become an extra input of the native modifier of the same name. */
    private static void modifiers(Class<?> registry, Writer w, Set<String> nativeModifiers) throws ReflectiveOperationException {
        Class<?> builder = Class.forName(LIB + "crafting.ModifyBuilder", true, Thread.currentThread().getContextClassLoader());
        List<?> modifiers = (List<?>) builder.getField("itemModifiers").get(builder.getField("instance").get(null));
        for (Object modifier : modifiers) {
            if (modifier.getClass().getName().startsWith("tconstruct.")) continue; // the original ones: native has them
            String key = FoundryData1710.snake((String) get(modifier, "key"));
            if (!nativeModifiers.contains(key)) {
                w.skipped("modifiers (no native modifier of that name)");
                continue;
            }
            List<String> inputs = new ArrayList<>();
            for (Object stack : (List<?>) get(modifier, "stacks")) {
                String id = stack instanceof ItemStack s ? itemId(s) : null;
                if (id != null) inputs.add(id);
            }
            if (inputs.isEmpty()) {
                w.skipped("modifiers");
                continue;
            }
            w.recipe("modifier", FoundryData1710.modifier("legacyconnector:foundry/modifier_" + w.next("modifier"), FoundryData1710.NS + ":" + key, inputs));
        }
    }

    // ---- report ------------------------------------------------------------------------------------------------------------------

    private static void report(ClassLoader loader, Class<?> registry, Writer w) throws ReflectiveOperationException {
        StringBuilder sb = new StringBuilder();
        w.counts.forEach((k, v) -> sb.append("\n  ").append(k).append(": ").append(v[0]).append(" written").append(v[1] > 0 ? ", " + v[1] + " skipped" : ""));
        int tools = ((Collection<?>) registry.getField("tools").get(null)).size();
        int drying = 0;
        try {
            drying = ((Collection<?>) Class.forName(LIB + "crafting.DryingRackRecipes", true, loader).getField("recipes").get(null)).size();
        } catch (ClassNotFoundException | NoSuchFieldException ignored) {
            // older library
        }
        LOG.info("Legacy Tinkers' Construct registrations exported to {}:{}\n  not mapped (no equivalent there, kept in the "
                + "legacy library): {} tool types, {} drying rack recipes, tool part and tool item classes, custom modifier code", NativeTinkers.displayName(FoundryData1710.NS), sb, tools, drying);
    }

    // ---- helpers -----------------------------------------------------------------------------------------------------------------

    private static Object get(Object owner, String name) throws ReflectiveOperationException {
        Field f = owner.getClass().getField(name);
        return f.get(owner);
    }

    private static String itemId(ItemStack legacy) {
        var modern = ItemStack.mcc$toModern(legacy);
        if (modern.isEmpty()) return null;
        return BuiltInRegistries.ITEM.getKey(modern.getItem()).toString();
    }

    private static String fluidId(FluidStack stack) {
        return stack == null ? null : nativeFluidOf(stack.getFluid());
    }

    private static String nativeFluidOf(Fluid fluid) {
        if (fluid == null) return null;
        return FoundryData1710.nativeFluid(fluid.getName(), id -> BuiltInRegistries.FLUID.containsKey(ResourceLocation.parse(id)));
    }

    /** Modern Foundry already ships an alloy that makes {@code fluidId}: the packaged recipe documents list the output fluids. */
    private static boolean alreadyNative(String fluidId) {
        return fluidId != null && nativeNames("recipe/smeltery/alloys").contains(fluidId.substring(fluidId.indexOf(':') + 1));
    }

    /** File names (without extension) of a data folder of the Modern Foundry jar. */
    private static Set<String> nativeNames(String folder) {
        Set<String> names = new HashSet<>();
        try {
            Path dir = ModList.get().getModFileById(FoundryData1710.NS).getFile().findResource("data/" + FoundryData1710.NS + "/" + folder);
            if (dir == null || !Files.isDirectory(dir)) return names;
            try (Stream<Path> files = Files.walk(dir, 1)) {
                files.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json"))
                        .forEach(n -> names.add(n.substring(0, n.length() - 5)));
            }
        } catch (java.io.IOException | RuntimeException e) {
            LOG.warn("Could not list native Tinkers data {}", folder, e);
        }
        return names;
    }
}
