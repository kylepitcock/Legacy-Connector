package org.kylepitcock.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CoremodEvidenceFileTest {
    @Test void writesOnlyRebuiltTargetsAndBindsFinalJarHashes(@TempDir Path temp) throws Exception {
        var source = temp.resolve("source.jar");
        var target = temp.resolve("target.jar");
        var sourceOut = Files.writeString(temp.resolve("source-out.jar"), "source");
        var targetOut = Files.writeString(temp.resolve("target-out.jar"), "target");
        var evidence = new LegacyCoreModTransformers.TransformEvidence(source, target, "owner.Executor", "mod.Target",
                "input", "output", LegacyCoreModTransformers.TransformEvidence.Status.CHANGED, "output");
        var output = temp.resolve("proof.tsv");
        var owners = Map.of(source, sourceOut, target, targetOut);
        assertFalse(CoremodEvidenceFile.write(output, List.of(evidence), owners, Set.of()));
        assertFalse(Files.exists(output));
        assertTrue(CoremodEvidenceFile.write(output, List.of(evidence), owners, Set.of(target)));
        var lines = Files.readAllLines(output);
        assertEquals("LC-COREMOD-EVIDENCE-1", lines.getFirst());
        var fields = lines.get(1).split("\t");
        assertEquals(10, fields.length);
        assertEquals(sourceOut.toAbsolutePath().normalize().toString(), new String(Base64.getUrlDecoder().decode(fields[0])));
        assertEquals(targetOut.toAbsolutePath().normalize().toString(), new String(Base64.getUrlDecoder().decode(fields[1])));
        assertEquals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(targetOut))), fields[8]);
        assertEquals("output", fields[9]);
        assertThrows(java.io.IOException.class, () -> CoremodEvidenceFile.write(temp.resolve("missing"), List.of(evidence), Map.of(), Set.of(target)));
        var requests = temp.resolve("requests.tsv");
        assertTrue(CoremodEvidenceFile.writeRequests(requests,
                List.of(new StagedMixinRegistrations.Request(source, "mixin/vanilla.json")), owners));
        var requestLines = Files.readAllLines(requests);
        assertEquals("LC-COREMOD-REQUESTS-1", requestLines.getFirst());
        var row = requestLines.get(1).split("\t");
        assertEquals("mixin/vanilla.json", new String(Base64.getUrlDecoder().decode(row[1])));
        assertEquals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(sourceOut))), row[2]);
    }
}
