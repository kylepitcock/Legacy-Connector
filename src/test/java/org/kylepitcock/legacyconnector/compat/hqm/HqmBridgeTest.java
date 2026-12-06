package org.kylepitcock.legacyconnector.compat.hqm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Hardcore Questing Mode quest book parsing (binary and JSON) and its conversion to FTB Quests, with a synthetic book and fake registries. */
class HqmBridgeTest {
    /** Writer for HQM's bit stream (the mirror of {@code DataWriter}), used to build fixtures. */
    static final class Bits {
        private final ByteArrayOutputStream out = new ByteArrayOutputStream();
        private int buffer;
        private int count;

        Bits put(long value, int bits) {
            for (int i = 0; i < bits; i++) {
                buffer |= (int) ((value >>> i) & 1) << count++;
                if (count == 8) flushByte();
            }
            return this;
        }

        private void flushByte() {
            out.write(buffer);
            buffer = 0;
            count = 0;
        }

        Bits bool(boolean b) { return put(b ? 1 : 0, 1); }

        Bits string(String s, int lengthBits) {
            if (s == null || s.isEmpty()) return put(0, lengthBits);
            byte[] raw = s.getBytes(StandardCharsets.UTF_8);
            put(raw.length, lengthBits);
            for (byte b : raw) put(b & 0xFF, 8);
            return this;
        }

        Bits nbt(byte[] gzipped) {
            if (gzipped == null) return bool(false);
            bool(true).put(gzipped.length, 15);
            for (byte b : gzipped) put(b & 0xFF, 8);
            return this;
        }

        /** An item without size: name, damage, no NBT. */
        Bits item(String id, int damage) { return string(id, 16).put(damage, 16).nbt(null); }

        byte[] bytes() {
            if (count > 0) flushByte();
            return out.toByteArray();
        }
    }

    static byte[] fluidNbt(String fluid, int amount) throws IOException {
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        try (DataOutputStream d = new DataOutputStream(new GZIPOutputStream(raw))) {
            d.writeByte(10);
            d.writeUTF("");
            d.writeByte(8);
            d.writeUTF("FluidName");
            d.writeUTF(fluid);
            d.writeByte(3);
            d.writeUTF("Amount");
            d.writeInt(amount);
            d.writeByte(0);
        }
        return raw.toByteArray();
    }

    /** Two sets, a reputation, and four quests exercising every task type and the reward kinds. */
    static byte[] book() throws IOException {
        Bits b = new Bits();
        b.put(22, 8);                        // file version
        b.string(null, 7);                   // pass code
        b.string("Welcome", 16);             // book description
        b.put(2, 5);                         // sets
        b.string("First", 5).string("Set one\n§aGreen", 16).put(0, 8);
        b.string("Second", 5).string("", 16).put(0, 8);
        b.put(1, 8);                         // reputations
        b.put(3, 8).string("Fame", 5).string("Neutral", 5).put(2, 5).string("Bad", 5).put(0xFFFFFF9C, 32).string("Good", 5).put(100, 32);
        b.put(5, 10);                        // quest slots: 0..4 (3 is empty)
        // quest 0: items (detect + fluid), kill, location, death
        b.bool(true).string("Start", 5).string("The beginning", 16).put(200, 9).put(40, 8).bool(true).put(0, 5);
        b.bool(true).item("minecraft:stick", 0);                       // icon
        b.bool(false);                                                  // requirements
        b.bool(false);                                                  // option links
        b.put(0, 2).put(0, 2);                                          // repeat none, trigger none
        b.bool(false);                                                  // parent count
        b.put(5, 4);                                                    // tasks
        b.put(4, 4).string("Detect", 5).string("", 16).put(2, 6);       // DETECT, two requirements
        b.bool(true).item("minecraft:wheat", 0).put(3, 32).string("FUZZY", 30);
        b.bool(false).nbt(fluidNbt("water", 2000));
        b.put(5, 4).string("Kill", 5).string("", 16).put(1, 3).bool(false).string("Zombies", 5).string("Zombie", 10).put(5, 16).bool(false);
        b.put(2, 4).string("Loc", 5).string("", 16).put(1, 3).bool(false).string("Hell", 5).put(10, 32).put(64, 32).put(0xFFFFFFFFL & -20, 32).put(3, 32).put(1, 2).put(-1, 32);
        b.put(6, 4).string("Death", 5).string("", 16).put(4, 12);
        b.put(0, 4).string("Eat", 5).string("", 16).put(1, 6).bool(true).item("IC2:itemMissing", 0).put(1, 32).string("PRECISE", 30);
        b.bool(true).put(1, 3).string("minecraft:diamond", 16).put(2, 16).put(0, 16).nbt(null);   // rewards
        b.bool(true).put(2, 3).string("minecraft:gold_ingot", 16).put(1, 16).put(0, 16).nbt(null)
                .string("minecraft:dye", 16).put(1, 16).put(4, 16).nbt(null);                         // choices
        b.put(1, 3).put(3, 8).put(25, 32);                              // reputation rewards
        // quest 1: requires quest 0, parents required 1 of 2, repeat time, two reputation settings
        b.bool(true).string("Second", 5).string("Next", 16).put(220, 9).put(40, 8).bool(false).put(1, 5).bool(false);
        b.bool(true).put(2, 10).put(0, 10).put(2, 10);                  // requirements 0, 2
        b.bool(false);
        b.put(3, 2).put(48, 32);                                        // repeat TIME 48 h
        b.put(1, 2);                                                    // trigger QUEST
        b.bool(true).put(1, 10);                                        // parent count 1
        b.put(1, 4);
        b.put(8, 4).string("Rep", 5).string("", 16).put(1, 3).put(3, 8).bool(true).put(0, 5).bool(true).put(2, 5).bool(false).put(7, 12);
        b.bool(false).bool(false).put(0, 3);
        // quest 2: no tasks, no rewards
        b.bool(true).string("Third", 5).string("", 16).put(10, 9).put(10, 8).bool(false).put(0, 5).bool(false);
        b.bool(false).bool(false).put(0, 2).put(0, 2).bool(false).put(0, 4).bool(false).bool(false).put(0, 3);
        b.bool(false);                                                  // quest 3 removed
        // quest 4
        b.bool(true).string("Fourth", 5).string("", 16).put(0, 9).put(0, 8).bool(false).put(0, 5).bool(false);
        b.bool(false).bool(false).put(0, 2).put(0, 2).bool(false).put(0, 4).bool(false).bool(false).put(0, 3);
        return b.bytes();
    }

    static final HqmConverter.Resolver RESOLVER = new HqmConverter.Resolver() {
        @Override
        public String item(HqmBook.Stack stack, String[] why) {
            return switch (stack.id()) {
                case "minecraft:stick", "minecraft:wheat", "minecraft:diamond", "minecraft:gold_ingot" -> stack.id();
                case "minecraft:dye" -> "minecraft:lapis_lazuli";
                default -> {
                    why[0] = "missing registered item or matching metadata";
                    yield null;
                }
            };
        }

        @Override
        public String fluid(String name) { return name.equals("water") ? "minecraft:water" : null; }

        @Override
        public String entity(String name) { return HqmConverter.VANILLA_MOBS.get(name); }

        @Override
        public String dimension(int legacy) { return HqmBridge.dimension(legacy); }
    };

    @Test
    void parsesTheBinaryBook() throws IOException {
        HqmBook book = HqmBinaryReader.read(book());
        assertEquals(22, book.fileVersion);
        assertEquals("Welcome", book.description);
        assertEquals(2, book.sets.size());
        assertEquals("Set one\n§aGreen", book.sets.get(0).description);
        assertEquals(1, book.reputations.size());
        assertEquals("Bad", book.reputations.get(0).markers().get(0).name());
        assertEquals(-100, book.reputations.get(0).markers().get(0).value());
        assertEquals(4, book.quests.size());
        assertFalse(book.quests.containsKey(3));
        HqmBook.Quest start = book.quests.get(0);
        assertEquals("Start", start.name);
        assertEquals(200, start.x);
        assertTrue(start.bigIcon);
        assertEquals("minecraft:stick", start.icon.id());
        assertEquals(5, start.tasks.size());
        var detect = start.tasks.get(0);
        assertEquals(HqmBook.TaskType.DETECT, detect.type);
        assertEquals("minecraft:wheat", detect.items.get(0).item().id());
        assertEquals(3, detect.items.get(0).required());
        assertEquals(HqmBook.Precision.FUZZY, detect.items.get(0).precision());
        assertEquals("water", detect.items.get(1).fluid());
        assertEquals(2000, detect.items.get(1).required());
        assertEquals("Zombie", start.tasks.get(1).mobs.get(0).mob());
        var location = start.tasks.get(2).locations.get(0);
        assertEquals(-20, location.z());
        assertEquals(1, location.visibility());
        assertEquals(-1, location.dimension());
        assertEquals(4, start.tasks.get(3).deaths);
        assertEquals(1, start.rewards.size());
        assertEquals(2, start.rewards.get(0).amount());
        assertEquals(2, start.rewardChoices.size());
        assertEquals(4, start.rewardChoices.get(1).damage());
        assertEquals(25, start.reputationRewards.get(0).value());
        HqmBook.Quest next = book.quests.get(1);
        assertEquals(java.util.List.of(0, 2), next.requirements);
        assertEquals(3, next.repeatType);
        assertEquals(48, next.repeatHours);
        assertEquals(1, next.triggerType);
        assertEquals(1, next.parentRequirement);
        var rep = next.tasks.get(0);
        assertEquals(HqmBook.TaskType.REPUTATION_KILL, rep.type);
        assertEquals(7, rep.kills);
        assertEquals(2, rep.reputation.get(0).upper());
    }

    @Test
    void rejectsOldAndTruncatedFiles() throws IOException {
        assertThrows(IOException.class, () -> HqmBinaryReader.read(new Bits().put(12, 8).bytes()));
        byte[] whole = book();
        assertThrows(IOException.class, () -> HqmBinaryReader.read(java.util.Arrays.copyOf(whole, whole.length / 2)));
    }

    @Test
    void convertsToFtbQuests() throws IOException {
        var out = new HqmConverter(HqmBinaryReader.read(book()), RESOLVER).convert();
        assertEquals(2, out.chapters());
        assertEquals(4, out.quests());
        JsonObject chapter = JsonParser.parseString(out.files().get("config/ftbquests/quests/chapters/hqm_0.snbt")).getAsJsonObject();
        assertEquals("hqm_0", chapter.get("filename").getAsString());
        var quests = chapter.getAsJsonArray("quests");
        assertEquals(3, quests.size());
        JsonObject start = quests.get(0).getAsJsonObject();
        assertEquals("0002000000000000", start.get("id").getAsString());
        assertEquals(1.5, start.get("size").getAsDouble());
        assertEquals("minecraft:stick", start.getAsJsonObject("icon").get("id").getAsString());
        var tasks = start.getAsJsonArray("tasks");
        assertEquals(6, tasks.size()); // wheat, water, zombie, location, death, missing item
        JsonObject wheat = tasks.get(0).getAsJsonObject();
        assertEquals("item", wheat.get("type").getAsString());
        assertEquals(3, wheat.get("count").getAsInt());
        assertFalse(wheat.get("consume_items").getAsBoolean());
        assertEquals("fluid", tasks.get(1).getAsJsonObject().get("type").getAsString());
        assertEquals(2000, tasks.get(1).getAsJsonObject().get("amount").getAsInt());
        JsonObject kill = tasks.get(2).getAsJsonObject();
        assertEquals("minecraft:zombie", kill.get("entity").getAsString());
        assertEquals(5, kill.get("value").getAsInt());
        JsonObject loc = tasks.get(3).getAsJsonObject();
        assertEquals("minecraft:the_nether", loc.get("dimension").getAsString());
        assertEquals(7, loc.getAsJsonArray("size").get(0).getAsInt());
        assertEquals(-23, loc.getAsJsonArray("position").get(2).getAsInt());
        assertEquals("minecraft:deaths", tasks.get(4).getAsJsonObject().get("stat").getAsString());
        assertEquals("custom", tasks.get(5).getAsJsonObject().get("type").getAsString());
        var rewards = start.getAsJsonArray("rewards");
        assertEquals("item", rewards.get(0).getAsJsonObject().get("type").getAsString());
        assertEquals(2, rewards.get(0).getAsJsonObject().get("count").getAsInt());
        assertEquals("choice", rewards.get(1).getAsJsonObject().get("type").getAsString());
        assertEquals("all_table", rewards.get(2).getAsJsonObject().get("type").getAsString());
        assertTrue(rewards.get(2).getAsJsonObject().get("exclude_from_claim_all").getAsBoolean());
        JsonObject second = JsonParser.parseString(out.files().get("config/ftbquests/quests/chapters/hqm_1.snbt")).getAsJsonObject();
        JsonObject next = second.getAsJsonArray("quests").get(0).getAsJsonObject();
        assertEquals(2, next.getAsJsonArray("dependencies").size());
        assertEquals(1, next.get("min_required_dependencies").getAsInt());
        assertEquals(48 * 72000L, next.get("repeat_cooldown").getAsLong());
        // an empty quest still gets a task so it can complete
        assertEquals("checkmark", quests.get(2).getAsJsonObject().getAsJsonArray("tasks").get(0).getAsJsonObject().get("type").getAsString());
        String lang = out.files().get("config/ftbquests/quests/lang/en_us.snbt");
        assertTrue(lang.contains("\"chapter.0001000000000000.chapter_subtitle\""));
        assertTrue(lang.contains("&aGreen"), "section signs become ampersands");
        assertTrue(out.unresolvedItems() >= 1);
        assertTrue(out.gaps().stream().anyMatch(g -> g[2].contains("reputation rewards")));
        assertTrue(out.gaps().stream().anyMatch(g -> g[2].contains("reputation tasks")));
        assertTrue(out.gaps().stream().anyMatch(g -> g[2].contains("trigger")));
        assertTrue(out.gaps().stream().anyMatch(g -> g[1].equals("reputation/3")));
    }

    @Test
    void readsJsonQuestSets() throws IOException {
        String set = """
                {"name":"Farm","description":"d","quests":[
                  {"name":"Wheat","x":10,"y":20,"icon":{"id":"minecraft:wheat"},"tasks":[{"type":"DETECT","items":[{"item":{"id":"minecraft:wheat_seeds"},"precision":"FUZZY","required":4}]}]},
                  {"name":"Bread","x":30,"y":20,"prerequisites":["Wheat","{Other}[Far]"],"parentrequirement":1,
                   "tasks":[{"type":"KILL","mobs":[{"name":"Z","mob":"Zombie","kills":2,"exact":false}]},{"type":"LOCATION","locations":[{"name":"N","x":1,"y":2,"z":3,"dim":-1,"radius":2}]}],
                   "reward":[{"id":"minecraft:bread","amount":3}],"rewardchoice":[{"id":"minecraft:stick"}]}]}
                """;
        String other = "{\"name\":\"Other\",\"quests\":[{\"name\":\"Far\",\"x\":0,\"y\":0,\"tasks\":[]}]}";
        Map<String, byte[]> files = new LinkedHashMap<>();
        files.put("Farm", set.getBytes(StandardCharsets.UTF_8));
        files.put("Other", other.getBytes(StandardCharsets.UTF_8));
        HqmBook book = HqmJsonReader.read(files);
        assertEquals(2, book.sets.size());
        assertEquals(3, book.quests.size());
        HqmBook.Quest bread = book.quests.get(1);
        assertEquals(java.util.List.of(0, 2), bread.requirements);
        assertEquals(1, bread.parentRequirement);
        assertEquals("Zombie", bread.tasks.get(0).mobs.get(0).mob());
        assertEquals(2, bread.tasks.get(1).locations.get(0).radius());
        assertEquals(4, book.quests.get(0).tasks.get(0).items.get(0).required());
        assertEquals(HqmBook.Precision.FUZZY, book.quests.get(0).tasks.get(0).items.get(0).precision());
        assertEquals(3, bread.rewards.get(0).amount());
        var out = new HqmConverter(book, new HqmConverter.Resolver() {
            @Override public String item(HqmBook.Stack s, String[] why) { return s.id(); }
            @Override public String fluid(String n) { return null; }
            @Override public String entity(String n) { return HqmConverter.VANILLA_MOBS.get(n); }
            @Override public String dimension(int d) { return HqmBridge.dimension(d); }
        }).convert();
        assertEquals(3, out.quests());
        assertTrue(out.files().containsKey("config/ftbquests/quests/chapters/hqm_1.snbt"));
    }

    @Test
    void legacyEncodingFallsBackToWindows1252() {
        assertEquals("§aHi", HqmBinaryReader.decode(new byte[] {(byte) 0xA7, 'a', 'H', 'i'}));
        assertEquals("é", HqmBinaryReader.decode("é".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void bridgeWritesOnceAndNeverOverwritesEdits(@TempDir Path game) throws IOException {
        Path dir = Files.createDirectories(game.resolve("config/hqm"));
        assertNull(HqmBridge.convert(game, RESOLVER), "no HQM data: silent");
        Files.write(dir.resolve("quests.hqm"), book());
        String first = HqmBridge.convert(game, RESOLVER);
        assertTrue(first.contains("converted: 2 quest sets and 4 quests"), first);
        assertTrue(Files.isRegularFile(game.resolve("config/ftbquests/quests/chapters/hqm_1.snbt")));
        assertTrue(Files.isRegularFile(game.resolve("config/legacyconnector/hqm-unresolved.tsv")));
        assertTrue(HqmBridge.convert(game, RESOLVER).contains("unchanged"));
        // an edited chapter is kept when the source changes
        Files.writeString(game.resolve("config/ftbquests/quests/chapters/hqm_0.snbt"), "{edited}");
        Files.write(dir.resolve("quests.hqm"), changedBook());
        String second = HqmBridge.convert(game, RESOLVER);
        assertTrue(second.contains("left as is"), second);
        assertEquals("{edited}", Files.readString(game.resolve("config/ftbquests/quests/chapters/hqm_0.snbt")));
        assertTrue(Files.isDirectory(game.resolve("config/legacyconnector/hqm-staged")));
    }

    private static byte[] changedBook() throws IOException {
        byte[] b = book();
        // rename nothing structural: append a trailing byte so the hash differs while the parse stays valid
        byte[] out = java.util.Arrays.copyOf(b, b.length + 1);
        out[out.length - 1] = 0x55;
        return out;
    }

    @Test
    void bridgeLeavesAnAuthoredBookAlone(@TempDir Path game) throws IOException {
        Files.createDirectories(game.resolve("config/ftbquests/quests/chapters"));
        Files.writeString(game.resolve("config/ftbquests/quests/chapters/mine.snbt"), "{}");
        Files.createDirectories(game.resolve("config/hqm"));
        Files.write(game.resolve("config/hqm/quests.hqm"), book());
        assertTrue(HqmBridge.convert(game, RESOLVER).contains("not converted"));
        assertFalse(Files.exists(game.resolve("config/ftbquests/quests/chapters/hqm_0.snbt")));
    }

    @Test
    void unsupportedBookIsReportedNotThrown(@TempDir Path game) throws IOException {
        Files.createDirectories(game.resolve("config/hqm"));
        Files.write(game.resolve("config/hqm/quests.hqm"), new byte[] {5, 0, 0});
        assertTrue(HqmBridge.convert(game, RESOLVER).contains("not converted"));
    }

    /** The real quest book of a pack, when the developer copied it to the gitignored {@code test-mods-hqm/data/hqm}. */
    @Test
    void parsesARealPackBookWhenAvailable() throws IOException {
        Path real = Path.of("test-mods-hqm/data/hqm/quests.hqm");
        assumeTrue(Files.isRegularFile(real));
        HqmBook book = HqmBinaryReader.read(Files.readAllBytes(real));
        assertTrue(book.sets.size() > 0);
        assertTrue(book.quests.size() > 100);
        for (HqmBook.Quest q : book.quests.values()) {
            assertNotNull(q.name);
            for (int dep : q.requirements) assertTrue(book.quests.containsKey(dep), "dangling requirement " + dep + " of " + q.name);
        }
        var out = new HqmConverter(book, RESOLVER).convert();
        assertEquals(book.quests.size(), out.quests());
    }
}
