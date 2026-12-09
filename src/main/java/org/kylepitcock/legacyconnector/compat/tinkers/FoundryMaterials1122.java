package org.kylepitcock.legacyconnector.compat.tinkers;

import com.google.gson.JsonObject;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.function.Supplier;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.ModContainer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.neoforged.fml.ModList;
import org.kylepitcock.legacyconnector.core.pack.GeneratedPack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Supplies Modern Foundry with material data that 1.12.2 addons registered with their original TinkerRegistry. */
public final class FoundryMaterials1122 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/FoundryMaterials");
    private static final String API = "legacyconnector_relocated.sbs_1_12_2.slimeknights.tconstruct.library.";
    private static final String[] TIERS = {"wood", "stone", "iron", "diamond", "netherite"};

    private FoundryMaterials1122() {}

    public static void register() {
        GeneratedPack.addRecipeContributor(FoundryMaterials1122::write);
    }

    private static void write(PackType type, Map<String, Supplier<byte[]>> files) {
        if (type != PackType.SERVER_DATA) return;
        String nativeId = NativeTinkers.id();
        if (nativeId == null) return;
        try {
            ClassLoader loader = Thread.currentThread().getContextClassLoader();
            Class<?> registry = Class.forName(API + "TinkerRegistry", false, loader);
            Class<?> material = Class.forName(API + "materials.Material", false, loader);
            Method trace = registry.getMethod("getTrace", material);
            Method stats = material.getMethod("getStats", String.class);
            int count = 0;
            // Some addons maintain aliases by writing this map directly. An unresolved alias has a null value
            // and breaks the original getAllMaterials() ImmutableList snapshot.
            var entries = registry.getDeclaredField("materials");
            entries.setAccessible(true);
            var registered = (Map<?, ?>) entries.get(null);
            for (Object value : new LinkedHashSet<>(registered.values())) {
                if (value == null) continue;
                ModContainer owner = (ModContainer) trace.invoke(null, value);
                if (owner == null) continue;
                ResourceLocation id = ResourceLocation.tryBuild(owner.getModId(), (String) material.getMethod("getIdentifier").invoke(value));
                if (id == null) continue;
                Object head = stats.invoke(value, "head");
                if (head == null) continue;
                int level = head.getClass().getField("harvestLevel").getInt(head);
                if (level < 0 || level >= TIERS.length) continue;
                JsonObject definition = new JsonObject();
                definition.addProperty("tier", level);
                definition.addProperty("craftable", (boolean) material.getMethod("isCraftable").invoke(value));
                definition.addProperty("sortOrder", 0);

                JsonObject headStats = new JsonObject();
                headStats.addProperty("durability", head.getClass().getField("durability").getInt(head));
                headStats.addProperty("mining_speed", head.getClass().getField("miningspeed").getFloat(head));
                headStats.addProperty("melee_attack", head.getClass().getField("attack").getFloat(head));
                headStats.addProperty("mining_tier", "minecraft:" + TIERS[level]);
                JsonObject nativeStats = new JsonObject();
                nativeStats.add(nativeId + ":head", headStats);
                Object handle = stats.invoke(value, "handle");
                if (handle != null) {
                    JsonObject h = new JsonObject();
                    h.addProperty("durability", handle.getClass().getField("modifier").getFloat(handle) - 1);
                    nativeStats.add(nativeId + ":handle", h);
                }
                if (stats.invoke(value, "extra") != null) nativeStats.add(nativeId + ":binding", new JsonObject());
                JsonObject wrapped = new JsonObject();
                wrapped.add("stats", nativeStats);
                put(files, id, "definition", definition);
                put(files, id, "stats", wrapped);
                count++;
            }
            if (count > 0) LOG.info("Exported {} original addon material definitions and stats to {}", count, NativeTinkers.displayName(nativeId));
        } catch (ClassNotFoundException ignored) {
            // Only the native mod is loaded.
        } catch (ReflectiveOperationException | LinkageError ex) {
            LOG.warn("Could not read original Tinkers material registrations", ex);
        }
    }

    private static void put(Map<String, Supplier<byte[]>> out, ResourceLocation id, String group, JsonObject data) {
        byte[] json = data.toString().getBytes(StandardCharsets.UTF_8);
        out.put("data/" + id.getNamespace() + "/tinkering/materials/" + group + "/" + id.getPath() + ".json", () -> json);
    }
}
