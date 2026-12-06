package org.kylepitcock.legacyconnector.compat.thaumcraft;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Set;

/** Validates per-launch observations against the actual translated owner and target jars. */
final class ThaumcraftFixCoreEvidence {
    private static final String HEADER = "LC-COREMOD-EVIDENCE-1";
    private static final String EXECUTOR = "thecodex6824.thaumcraftfix.core.TransformerExecutor";
    private static final Set<String> TARGETS = Set.of("thaumcraft.common.world.aura.AuraHandler", "thaumcraft.common.world.ThaumcraftWorldGenerator");
    private ThaumcraftFixCoreEvidence() {}

    static boolean verify(Path proof, Path owner, Path target) {
        if (proof == null || owner == null || target == null) return false;
        try {
            owner = owner.toAbsolutePath().normalize(); target = target.toAbsolutePath().normalize();
            String ownerHash = hash(owner), targetHash = hash(target);
            var lines = Files.readAllLines(proof, StandardCharsets.UTF_8);
            if (lines.isEmpty() || !HEADER.equals(lines.getFirst())) return false;
            Set<String> found = new HashSet<>();
            for (int i = 1; i < lines.size(); i++) {
                String[] row = lines.get(i).split("\\t", -1);
                if (row.length != 10) return false;
                Path rowOwner = Path.of(decode(row[0])).toAbsolutePath().normalize();
                Path rowTarget = Path.of(decode(row[1])).toAbsolutePath().normalize();
                String transformer = decode(row[2]), type = decode(row[3]);
                if (!rowOwner.equals(owner) || !rowTarget.equals(target) || !transformer.equals(EXECUTOR) || !TARGETS.contains(type)) continue;
                if (!row[4].matches("[0-9a-f]{64}") || !row[5].matches("[0-9a-f]{64}") || row[4].equals(row[5])
                        || !row[6].equals("CHANGED") || !row[7].equals(ownerHash) || !row[8].equals(targetHash)
                        || !row[9].equals(row[5])
                        || !found.add(type)) return false;
            }
            return found.equals(TARGETS);
        } catch (Exception | LinkageError failure) {
            return false;
        }
    }

    private static String decode(String encoded) {
        return new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8);
    }
    static String hash(Path path) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream input = Files.newInputStream(path)) {
            byte[] buf = new byte[8192];
            for (int n; (n = input.read(buf)) != -1;) digest.update(buf, 0, n);
        }
        return HexFormat.of().formatHex(digest.digest());
    }
}
