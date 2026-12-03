package org.kylepitcock.legacyconnector.v1_7_10.bridge;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.slf4j.LoggerFactory;

/**
 * A legacy stack is its id, damage and NBT tag, and that is all a legacy storage keeps (Applied Energistics' disks, a mod's own inventory
 * or packet). What a modern stack holds in data components that damage and tag do not express (a potion 1.7.10 did not have, enchantments,
 * a custom name, a shulker box's contents, another mod's data) therefore travels inside the legacy tag under {@link #KEY}: it appears in
 * {@code getTagCompound()} and goes back into components when the tag is assigned to a stack.
 */
public final class ComponentCarrier {
    public static final String KEY = "mcc:components";

    private static final Set<DataComponentType<?>> VANILLA = Set.of(
            DataComponents.POTION_CONTENTS, DataComponents.CUSTOM_NAME, DataComponents.LORE, DataComponents.ENCHANTMENTS,
            DataComponents.STORED_ENCHANTMENTS, DataComponents.DYED_COLOR, DataComponents.WRITTEN_BOOK_CONTENT,
            DataComponents.WRITABLE_BOOK_CONTENT, DataComponents.BANNER_PATTERNS, DataComponents.BASE_COLOR, DataComponents.CONTAINER,
            DataComponents.BUNDLE_CONTENTS, DataComponents.FIREWORKS, DataComponents.FIREWORK_EXPLOSION, DataComponents.CHARGED_PROJECTILES,
            DataComponents.SUSPICIOUS_STEW_EFFECTS, DataComponents.TRIM, DataComponents.PROFILE, DataComponents.BLOCK_ENTITY_DATA,
            DataComponents.ENTITY_DATA, DataComponents.REPAIR_COST, DataComponents.UNBREAKABLE);
    private static final AtomicInteger FAILURES = new AtomicInteger();

    private ComponentCarrier() {}

    /** The components of {@code stack} that its legacy damage and tag cannot express, or null when there are none. */
    public static DataComponentPatch extra(ItemStack stack) {
        DataComponentPatch patch = stack.getComponentsPatch();
        if (patch.isEmpty()) return null;
        DataComponentPatch.Builder out = null;
        for (Map.Entry<DataComponentType<?>, Optional<?>> e : patch.entrySet()) {
            if (e.getValue().isEmpty() || !carried(stack, e.getKey(), e.getValue().get())) continue;
            if (out == null) out = DataComponentPatch.builder();
            set(out, e.getKey(), e.getValue().get());
        }
        return out == null ? null : out.build();
    }

    private static boolean carried(ItemStack stack, DataComponentType<?> type, Object value) {
        if (type.isTransient()) return false;
        if (!VANILLA.contains(type)) {
            ResourceLocation id = BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type);
            return id != null && !id.getNamespace().equals("minecraft") && !id.getNamespace().equals("legacyconnector");
        }
        // what the legacy tag itself holds stays the legacy tag's: mirrored enchantments, a written book's pages
        if (type == DataComponents.ENCHANTMENTS) return !hasKey(stack, "ench");
        if (type == DataComponents.STORED_ENCHANTMENTS) return !hasKey(stack, "StoredEnchantments");
        if (type == DataComponents.WRITTEN_BOOK_CONTENT) return !hasKey(stack, "title");
        if (type == DataComponents.POTION_CONTENTS) return !expressedByDamage(stack, (PotionContents) value);
        return true;
    }

    private static boolean hasKey(ItemStack stack, String key) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.contains(key);
    }

    /** True when a potion's legacy damage value alone makes these contents again (a water bottle, the potions 1.7.10 had). */
    private static boolean expressedByDamage(ItemStack stack, PotionContents contents) {
        if (!(stack.getItem() instanceof PotionItem)) return false;
        int value = Brewing1710.valueOf(stack);
        if (value < 0) return false;
        ItemStack again = Brewing1710.stackOf(value);
        return again.is(stack.getItem()) && Objects.equals(again.get(DataComponents.POTION_CONTENTS), contents);
    }

    @SuppressWarnings("unchecked")
    private static <T> void set(DataComponentPatch.Builder builder, DataComponentType<T> type, Object value) {
        builder.set(type, (T) value);
    }

    public static Tag encode(DataComponentPatch patch) {
        try {
            return DataComponentPatch.CODEC.encodeStart(registries().createSerializationContext(NbtOps.INSTANCE), patch).getOrThrow();
        } catch (RuntimeException e) {
            failed("write", e);
            return null;
        }
    }

    public static void apply(ItemStack stack, Tag encoded) {
        if (stack.isEmpty() || encoded == null) return;
        try {
            stack.applyComponents(DataComponentPatch.CODEC.parse(registries().createSerializationContext(NbtOps.INSTANCE), encoded).getOrThrow());
        } catch (RuntimeException e) {
            failed("read", e);
        }
    }

    private static void failed(String what, RuntimeException e) {
        if (FAILURES.incrementAndGet() <= 5) LoggerFactory.getLogger("LegacyConnector/Items").warn("Could not {} the components of a legacy stack: {}", what, e.toString());
    }

    private static HolderLookup.Provider registries() {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server != null && (server.isSameThread() || !FMLEnvironment.dist.isClient())) return server.registryAccess();
        if (FMLEnvironment.dist.isClient()) {
            HolderLookup.Provider client = Client.registries();
            if (client != null) return client;
        }
        return server != null ? server.registryAccess() : RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }

    private static final class Client {
        static HolderLookup.Provider registries() {
            var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
            return connection == null ? null : connection.registryAccess();
        }
    }
}
