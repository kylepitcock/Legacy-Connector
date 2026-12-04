package org.kylepitcock.legacyconnector.compat.thaumcraft;
import static org.junit.jupiter.api.Assertions.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import org.junit.jupiter.api.Test;
class ThaumcraftFixCoreEvidenceTest {
    private static String enc(String s) { return Base64.getUrlEncoder().withoutPadding().encodeToString(s.getBytes(StandardCharsets.UTF_8)); }
    private static String sha(Path p) throws Exception { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(p))); }
    private static String row(Path owner, Path target, String type, String status, String oh, String th) {
        return String.join("\t", enc(owner.toAbsolutePath().normalize().toString()), enc(target.toAbsolutePath().normalize().toString()),
                enc("thecodex6824.thaumcraftfix.core.TransformerExecutor"), enc(type), "a".repeat(64), "b".repeat(64), status, oh, th, "b".repeat(64));
    }
    @Test void provesBothClassesForExactCurrentJarsAndFailsClosed() throws Exception {
        Path dir=Files.createTempDirectory("core-evidence-test");
        Path owner=dir.resolve("owner.jar"),target=dir.resolve("target.jar"),proof=dir.resolve("proof.tsv");
        try {
            Files.writeString(owner,"owner"); Files.writeString(target,"target");
            String aura=row(owner,target,"thaumcraft.common.world.aura.AuraHandler","CHANGED",sha(owner),sha(target));
            String gen=row(owner,target,"thaumcraft.common.world.ThaumcraftWorldGenerator","CHANGED",sha(owner),sha(target));
            Files.writeString(proof,"LC-COREMOD-EVIDENCE-1\n"+aura+"\n"+gen+"\n");
            assertTrue(ThaumcraftFixCoreEvidence.verify(proof,owner,target));
            Files.writeString(proof,"LC-COREMOD-EVIDENCE-1\n"+aura+"\n");
            assertFalse(ThaumcraftFixCoreEvidence.verify(proof,owner,target));
            Files.writeString(proof,"LC-COREMOD-EVIDENCE-1\n"+aura+"\n"+gen+"\n"+aura+"\n");
            assertFalse(ThaumcraftFixCoreEvidence.verify(proof,owner,target));
            Files.writeString(proof,"LC-COREMOD-EVIDENCE-1\n"+aura+"\n"+gen.replace("CHANGED","FAILED")+"\n");
            assertFalse(ThaumcraftFixCoreEvidence.verify(proof,owner,target));
            String overwritten = gen.substring(0, gen.length() - 64) + "c".repeat(64);
            Files.writeString(proof,"LC-COREMOD-EVIDENCE-1\n"+aura+"\n"+overwritten+"\n");
            assertFalse(ThaumcraftFixCoreEvidence.verify(proof,owner,target));
            Files.writeString(proof,"LC-COREMOD-EVIDENCE-1\n"+aura+"\n"+gen+"\n");
            Files.writeString(target,"changed target");
            assertFalse(ThaumcraftFixCoreEvidence.verify(proof,owner,target));
        } finally { Files.deleteIfExists(proof);Files.deleteIfExists(target);Files.deleteIfExists(owner);Files.deleteIfExists(dir); }
    }
}
