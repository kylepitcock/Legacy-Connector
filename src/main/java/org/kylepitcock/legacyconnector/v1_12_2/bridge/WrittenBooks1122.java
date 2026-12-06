package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

/** Translates 1.12 written-book tags to the modern component used by the native book UI. */
public final class WrittenBooks1122 {
    private WrittenBooks1122() {}
    private static final String[] KEYS = {"title", "author", "pages", "generation", "resolved"};
    private static final java.util.concurrent.atomic.AtomicBoolean WARNED_SERIALIZE = new java.util.concurrent.atomic.AtomicBoolean();
    private static final java.util.concurrent.atomic.AtomicBoolean WARNED_INVALID = new java.util.concurrent.atomic.AtomicBoolean();

    public static boolean sameFields(CompoundTag a, CompoundTag b) {
        for (String key : KEYS)
            if (!java.util.Objects.equals(a == null ? null : a.get(key), b == null ? null : b.get(key))) return false;
        return true;
    }

    /** Apply unflushed legacy changes over newly received native data, preserving independent compound entries. */
    public static CompoundTag mergePending(CompoundTag seen, CompoundTag pending, CompoundTag nativeData) {
        var merged = nativeData == null ? new CompoundTag() : nativeData.copy();
        var keys = new java.util.HashSet<String>();
        if (seen != null) keys.addAll(seen.getAllKeys());
        if (pending != null) keys.addAll(pending.getAllKeys());
        for (String key : keys) {
            var old = seen == null ? null : seen.get(key);
            var changed = pending == null ? null : pending.get(key);
            if (java.util.Objects.equals(old, changed)) continue;
            if (changed == null) {
                merged.remove(key);
            } else if (changed instanceof CompoundTag changedCompound
                    && (old == null || old instanceof CompoundTag)
                    && (nativeData == null || nativeData.get(key) == null || nativeData.get(key) instanceof CompoundTag)) {
                merged.put(key, mergePending((CompoundTag) old, changedCompound,
                        nativeData == null ? null : (CompoundTag) nativeData.get(key)));
            } else {
                merged.put(key, changed.copy());
            }
        }
        return merged;
    }

    public static boolean hasLegacyBook(CompoundTag tag) {
        if (tag == null || !tag.contains("title", 8) || !tag.contains("author", 8) || !tag.contains("pages", 9)) return false;
        var pages = (ListTag) tag.get("pages");
        return pages.isEmpty() || pages.getElementType() == 8;
    }

    /** A missing required key is a removal; a present but invalid value is not. */
    public static boolean missingRequiredField(CompoundTag tag) {
        return tag == null || !tag.contains("title") || !tag.contains("author") || !tag.contains("pages");
    }

    /** Keep the original NBT intact for legacy callers. Invalid or incomplete books remain unchanged. */
    public static boolean toModern(CompoundTag tag, ItemStack out) {
        if (!out.is(Items.WRITTEN_BOOK) || !hasLegacyBook(tag)) return false;
        var pages = tag.getList("pages", 8);
        var existing = out.get(DataComponents.WRITTEN_BOOK_CONTENT);
        List<Filterable<Component>> contents = new ArrayList<>(pages.size());
        for (int i = 0; i < pages.size(); i++) {
            String json = pages.getString(i);
            Component page;
            // a page a mod wrote as plain text (Thaumcraft's dream journal) shows as that text, as in 1.12
            if (!json.startsWith("{") && !json.startsWith("[") && !json.startsWith("\"")) {
                var previous = existing != null && i < existing.pages().size() ? existing.pages().get(i) : null;
                Component literal = Component.literal(json);
                contents.add(previous != null && previous.raw().equals(literal) ? previous : Filterable.passThrough(literal));
                continue;
            }
            try {
                page = Component.Serializer.fromJson(json, RegistryAccess.EMPTY);
                if (page == null) {
                    if (WARNED_INVALID.compareAndSet(false, true))
                        com.mojang.logging.LogUtils.getLogger().warn("Unable to parse a 1.12 written book page; preserving its original data");
                    return false;
                }
            } catch (RuntimeException badJson) {
                if (WARNED_INVALID.compareAndSet(false, true))
                    com.mojang.logging.LogUtils.getLogger().warn("Unable to parse a 1.12 written book page; preserving its original data", badJson);
                return false;
            }
            var previous = existing != null && i < existing.pages().size() ? existing.pages().get(i) : null;
            contents.add(previous != null && previous.raw().equals(page) ? previous : Filterable.passThrough(page));
        }
        String title = tag.getString("title");
        // Preserve the original legacy values on invalid data: silently truncating the title
        // or clamping the generation would lose information on a native-to-legacy round trip.
        int generation = tag.getInt("generation");
        if (title.length() > WrittenBookContent.TITLE_MAX_LENGTH || generation < 0
                || generation > WrittenBookContent.MAX_GENERATION) {
            if (WARNED_INVALID.compareAndSet(false, true))
                com.mojang.logging.LogUtils.getLogger().warn("Unable to convert a 1.12 written book: title or generation exceeds modern limits");
            return false;
        }
        var filteredTitle = existing != null && existing.title().raw().equals(title)
                ? existing.title() : Filterable.passThrough(title);
        var candidate = new WrittenBookContent(filteredTitle, tag.getString("author"),
                generation, List.copyOf(contents), tag.getBoolean("resolved"));
        // Retain filtered modern variants when the legacy-visible values did not change.
        if (existing != null && sameVisibleContent(existing, candidate)) return true;
        try {
            if (WrittenBookContent.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, candidate).result().isEmpty()) {
                if (WARNED_INVALID.compareAndSet(false, true))
                    com.mojang.logging.LogUtils.getLogger().warn("Unable to convert a 1.12 written book: content exceeds modern codec limits");
                return false;
            }
        } catch (RuntimeException failure) {
            if (WARNED_INVALID.compareAndSet(false, true))
                com.mojang.logging.LogUtils.getLogger().warn("Unable to convert a 1.12 written book", failure);
            return false;
        }
        out.set(DataComponents.WRITTEN_BOOK_CONTENT, candidate);
        return true;
    }

    private static boolean sameVisibleContent(WrittenBookContent a, WrittenBookContent b) {
        if (!a.title().raw().equals(b.title().raw()) || !a.author().equals(b.author())
                || a.generation() != b.generation() || a.resolved() != b.resolved()
                || a.pages().size() != b.pages().size()) return false;
        for (int i = 0; i < a.pages().size(); i++)
            if (!a.pages().get(i).raw().equals(b.pages().get(i).raw())) return false;
        return true;
    }

    /** Project native content onto the old tag, retaining unrelated custom data. */
    public static CompoundTag mergeFromModern(ItemStack stack, CompoundTag data) {
        var book = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
        if (!stack.is(Items.WRITTEN_BOOK) || book == null) return data;
        // If a complete legacy edit cannot be represented by the native codec,
        // retain it for legacy readers instead of projecting an older component
        // over it. Use a copy so this check never mutates the actual item.
        if (data != null && data.contains("title") && data.contains("author")
                && data.contains("pages") && !toModern(data, stack.copy())) return data;
        var out = data == null ? new CompoundTag() : data.copy();
        out.putString("title", book.title().raw());
        out.putString("author", book.author());
        out.putInt("generation", book.generation());
        out.putBoolean("resolved", book.resolved());
        var pages = new ListTag();
        try {
            for (var page : book.pages())
                pages.add(StringTag.valueOf(Component.Serializer.toJson(page.raw(), RegistryAccess.EMPTY)));
        } catch (RuntimeException failure) {
            if (WARNED_SERIALIZE.compareAndSet(false, true))
                com.mojang.logging.LogUtils.getLogger().warn("Unable to project written book content to a 1.12 tag", failure);
            return data;
        }
        out.put("pages", pages);
        return out;
    }

}
