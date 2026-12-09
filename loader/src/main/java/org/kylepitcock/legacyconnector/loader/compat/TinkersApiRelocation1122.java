package org.kylepitcock.legacyconnector.loader.compat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.kylepitcock.legacyconnector.loader.LegacyJar;
import org.kylepitcock.legacyconnector.loader.LegacyVersion;
import org.kylepitcock.legacyconnector.loader.LibraryBridges;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 1.12.2 Tinkers' Construct next to a modern one (Modern Foundry, or Neo Tinkers' which keeps the id {@code tconstruct}). The original mod is not run: its jar is taken out of the list of
 * mods to translate and moved into {@code mods/1.12.2/api/}, where it serves add-ons as an API-only library (see the wiki, "Original 1.12.2
 * APIs alongside a native replacement"). Labelled, isolated and easy to remove; keyed by mod id.
 */
public final class TinkersApiRelocation1122 {
    private static final Logger LOG = LoggerFactory.getLogger("Legacy Connector");
    private static final String LEGACY_ID = "tconstruct";
    private static final String FOUNDRY_ID = "modernfoundry";

    private TinkersApiRelocation1122() {}

    /** Removes a 1.12.2 Tinkers' Construct jar from {@code legacy} when the modern successor is installed and moves it to the api folder. */
    public static void apply(Path modsDir, List<LegacyJar> legacy, Set<String> modernIds) {
        if (modernIds == null) return;
        boolean foundry = modernIds.contains(FOUNDRY_ID);
        if (!foundry && !modernIds.contains(LEGACY_ID)) return;
        String name = foundry ? "Modern Foundry" : "Neo Tinkers'";
        Path apiDir = modsDir.resolve("1.12.2").resolve("api");
        for (LegacyJar jar : List.copyOf(legacy)) {
            if (jar.version != LegacyVersion.V1_12_2 || !jar.hasMods() || jar.mods.stream().noneMatch(m -> LEGACY_ID.equals(m.modernId()))) continue;
            Path path = jar.path;
            if (path == null || path.getParent() != null && path.getParent().equals(apiDir)) continue;
            if (foundry) LibraryBridges.addDefaultAlias(LEGACY_ID, FOUNDRY_ID);
            legacy.remove(jar);
            Path target = apiDir.resolve(path.getFileName());
            try {
                Files.createDirectories(apiDir);
                if (Files.exists(target)) {
                    LOG.info("Legacy Connector: {} is not loaded, {} replaces it; {} already holds a copy of the API", path.getFileName(), name, apiDir);
                } else {
                    Files.move(path, target);
                    jar.path = target;
                    LOG.info("Legacy Connector: Tinkers' Construct 1.12.2 is not loaded because {} is installed; moved {} to {} as its API library", name, path.getFileName(), apiDir);
                }
            } catch (IOException | RuntimeException e) {
                LOG.warn("Legacy Connector: Tinkers' Construct 1.12.2 is not loaded because {} is installed, but {} could not be moved to {}: {}", name, path, apiDir, e.toString());
            }
        }
    }
}
