package org.kylepitcock.legacyconnector.loader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Mods that broke the previous launch. The run time (core/Quarantine) writes {@code .legacyconnector/quarantine.tsv} when a 1.20.1 mod
 * reported a loading error; this class reads it at the next start and the locator leaves those jars out, so a pack with one broken
 * mod starts instead of crashing on every launch. An entry applies to the jar it was written for (file name and size): a new version
 * of the mod gets a new try. Deleting the file, or {@code quarantine.enabled=false}, tries everything again.
 * Format: {@code fmlId TAB jar file name TAB jar size TAB reason}. This class is the reader of the same format as the run time's writer.
 */
public final class Quarantine {
    public static final String FILE = "quarantine.tsv";
    public static final String LOADED_FILE = "loaded-1201.tsv";

    public record Entry(String modId, String jarName, long jarSize, String reason) {}

    private Quarantine() {}

    public static boolean enabled(Path modsDir) {
        return !"false".equalsIgnoreCase(LibraryBridges.readConfig(modsDir).getProperty("quarantine.enabled", "true").trim());
    }

    public static Map<String, Entry> read(Path gameDir) {
        Map<String, Entry> out = new HashMap<>();
        Path file = gameDir.resolve(".legacyconnector").resolve(FILE);
        if (!Files.isRegularFile(file)) return out;
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                String[] p = line.split("\t", 4);
                if (p.length < 3 || p[0].isBlank() || p[0].startsWith("#")) continue;
                try {
                    out.put(p[0], new Entry(p[0], p[1], Long.parseLong(p[2].trim()), p.length > 3 ? p[3] : ""));
                } catch (NumberFormatException ignored) {
                    // a hand-edited line that does not parse is not an entry
                }
            }
        } catch (IOException e) {
            // an unreadable list quarantines nothing
        }
        return out;
    }

    /** The entry that applies to this jar (same mod id, file name and size), or null. */
    public static Entry matching(Map<String, Entry> entries, LegacyJar jar) {
        if (entries.isEmpty() || jar.version != LegacyVersion.V1_20_1 || jar.path == null) return null;
        long size;
        try {
            size = Files.size(jar.path);
        } catch (IOException e) {
            return null;
        }
        for (LegacyModDecl mod : jar.mods) {
            Entry e = entries.get(mod.fmlId());
            if (e != null && e.jarName().equals(jar.path.getFileName().toString()) && e.jarSize() == size) return e;
        }
        return null;
    }

    /** Written at every start: which jar each 1.20.1 mod id came from, so the run time can stamp a failure with the jar's identity. */
    public static void writeLoaded(Path gameDir, List<LegacyJar> jars) {
        List<String> lines = new ArrayList<>();
        for (LegacyJar jar : jars) {
            if (jar.version != LegacyVersion.V1_20_1 || jar.path == null) continue;
            try {
                long size = Files.size(jar.path);
                for (LegacyModDecl mod : jar.mods) lines.add(mod.fmlId() + "\t" + jar.path.getFileName() + "\t" + size);
            } catch (IOException ignored) {
                // no identity, no entry
            }
        }
        try {
            Path dir = gameDir.resolve(".legacyconnector");
            Files.createDirectories(dir);
            Files.write(dir.resolve(LOADED_FILE), lines, StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            // the quarantine just cannot record this launch's failures
        }
    }
}
