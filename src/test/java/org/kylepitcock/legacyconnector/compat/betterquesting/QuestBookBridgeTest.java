package org.kylepitcock.legacyconnector.compat.betterquesting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The Better Questing to FTB Quests conversion with a synthetic book (1.7.10 numeric ids, byte counts) and fake registries. */
class QuestBookBridgeTest {
    /** Item registry of the test: numeric ids and names of two items. */
    private static final BookConverter.Items ITEMS = new BookConverter.Items() {
        @Override
        public String resolve(JsonObject stack, boolean ignoreNbt, String[] why) {
            String id = stack.has("id:2") ? switch (stack.get("id:2").getAsInt()) {
                case 1 -> "minecraft:stone";
                case 264 -> "minecraft:diamond";
                default -> null;
            } : stack.has("id:8") && stack.get("id:8").getAsString().equals("minecraft:stone") ? "minecraft:stone" : null;
            if (id == null) why[0] = "missing registered item or matching metadata";
            return id;
        }

        @Override
        public String oreTag(String ore) { return ore.equals("ingotIron") ? "c:ingots/iron" : null; }
    };

    static final String BOOK = """
            {"format:8":"2.0.0",
             "questDatabase:9":{"0:10":{"questID:3":5,
               "properties:10":{"betterquesting:10":{"name:8":"Five","desc:8":"One%nTwo","tasklogic:8":"OR","icon:10":{"id:2":264,"Count:1":1,"Damage:2":0}}},
               "preRequisites:11":[],
               "tasks:9":{"0:10":{"index:3":0,"taskID:8":"bq_standard:retrieval","requiredItems:9":{
                            "0:10":{"id:2":1,"Count:1":8,"Damage:2":0},
                            "1:10":{"id:2":4000,"Count:1":1,"Damage:2":2},
                            "2:10":{"id:8":"minecraft:iron_ingot","OreDict:8":"ingotIron","Count:1":2,"Damage:2":0}}},
                          "1:10":{"index:3":1,"taskID:8":"bq_standard:location","dimension:3":-1,"range:3":-1,"name:8":"Nether"},
                          "2:10":{"index:3":2,"taskID:8":"bq_standard:mystery"}},
               "rewards:9":{"0:10":{"index:3":0,"rewardID:8":"bq_standard:item","rewards:9":{"0:10":{"id:2":264,"Count:1":3,"Damage:2":0}}},
                            "1:10":{"index:3":1,"rewardID:8":"bq_standard:choice","choices:9":{"0:10":{"id:2":1,"Count:1":1},"1:10":{"id:2":4000,"Count:1":1}}},
                            "2:10":{"index:3":2,"rewardID:8":"bq_standard:xp"}}},
              "1:10":{"questID:3":6,"properties:10":{"betterquesting:10":{"name:8":"Six"}},"preRequisites:11":[5],"tasks:9":{},"rewards:9":{}}},
             "questLines:9":{"0:10":{"lineID:3":1,"order:3":0,"properties:10":{"betterquesting:10":{"name:8":"Line"}},
               "quests:9":{"0:10":{"id:3":5,"x:3":0,"y:3":0}}}}}
            """;

    @Test
    void convertsStacksTasksAndRewardsAndReportsWhatItCannot() {
        var out = new BookConverter(JsonParser.parseString(BOOK).getAsJsonObject(), Map.of(), ITEMS, QuestBookBridge::dimension).convert(null);
        assertEquals(2, out.chapters()); // the line plus the unlisted quest 6
        assertEquals(2, out.quests());
        JsonObject chapter = JsonParser.parseString(out.files().get("config/ftbquests/quests/chapters/betterquesting_1.snbt")).getAsJsonObject();
        JsonObject quest = chapter.getAsJsonArray("quests").get(0).getAsJsonObject();
        var tasks = quest.getAsJsonArray("tasks");
        assertEquals("minecraft:stone", tasks.get(0).getAsJsonObject().getAsJsonObject("item").get("id").getAsString());
        assertEquals(8, tasks.get(0).getAsJsonObject().get("count").getAsInt());
        assertEquals("custom", tasks.get(1).getAsJsonObject().get("type").getAsString()); // numeric id 4000 has no item
        assertEquals("custom", tasks.get(2).getAsJsonObject().get("type").getAsString()); // the ore task
        assertEquals("minecraft:the_nether", tasks.get(3).getAsJsonObject().get("dimension").getAsString());
        assertEquals("custom", tasks.get(4).getAsJsonObject().get("type").getAsString()); // unsupported task type
        assertEquals("custom", tasks.get(5).getAsJsonObject().get("type").getAsString()); // the OR group task
        assertEquals("minecraft:diamond", quest.getAsJsonObject("icon").get("id").getAsString());
        var rewards = quest.getAsJsonArray("rewards");
        assertEquals("item", rewards.get(0).getAsJsonObject().get("type").getAsString());
        assertEquals(3, rewards.get(0).getAsJsonObject().get("count").getAsInt());
        assertEquals("all_table", rewards.get(1).getAsJsonObject().get("type").getAsString()); // a choice with an unresolved item stays unclaimable
        assertTrue(rewards.get(1).getAsJsonObject().get("exclude_from_claim_all").getAsBoolean());
        assertEquals("all_table", rewards.get(2).getAsJsonObject().get("type").getAsString());
        assertEquals(BookConverter.slotId(5, 5, 1, 0), rewards.get(1).getAsJsonObject().get("id").getAsString());
        assertTrue(out.gaps().stream().anyMatch(g -> g[2].equals("unsupported task type bq_standard:mystery")));
        assertTrue(out.gaps().stream().anyMatch(g -> g[2].equals("unsupported reward type bq_standard:xp")));
        assertEquals(2, out.unresolvedItems()); // the 4000 task stack and the 4000 choice
        assertTrue(out.files().get("config/ftbquests/quests/lang/en_us.snbt").contains("Five"));
        JsonObject lang = JsonParser.parseString(out.files().get("config/ftbquests/quests/lang/en_us.snbt")).getAsJsonObject();
        assertEquals(2, lang.getAsJsonArray("quest." + BookConverter.objectId(2, 5) + ".quest_desc").size());
    }

    @Test
    void orGroupsAndOreTasksProduceTheKubeJsScript() {
        var out = new BookConverter(JsonParser.parseString(BOOK).getAsJsonObject(), Map.of(), ITEMS, QuestBookBridge::dimension)
                .convert("groups=/* BQ_GROUPS */ {};ores=/* BQ_ORES */ {};deps=/* BQ_DEPENDENCIES */ []");
        String script = out.files().get("kubejs/startup_scripts/legacyconnector_bq_task_groups.js");
        assertTrue(script.contains(BookConverter.slotId(8, 5)));
        assertTrue(script.contains("c:ingots/iron"));
        assertTrue(script.contains(BookConverter.slotId(10, 6))); // quest 6 has prerequisites and no tasks
    }

    @Test
    void conversionIsIdempotentAndNeverOverwritesHandEditedBooks(@TempDir Path game) throws IOException {
        Path source = game.resolve("config/betterquesting/DefaultQuests.json");
        Files.createDirectories(source.getParent());
        Files.writeString(source, BOOK);

        String first = QuestBookBridge.convert(game, ITEMS);
        assertTrue(first.contains("converted: 2 chapters and 2 quests"), first);
        assertTrue(Files.isRegularFile(game.resolve("config/ftbquests/quests/chapters/betterquesting_1.snbt")));
        assertTrue(Files.isRegularFile(game.resolve("config/legacyconnector/betterquesting-conversion.json")));
        assertTrue(Files.isRegularFile(game.resolve("kubejs/startup_scripts/legacyconnector_bq_task_groups.js")));

        assertTrue(QuestBookBridge.convert(game, ITEMS).contains("unchanged"));

        // a changed source with untouched output is converted again
        Files.writeString(source, BOOK.replace("\"Five\"", "\"Fifth\""));
        assertTrue(QuestBookBridge.convert(game, ITEMS).contains("converted"));
        assertTrue(Files.readString(game.resolve("config/ftbquests/quests/lang/en_us.snbt")).contains("Fifth"));

        // a hand-edited converted file blocks the next conversion and the new one is staged
        Path chapter = game.resolve("config/ftbquests/quests/chapters/betterquesting_1.snbt");
        Files.writeString(chapter, Files.readString(chapter) + "\n// edited by the pack author\n");
        Files.writeString(source, BOOK.replace("\"Five\"", "\"Fifths\""));
        String staged = QuestBookBridge.convert(game, ITEMS);
        assertTrue(staged.contains("left as is"), staged);
        assertTrue(Files.readString(chapter).contains("edited by the pack author"));
        assertFalse(Files.readString(game.resolve("config/ftbquests/quests/lang/en_us.snbt")).contains("Fifths"));
        try (var walk = Files.walk(game.resolve("config/legacyconnector/betterquesting-staged"))) {
            assertTrue(walk.anyMatch(p -> p.endsWith("lang/en_us.snbt")));
        }
    }

    @Test
    void anExistingAuthorBookIsNotTouchedAndOtherFormatsAreRejected(@TempDir Path game) throws IOException {
        Path source = game.resolve("config/betterquesting/DefaultQuests.json");
        Files.createDirectories(source.getParent());
        Files.writeString(source, BOOK);
        Path theirs = game.resolve("config/ftbquests/quests/chapters/mine.snbt");
        Files.createDirectories(theirs.getParent());
        Files.writeString(theirs, "{}");
        assertTrue(QuestBookBridge.convert(game, ITEMS).contains("not converted"));
        assertEquals("{}", Files.readString(theirs));
        assertFalse(Files.exists(game.resolve("config/legacyconnector/betterquesting-conversion.json")));

        Files.delete(theirs);
        Files.writeString(source, BOOK.replace("2.0.0", "9.9.9"));
        assertTrue(QuestBookBridge.convert(game, ITEMS).contains("not supported"));
        assertFalse(Files.exists(game.resolve("config/ftbquests/quests/chapters/betterquesting_1.snbt")));
    }

    @Test
    void idsMatchTheReferenceConverter() {
        assertEquals("0001000000000003", BookConverter.objectId(1, 3));
        assertEquals("0003000000000011", BookConverter.slotId(3, 17, 0, 0));
        assertEquals("0004000000110103", BookConverter.slotId(4, 17, 1, 3));
    }
}
