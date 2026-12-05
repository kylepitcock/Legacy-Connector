package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import legacyconnector.v1_12_2.net.minecraft.enchantment.Enchantment;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** Translates 1.12 enchanted-book NBT through the current world's enchantment registry. */
public final class StoredEnchantments1122 {
    private static final String KEY = "StoredEnchantments";
    private StoredEnchantments1122() {}

    private static ResourceLocation modernId(Enchantment enchantment) {
        if (enchantment == null || enchantment.getRegistryName() == null) return null;
        var name = enchantment.getRegistryName();
        if ("minecraft".equals(name.getNamespace()) && "sweeping".equals(name.getPath()))
            return ResourceLocation.withDefaultNamespace("sweeping_edge");
        return Enchantments1122.modernId(name);
    }

    private static Enchantment legacy(ResourceLocation id) {
        if (id == null) return null;
        // Namespaces may be normalized during migration, so resolve by the same mapping used on the forward path.
        Enchantment.getEnchantmentByID(0);
        for (Enchantment e : Enchantment.REGISTRY) if (id.equals(modernId(e))) return e;
        return null;
    }

    /** Converts an explicit legacy list, retaining native enchantments with no legacy representation. */
    public static boolean toModern(CompoundTag tag, net.minecraft.world.item.ItemStack stack) {
        if (tag == null || !tag.contains(KEY, 9)) return true;
        var registry = org.kylepitcock.legacyconnector.v1_20_1.migrate.MigrateContext.registries().registry(Registries.ENCHANTMENT).orElse(null);
        if (registry == null) return false; // the data-driven registry does not exist before a world or connection
        var old = stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
        var result = new ItemEnchantments.Mutable(old);
        // Replace representable entries; keep newer enchantments that 1.12 cannot name.
        for (var entry : old.entrySet()) {
            var id = entry.getKey().unwrapKey().map(ResourceKey::location).orElse(null);
            if (legacy(id) != null && registry.getHolder(ResourceKey.create(Registries.ENCHANTMENT, id)).isPresent())
                result.set(entry.getKey(), 0);
        }
        ListTag list = tag.getList(KEY, 10);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            if (!entry.contains("id", 99) || !entry.contains("lvl", 99)) continue;
            var id = modernId(Enchantment.getEnchantmentByID(entry.getShort("id")));
            if (id == null) continue;
            var holder = registry.getHolder(ResourceKey.create(Registries.ENCHANTMENT, id));
            int level = entry.getShort("lvl");
            if (holder.isPresent() && level > 0) result.set(holder.get(), level);
        }
        stack.set(DataComponents.STORED_ENCHANTMENTS, result.toImmutable());
        return true;
    }

    /** Adds representable native entries to the old tag while retaining unrecognized legacy entries. */
    public static void fromModern(net.minecraft.world.item.ItemStack stack, ItemStack out) {
        NBTTagCompound tag = out.getTagCompound();
        CompoundTag data = mergeFromModern(stack, tag == null ? null : tag.mcc$modern());
        if (data != null && !data.isEmpty()) out.setTagCompound(new NBTTagCompound(data));
        else if (tag != null) out.setTagCompound(null);
    }

    /** Builds a view of native enchantments without modifying the backing stack. */
    public static CompoundTag mergeFromModern(net.minecraft.world.item.ItemStack stack, CompoundTag existing) {
        ItemEnchantments component = stack.get(DataComponents.STORED_ENCHANTMENTS);
        var patch = stack.getComponentsPatch().get(DataComponents.STORED_ENCHANTMENTS);
        if ((component == null || component.isEmpty()) && patch == null)
            return existing == null ? null : existing.copy();
        if (component == null) component = ItemEnchantments.EMPTY;
        CompoundTag data = existing == null ? new CompoundTag() : existing.copy();
        ListTag result = new ListTag();
        java.util.Map<Integer, CompoundTag> originals = new java.util.HashMap<>();
        if (data.contains(KEY, 9)) {
            ListTag old = data.getList(KEY, 10);
            for (int i = 0; i < old.size(); i++) {
                CompoundTag entry = old.getCompound(i);
                if (entry.contains("id", 99)) originals.put((int) entry.getShort("id"), entry);
                var oldEnchant = entry.contains("id", 99) ? Enchantment.getEnchantmentByID(entry.getShort("id")) : null;
                var oldId = modernId(oldEnchant);
                var registry = org.kylepitcock.legacyconnector.v1_20_1.migrate.MigrateContext.registries().registry(Registries.ENCHANTMENT).orElse(null);
                boolean represented = false;
                for (var nativeEntry : component.entrySet()) {
                    if (nativeEntry.getKey().unwrapKey().map(ResourceKey::location).filter(id -> id.equals(oldId)).isPresent()) {
                        represented = true;
                        break;
                    }
                }
                if (!represented && (oldId == null || registry == null || registry.getHolder(ResourceKey.create(Registries.ENCHANTMENT, oldId)).isEmpty()))
                    result.add(entry.copy());
            }
        }
        for (var entry : component.entrySet()) {
            var id = entry.getKey().unwrapKey().map(ResourceKey::location).orElse(null);
            Enchantment enchantment = legacy(id);
            int numeric = enchantment == null ? -1 : Enchantment.getEnchantmentID(enchantment);
            if (numeric < 0 || numeric > Short.MAX_VALUE || entry.getIntValue() > Short.MAX_VALUE) continue;
            CompoundTag previous = originals.get(numeric);
            CompoundTag e = previous == null ? new CompoundTag() : previous.copy();
            e.putShort("id", (short) numeric);
            e.putShort("lvl", (short) entry.getIntValue());
            result.add(e);
        }
        if (!result.isEmpty()) data.put(KEY, result);
        else data.remove(KEY);
        return data;
    }
}
