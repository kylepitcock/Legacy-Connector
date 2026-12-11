package org.kylepitcock.legacyconnector.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.neoforged.fml.ModLoader;
import net.neoforged.fml.ModLoadingIssue;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Writer of the quarantine list the loader reads at the next start (loader class {@code Quarantine} documents the format and the reasons).
 * When the game ends with loading errors that name a translated 1.20.1 mod, that mod is listed, so the next launch leaves it out
 * and the rest of the pack starts. A shutdown hook does it because a loading error stops FML before any later event could.
 */
public final class Quarantine {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Quarantine");

    private Quarantine() {}

    public static void install(Set<String> modIds) {
        if (modIds.isEmpty()) return;
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                record(modIds, ModLoader.getLoadingIssues());
            } catch (Throwable t) {
                // a shutdown hook must not fail the shutdown
            }
        }, "LegacyConnector-quarantine"));
    }

    static void record(Set<String> modIds, List<ModLoadingIssue> issues) {
        Map<String, String> failed = new LinkedHashMap<>();
        for (ModLoadingIssue issue : issues) {
            if (issue.severity() != ModLoadingIssue.Severity.ERROR || issue.affectedMod() == null) continue;
            String id = issue.affectedMod().getModId();
            if (!modIds.contains(id) || failed.containsKey(id)) continue;
            String key = issue.translationKey() == null ? "" : issue.translationKey();
            // a missing or wrong dependency is the pack's to fix, not a defect of the mod: installing it must not leave the mod disabled
            if (key.contains("dependency") || key.contains("missing")) continue;
            failed.put(id, reason(issue));
        }
        if (failed.isEmpty()) return;
        Path dir = FMLPaths.GAMEDIR.get().resolve(".legacyconnector");
        Map<String, String[]> loaded = loaded(dir.resolve("loaded-1201.tsv"));
        List<String> lines = new ArrayList<>();
        try {
            Path file = dir.resolve("quarantine.tsv");
            if (Files.isRegularFile(file)) lines.addAll(Files.readAllLines(file, StandardCharsets.UTF_8));
            for (Map.Entry<String, String> e : failed.entrySet()) {
                String[] jar = loaded.get(e.getKey());
                if (jar == null) continue;
                lines.removeIf(l -> l.startsWith(e.getKey() + "\t"));
                lines.add(e.getKey() + "\t" + jar[0] + "\t" + jar[1] + "\t" + e.getValue());
                LOG.error("Legacy Connector will leave {} out on the next launch: {}", e.getKey(), e.getValue());
            }
            Files.write(file, lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOG.warn("Could not write the quarantine list: {}", e.toString());
        }
    }

    private static String reason(ModLoadingIssue issue) {
        Throwable c = issue.cause();
        String text;
        if (c != null) {
            while (c.getCause() != null && c.getCause() != c) c = c.getCause();
            text = c.getClass().getSimpleName() + (c.getMessage() == null ? "" : ": " + c.getMessage());
        } else {
            text = String.valueOf(issue.translationKey());
        }
        text = text.replaceAll("\\s+", " ").trim();
        return text.length() > 160 ? text.substring(0, 160) + "..." : text;
    }

    private static Map<String, String[]> loaded(Path file) {
        Map<String, String[]> out = new LinkedHashMap<>();
        try {
            if (!Files.isRegularFile(file)) return out;
            for (String l : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                String[] p = l.split("\t");
                if (p.length >= 3) out.putIfAbsent(p[0], new String[] {p[1], p[2]});
            }
        } catch (IOException ignored) {
            // nothing to stamp with: no entry is written
        }
        return out;
    }
}
