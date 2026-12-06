package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.function.Supplier;
import legacyconnector.v1_12_2.net.minecraft.item.ItemRecord;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.JukeboxSong;

/** 1.12.2 mod music discs: a generated native jukebox song per disc, and the item's {@code jukebox_playable} component pointing at it. */
public final class Records1122 {
    private Records1122() {}

    private static ResourceLocation key(ItemRecord disc) {
        var sound = disc.getSound();
        if (sound == null) return null;
        var event = sound.mcc$event();
        if (event == null) return null;
        var loc = event.getLocation();
        if (loc.getNamespace().equals("minecraft")) return null; // a vanilla disc has its song
        return ResourceLocation.fromNamespaceAndPath("legacyconnector", "records1122/" + loc.getNamespace() + "/" + loc.getPath());
    }

    public static ResourceKey<JukeboxSong> songKey(Object item) {
        if (!(item instanceof ItemRecord disc)) return null;
        var id = key(disc);
        return id == null ? null : ResourceKey.create(Registries.JUKEBOX_SONG, id);
    }

    /**
     * The registry id of the song of a 1.12 disc item id (the data of its record level event), or -1 when the item is no disc or the
     * level does not know its song. Vanilla discs resolve to their own songs, mod discs to the generated ones.
     */
    public static int songId(net.minecraft.world.level.LevelAccessor level, int legacyItemId) {
        if (level == null) return -1;
        try {
            var item = legacyconnector.v1_12_2.net.minecraft.item.Item.getItemById(legacyItemId);
            if (!(item instanceof ItemRecord)) return -1;
            var stack = Stacks1122.toModern(new legacyconnector.v1_12_2.net.minecraft.item.ItemStack(item));
            var song = JukeboxSong.fromStack(level.registryAccess(), stack);
            return song.isPresent() ? level.registryAccess().registryOrThrow(Registries.JUKEBOX_SONG).getId(song.get().value()) : -1;
        } catch (RuntimeException | LinkageError e) {
            return -1;
        }
    }

    /**
     * The song's description: the language key the disc's {@code getRecordNameLocal} translates (mods override it with their own key, e.g.
     * {@code item.<modid>.record.<name>.desc}), so each client shows its own language, with the text it returned as the fallback.
     */
    private static JsonObject description(ItemRecord disc) {
        String key = disc.mcc$descriptionKey();
        String text = null;
        try {
            String[] used = new String[1];
            text = legacyconnector.v1_12_2.net.minecraft.util.text.translation.I18n.mcc$firstKey(used, disc::getRecordNameLocal);
            if (used[0] != null) key = used[0];
        } catch (RuntimeException | LinkageError e) {
            // a client-only override: the default key
        }
        JsonObject description = new JsonObject();
        description.addProperty("translate", key);
        if (text != null && !text.isEmpty() && !text.equals(key)) description.addProperty("fallback", text);
        return description;
    }

    public static void contribute(Map<String, Supplier<byte[]>> out) {
        for (ItemRecord disc : ItemRecord.mcc$all()) {
            try {
                ResourceLocation id = key(disc);
                if (id == null) continue;
                JsonObject json = new JsonObject();
                JsonObject event = new JsonObject();
                event.addProperty("sound_id", disc.getSound().mcc$event().getLocation().toString());
                json.add("sound_event", event);
                json.add("description", description(disc));
                json.addProperty("length_in_seconds", 100000000F);
                json.addProperty("comparator_output", 1);
                byte[] bytes = json.toString().getBytes(StandardCharsets.UTF_8);
                out.put("data/" + id.getNamespace() + "/jukebox_song/" + id.getPath() + ".json", () -> bytes);
            } catch (RuntimeException | LinkageError e) {
                // a disc whose sound cannot be named has no song
            }
        }
    }
}
