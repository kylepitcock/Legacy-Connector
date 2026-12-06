package org.kylepitcock.legacyconnector.compat.thaumcraft;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Base64;
import org.junit.jupiter.api.Test;
class ThaumcraftFixRequestsEvidenceTest {
    private static String enc(String s) { return Base64.getUrlEncoder().withoutPadding().encodeToString(s.getBytes(StandardCharsets.UTF_8)); }
    @Test void onlyExactCompleteOwnerBoundCallbackSetQualifies() throws Exception {
        Path dir=Files.createTempDirectory("requests-evidence-test"),owner=dir.resolve("owner.jar"),proof=dir.resolve("proof.tsv");
        try {
            Files.writeString(owner,"owner");
            String hash=ThaumcraftFixCoreEvidence.hash(owner);
            StringBuilder rows=new StringBuilder("LC-COREMOD-REQUESTS-1\n");
            for(String name:ThaumcraftFixMixinEvidence.ORIGINAL_CONFIGS) rows.append(enc(owner.toAbsolutePath().normalize().toString())).append('\t').append(enc(name)).append('\t').append(hash).append('\n');
            Files.writeString(proof,rows);
            assertTrue(ThaumcraftFixRequestsEvidence.verify(proof,owner));
            Files.writeString(proof,rows.toString()+enc(owner.toAbsolutePath().normalize().toString())+"\t"+enc("mixin/aura.json")+"\t"+hash+"\n");
            assertFalse(ThaumcraftFixRequestsEvidence.verify(proof,owner));
            Files.writeString(proof,rows);
            Files.writeString(owner,"changed");
            assertFalse(ThaumcraftFixRequestsEvidence.verify(proof,owner));
        } finally { Files.deleteIfExists(proof);Files.deleteIfExists(owner);Files.deleteIfExists(dir); }
    }
}
