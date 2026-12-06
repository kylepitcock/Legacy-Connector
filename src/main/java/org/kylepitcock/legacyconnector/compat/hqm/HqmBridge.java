package org.kylepitcock.legacyconnector.compat.hqm;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import org.kylepitcock.legacyconnector.compat.betterquesting.ConversionLedger;
import org.kylepitcock.legacyconnector.compat.betterquesting.RuntimeItems;
import org.kylepitcock.legacyconnector.core.LegacyConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Compat label: Hardcore Questing Mode (mod id {@code HardcoreQuesting}, 1.7.10). When FTB Quests is installed, the legacy HQM is not loaded
 * (loader bridge {@code hardcorequesting}) and its quest book, {@code config/hqm/quests.hqm} (or, when that file is absent, the JSON quest sets
 * in {@code config/hqm/QuestFiles}), is converted into FTB Quests' {@code config/ftbquests/quests} before the server loads quests. Idempotent and
 * never destructive, see {@link ConversionLedger} (marker {@code hqm-conversion.json}). Switch: {@code bridges.hqm.enabled}. With FTB Quests
 * absent or the switch off, HQM loads as a legacy mod and nothing here runs. Saved player progress ({@code HardcoreQuesting/players.dat}) is not
 * imported.
 */
public final class HqmBridge {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/HQM");
    static final String NAME = "hqm";

    private HqmBridge() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ServerAboutToStartEvent.class, e -> {
            if (!LegacyConfig.bridgeEnabled(NAME) || !ModList.get().isLoaded("ftbquests")) return;
            try {
                convert(FMLPaths.GAMEDIR.get(), new Runtime());
            } catch (IOException | RuntimeException | LinkageError ex) {
                LOG.error("Could not convert the Hardcore Questing Mode quest book", ex);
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

    /** @return a one-line summary, also logged; null when there is no HQM quest data at all (nothing is logged then) */
    static String convert(Path gameDir, HqmConverter.Resolver resolver) throws IOException {
        Path dir = gameDir.resolve("config/hqm");
        Path binary = dir.resolve("quests.hqm");
        Path sets = dir.resolve("QuestFiles");
        byte[] source;
        HqmBook book;
        String origin;
        if (Files.isRegularFile(binary)) {
            source = Files.readAllBytes(binary);
            origin = "config/hqm/quests.hqm";
            try {
                book = HqmBinaryReader.read(source);
            } catch (IOException ex) {
                return log(origin + " is not converted: " + ex.getMessage());
            }
        } else {
            Map<String, byte[]> files = new LinkedHashMap<>();
            if (Files.isDirectory(sets)) {
                List<Path> list = new ArrayList<>();
                try (var stream = Files.list(sets)) {
                    stream.filter(p -> p.getFileName().toString().endsWith(".json") && !p.getFileName().toString().equals("reputations.json"))
                            .sorted().forEach(list::add);
                }
                for (Path p : list) files.put(p.getFileName().toString().replaceAll("\\.json$", ""), Files.readAllBytes(p));
            }
            if (files.isEmpty()) return null;
            origin = "config/hqm/QuestFiles";
            java.io.ByteArrayOutputStream joined = new java.io.ByteArrayOutputStream();
            for (var e : files.entrySet()) {
                joined.writeBytes(e.getKey().getBytes(StandardCharsets.UTF_8));
                joined.writeBytes(e.getValue());
            }
            source = joined.toByteArray();
            try {
                book = HqmJsonReader.read(files);
            } catch (IOException ex) {
                return log(origin + " is not converted: " + ex.getMessage());
            }
        }
        String hash = ConversionLedger.sha256(source);
        var decision = ConversionLedger.decide(gameDir, NAME, hash);
        switch (decision.action()) {
            case UNCHANGED -> {
                return log("Hardcore Questing quest book unchanged since the last conversion: nothing to do");
            }
            case AUTHOR_BOOK -> {
                return log("Hardcore Questing quest book not converted: " + decision.detail() + " (written by hand or by another tool); delete them to convert");
            }
            default -> { }
        }
        HqmConverter.Output out = new HqmConverter(book, resolver).convert();
        Map<String, String> files = new LinkedHashMap<>(out.files());
        String summary = out.chapters() + " quest sets and " + out.quests() + " quests from " + origin + ", " + out.unresolvedItems() + " unresolved items, "
                + out.gaps().size() + " gap rows";
        files.put("config/legacyconnector/hqm-unresolved.tsv", tsv(new String[] {"legacy_quest_id", "role", "reason", "source"}, out.gaps()));
        if (decision.action() == ConversionLedger.Action.EDITED) {
            Path staged = ConversionLedger.stage(gameDir, NAME, hash, files);
            return log("Hardcore Questing quest book changed, but " + decision.detail() + ": the existing FTB Quests book is left as is; the new conversion ("
                    + summary + ") is in " + staged);
        }
        ConversionLedger.write(gameDir, NAME, hash, files);
        return log("Hardcore Questing quest book converted: " + summary + (out.gaps().isEmpty() ? "" : " (see config/legacyconnector/hqm-unresolved.tsv)")
                + "; saved progress is not imported");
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

    /** Resolves legacy names through the layer's registries at runtime. */
    static final class Runtime implements HqmConverter.Resolver {
        private final RuntimeItems items = new RuntimeItems();

        @Override
        public String item(HqmBook.Stack stack, String[] why) {
            JsonObject raw = new JsonObject();
            raw.addProperty("id:8", stack.id());
            int damage = stack.damage();
            raw.addProperty("Damage:2", damage == Short.MAX_VALUE ? 0 : damage);
            return items.resolve(raw, true, why);
        }

        @Override
        public String fluid(String legacyName) {
            return findByPath(BuiltInRegistries.FLUID.keySet(), legacyName, true);
        }

        @Override
        public String entity(String legacyName) {
            String vanilla = HqmConverter.VANILLA_MOBS.get(legacyName);
            if (vanilla != null) return vanilla;
            return findByPath(BuiltInRegistries.ENTITY_TYPE.keySet(), legacyName, false);
        }

        @Override
        public String dimension(int legacy) {
            return HqmBridge.dimension(legacy);
        }

        private static String findByPath(Iterable<ResourceLocation> keys, String legacyName, boolean fluid) {
            String lower = legacyName.toLowerCase(Locale.ROOT);
            String namespace = null;
            int dot = lower.indexOf('.');
            int colon = lower.indexOf(':');
            if (colon > 0) {
                namespace = lower.substring(0, colon);
                lower = lower.substring(colon + 1);
            } else if (dot > 0 && !fluid) {
                namespace = lower.substring(0, dot);
                lower = lower.substring(dot + 1);
            }
            String snake = lower.replaceAll("[ .]", "_");
            for (ResourceLocation key : keys) {
                if (namespace != null && !key.getNamespace().equals(namespace)) continue;
                if (key.getPath().equals(lower) || key.getPath().equals(snake)) return key.toString();
            }
            return null;
        }
    }
}
