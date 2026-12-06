package org.kylepitcock.legacyconnector.compat.betterquesting;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Compat label: Better Questing. Decides whether a converted book is written, and records what was written, so conversion is
 * idempotent: it runs once per change of the source book, and a book the pack author edited after conversion (or one that was never
 * ours) is never overwritten. The marker is {@code config/legacyconnector/betterquesting-conversion.json}.
 */
public final class ConversionLedger {
    public enum Action {
        /** Write the converted files into the game directory. */
        WRITE,
        /** The source book is unchanged since the last conversion. */
        UNCHANGED,
        /** Quest files exist that this layer did not write: leave them alone. */
        AUTHOR_BOOK,
        /** The source changed but the converted files were edited by hand: stage the new conversion next to them instead. */
        EDITED
    }

    public record Decision(Action action, String detail) {}

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    static final String MARKER = "config/legacyconnector/betterquesting-conversion.json";

    static String marker(String name) {
        return "config/legacyconnector/" + name + "-conversion.json";
    }
    static final String QUESTS = "config/ftbquests/quests";

    private ConversionLedger() {}

    public static String sha256(byte[] bytes) {
        try {
            return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String sha256(String text) {
        return sha256(text.getBytes(StandardCharsets.UTF_8));
    }

    public static Decision decide(Path gameDir, String sourceHash) throws IOException {
        return decide(gameDir, "betterquesting", sourceHash);
    }

    /** @param name the converting bridge ({@code betterquesting}, {@code hqm}): names its marker file and staging folder */
    public static Decision decide(Path gameDir, String name, String sourceHash) throws IOException {
        Path marker = gameDir.resolve(marker(name));
        if (!Files.isRegularFile(marker)) {
            return hasQuestFiles(gameDir.resolve(QUESTS)) ? new Decision(Action.AUTHOR_BOOK, QUESTS + " already holds quest files")
                    : new Decision(Action.WRITE, "first conversion");
        }
        JsonObject recorded = JsonParser.parseString(Files.readString(marker)).getAsJsonObject();
        if (recorded.get("source_sha256").getAsString().equals(sourceHash)) return new Decision(Action.UNCHANGED, "source book unchanged");
        for (var e : recorded.getAsJsonObject("files").entrySet()) {
            Path file = gameDir.resolve(e.getKey());
            if (!Files.isRegularFile(file) || !sha256(Files.readAllBytes(file)).equals(e.getValue().getAsString())) {
                return new Decision(Action.EDITED, e.getKey() + " was changed after the last conversion");
            }
        }
        return new Decision(Action.WRITE, "source book changed");
    }

    private static boolean hasQuestFiles(Path quests) throws IOException {
        if (!Files.isDirectory(quests)) return false;
        try (var walk = Files.walk(quests)) {
            return walk.anyMatch(Files::isRegularFile);
        }
    }

    /** Writes the files (replacing the previous conversion's) and the marker. */
    public static void write(Path gameDir, String sourceHash, Map<String, String> files) throws IOException {
        write(gameDir, "betterquesting", sourceHash, files);
    }

    public static void write(Path gameDir, String name, String sourceHash, Map<String, String> files) throws IOException {
        Path marker = gameDir.resolve(marker(name));
        if (Files.isRegularFile(marker)) {
            JsonObject recorded = JsonParser.parseString(Files.readString(marker)).getAsJsonObject();
            for (var e : recorded.getAsJsonObject("files").entrySet()) Files.deleteIfExists(gameDir.resolve(e.getKey()));
        }
        Map<String, String> hashes = new LinkedHashMap<>();
        for (var e : files.entrySet()) {
            Path target = gameDir.resolve(e.getKey());
            Files.createDirectories(target.getParent());
            Files.writeString(target, e.getValue(), StandardCharsets.UTF_8);
            hashes.put(e.getKey(), sha256(e.getValue()));
        }
        JsonObject out = new JsonObject();
        out.addProperty("source_sha256", sourceHash);
        out.add("files", GSON.toJsonTree(hashes));
        Files.createDirectories(marker.getParent());
        Files.writeString(marker, GSON.toJson(out), StandardCharsets.UTF_8);
    }

    /** Stages a conversion that may not be applied, under {@code config/legacyconnector/betterquesting-staged/<hash>/}. */
    public static Path stage(Path gameDir, String sourceHash, Map<String, String> files) throws IOException {
        return stage(gameDir, "betterquesting", sourceHash, files);
    }

    public static Path stage(Path gameDir, String name, String sourceHash, Map<String, String> files) throws IOException {
        Path root = gameDir.resolve("config/legacyconnector/" + name + "-staged").resolve(sourceHash.substring(0, 12));
        for (var e : files.entrySet()) {
            Path target = root.resolve(e.getKey());
            Files.createDirectories(target.getParent());
            Files.writeString(target, e.getValue(), StandardCharsets.UTF_8);
        }
        return root;
    }
}
