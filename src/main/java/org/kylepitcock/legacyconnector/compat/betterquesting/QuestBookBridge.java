package org.kylepitcock.legacyconnector.compat.betterquesting;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import org.kylepitcock.legacyconnector.core.LegacyConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Compat label: Better Questing (mod id {@code betterquesting}). When FTB Quests is installed, the legacy Better Questing is not loaded
 * (loader bridge {@code betterquesting}) and the book it would have shown, {@code config/betterquesting/DefaultQuests.json}, is converted
 * into FTB Quests' {@code config/ftbquests/quests} before the server loads quests. Idempotent and never destructive, see
 * {@link ConversionLedger}. Switch: {@code bridges.betterquesting.enabled}. Saved player progress is not imported here: it needs the
 * legacy-player to FTB-team routing that only a pack author can supply ({@code tools/compat/betterquesting/import_progress.py}).
 */
public final class QuestBookBridge {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/BetterQuesting");

    private QuestBookBridge() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ServerAboutToStartEvent.class, e -> {
            if (!LegacyConfig.bridgeEnabled("betterquesting") || !ModList.get().isLoaded("ftbquests")) return;
            try {
                convert(FMLPaths.GAMEDIR.get(), new RuntimeItems());
            } catch (IOException | RuntimeException | LinkageError ex) {
                LOG.error("Could not convert the Better Questing book", ex);
            }
        });
    }

    static String dimension(int legacy) {
        return switch (legacy) {
            case 0 -> "minecraft:overworld";
            case -1 -> "minecraft:the_nether";
            case 1 -> "minecraft:the_end";
            default -> null;
        };
    }

    /** @return a one-line summary, also logged */
    static String convert(Path gameDir, BookConverter.Items items) throws IOException {
        Path source = gameDir.resolve("config/betterquesting/DefaultQuests.json");
        if (!Files.isRegularFile(source)) {
            // no Better Questing in the pack (the common case when FTB Quests is installed alone): nothing to say
            LOG.debug("no Better Questing book at config/betterquesting/DefaultQuests.json: nothing to convert");
            return "no Better Questing book";
        }
        byte[] bytes = Files.readAllBytes(source);
        String hash = ConversionLedger.sha256(bytes);
        var decision = ConversionLedger.decide(gameDir, hash);
        switch (decision.action()) {
            case UNCHANGED -> {
                return log("Better Questing book unchanged since the last conversion: nothing to do");
            }
            case AUTHOR_BOOK -> {
                return log("Better Questing book not converted: " + decision.detail() + " (written by hand or by another tool); delete them to convert");
            }
            default -> { }
        }
        JsonObject book = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
        String format = book.has("format:8") ? book.get("format:8").getAsString() : "none";
        if (!format.equals("2.0.0")) return log("Better Questing book format " + format + " is not supported (expected 2.0.0): not converted");
        BookConverter.Output out = new BookConverter(book, Map.of(), items, QuestBookBridge::dimension).convert(BookConverter.loadScriptTemplate());
        Map<String, String> files = new LinkedHashMap<>(out.files());
        String summary = out.chapters() + " chapters and " + out.quests() + " quests, " + out.unresolvedItems() + " unresolved items, "
                + out.gaps().size() + " gap rows";
        files.put("config/legacyconnector/betterquesting-unresolved.tsv", tsv(new String[] {"legacy_quest_id", "role", "reason", "source"}, out.gaps()));
        if (decision.action() == ConversionLedger.Action.EDITED) {
            Path staged = ConversionLedger.stage(gameDir, hash, files);
            return log("Better Questing book changed, but " + decision.detail() + ": the existing FTB Quests book is left as is; the new conversion ("
                    + summary + ") is in " + staged);
        }
        ConversionLedger.write(gameDir, hash, files);
        if (!out.files().containsKey("kubejs/startup_scripts/legacyconnector_bq_task_groups.js") && out.gaps().isEmpty()) {
            return log("Better Questing book converted: " + summary);
        }
        return log("Better Questing book converted: " + summary + " (see config/legacyconnector/betterquesting-unresolved.tsv); saved progress is not imported");
    }

    private static String log(String line) {
        LOG.info(line);
        return line;
    }

    private static String tsv(String[] header, Iterable<String[]> rows) {
        StringBuilder sb = new StringBuilder(String.join("\t", header)).append('\n');
        for (String[] row : rows) {
            StringBuilder line = new StringBuilder();
            for (int i = 0; i < row.length; i++) line.append(i == 0 ? "" : "\t").append(row[i].replace('\t', ' ').replace('\n', ' '));
            sb.append(line).append('\n');
        }
        return sb.toString();
    }
}
