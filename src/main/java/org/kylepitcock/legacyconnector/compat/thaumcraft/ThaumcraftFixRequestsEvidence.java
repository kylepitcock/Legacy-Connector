package org.kylepitcock.legacyconnector.compat.thaumcraft;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.HashSet;
import java.util.Set;

/** Checks the exact requests emitted by this owner's original early and late callbacks. */
final class ThaumcraftFixRequestsEvidence {
    private ThaumcraftFixRequestsEvidence() {}
    static boolean verify(Path proof, Path owner) {
        if (proof == null || owner == null) return false;
        try {
            owner = owner.toAbsolutePath().normalize();
            String ownerHash = ThaumcraftFixCoreEvidence.hash(owner);
            var lines = Files.readAllLines(proof, StandardCharsets.UTF_8);
            if (lines.isEmpty() || !"LC-COREMOD-REQUESTS-1".equals(lines.getFirst())) return false;
            Set<String> names = new HashSet<>();
            for (int i = 1; i < lines.size(); i++) {
                String[] row = lines.get(i).split("\\t", -1);
                if (row.length != 3) return false;
                Path source = Path.of(decode(row[0])).toAbsolutePath().normalize();
                String config = decode(row[1]);
                if (!source.equals(owner)) continue;
                if (!ownerHash.equals(row[2]) || !names.add(config)) return false;
            }
            return names.equals(ThaumcraftFixMixinEvidence.ORIGINAL_CONFIGS);
        } catch (Exception | LinkageError failure) {
            return false;
        }
    }
    private static String decode(String encoded) { return new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8); }
}
