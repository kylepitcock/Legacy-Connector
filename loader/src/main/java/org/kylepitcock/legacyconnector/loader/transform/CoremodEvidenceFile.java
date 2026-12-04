package org.kylepitcock.legacyconnector.loader.transform;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Cold-translation observations, bound to the exact final split jars. Never a mixin-admission decision. */
public final class CoremodEvidenceFile {
    private CoremodEvidenceFile() {}

    /** Maps original inputs to their exact post-split jar in resolver order. */
    public static Map<Path, Path> remapOwners(Map<Path, Path> owners, List<Path> inputs, List<Path> outputs) throws IOException {
        if (inputs.size() != outputs.size()) throw new IOException("split result has no exact owner mapping");
        Map<Path, Path> split = new HashMap<>();
        for (int i = 0; i < inputs.size(); i++) {
            if (split.put(inputs.get(i), outputs.get(i)) != null) throw new IOException("duplicate split input");
        }
        Map<Path, Path> result = new HashMap<>();
        for (var entry : owners.entrySet()) {
            Path output = split.get(entry.getValue());
            if (output == null) throw new IOException("no split owner for " + entry.getKey());
            result.put(entry.getKey(), output);
        }
        return result;
    }

    public static boolean writeRequests(Path file, List<StagedMixinRegistrations.Request> requests,
                                        Map<Path, Path> owners) throws IOException {
        StringBuilder text = new StringBuilder("LC-COREMOD-REQUESTS-1\n");
        Map<Path, String> hashes = new HashMap<>();
        for (var request : requests) {
            Path owner = owners.get(request.owner());
            if (owner == null) throw new IOException("No exact translated owner for requested mixin config");
            owner = owner.toAbsolutePath().normalize();
            String ownerHash = hashes.get(owner);
            if (ownerHash == null) { ownerHash = hash(owner); hashes.put(owner, ownerHash); }
            text.append(encode(owner.toString())).append('\t').append(encode(request.configuration()))
                    .append('\t').append(ownerHash).append('\n');
        }
        if (requests.isEmpty()) return false;
        writeAtomically(file, text);
        return true;
    }

    public static boolean write(Path file, List<LegacyCoreModTransformers.TransformEvidence> observations,
                                Map<Path, Path> owners, Set<Path> rebuilt) throws IOException {
        StringBuilder text = new StringBuilder("LC-COREMOD-EVIDENCE-1\n");
        Map<Path, String> hashes = new HashMap<>();
        int written = 0;
        for (var observation : observations) {
            if (observation.targetOwner() == null || !rebuilt.contains(observation.targetOwner())) continue;
            Path owner = owners.get(observation.owner());
            Path target = owners.get(observation.targetOwner());
            if (owner == null || target == null) throw new IOException("No exact translated owner for coremod evidence");
            owner = owner.toAbsolutePath().normalize();
            target = target.toAbsolutePath().normalize();
            String ownerHash = hashes.get(owner), targetHash = hashes.get(target);
            if (ownerHash == null) { ownerHash = hash(owner); hashes.put(owner, ownerHash); }
            if (targetHash == null) { targetHash = hash(target); hashes.put(target, targetHash); }
            text.append(encode(owner.toString())).append('\t').append(encode(target.toString())).append('\t')
                    .append(encode(observation.transformer())).append('\t').append(encode(observation.className())).append('\t')
                    .append(observation.inputSha256()).append('\t')
                    .append(observation.outputSha256() == null ? "-" : observation.outputSha256()).append('\t')
                    .append(observation.status()).append('\t').append(ownerHash).append('\t').append(targetHash).append('\t')
                    .append(observation.finalRawSha256() == null ? "-" : observation.finalRawSha256()).append('\n');
            written++;
        }
        if (written == 0) return false;
        writeAtomically(file, text);
        return true;
    }

    private static void writeAtomically(Path file, CharSequence text) throws IOException {
        Path parent = file.toAbsolutePath().getParent();
        Files.createDirectories(parent);
        Path temporary = Files.createTempFile(parent, "coremod-evidence-", ".tmp");
        try {
            Files.writeString(temporary, text, StandardCharsets.UTF_8);
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static String hash(Path path) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (var in = Files.newInputStream(path)) {
                byte[] buffer = new byte[8192];
                for (int n; (n = in.read(buffer)) != -1;) digest.update(buffer, 0, n);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private static String encode(String text) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }
}
