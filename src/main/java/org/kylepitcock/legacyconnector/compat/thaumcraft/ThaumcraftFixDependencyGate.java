package org.kylepitcock.legacyconnector.compat.thaumcraft;

import java.nio.file.Path;
import java.util.List;
import org.kylepitcock.legacyconnector.core.LegacyModRecord;
import org.kylepitcock.legacyconnector.core.LegacyMods;
import org.kylepitcock.legacyconnector.core.flags.Flags;
import org.kylepitcock.legacyconnector.v1_12_2.LegacyModContainer1122;
import org.slf4j.LoggerFactory;

/** Scoped alternative to the mod's provider check; never creates or reports a provider container. */
public final class ThaumcraftFixDependencyGate {
    private static final String ORIGINAL_SHA256 = "14372384835f03ebe7148ad77b534ffa28b71c897f6b9331f762c7d027f53676";
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("LegacyConnector/ThaumcraftFix");
    private ThaumcraftFixDependencyGate() {}

    private static boolean reject(String reason) {
        LOG.warn("Cannot use the scoped ThaumcraftFix host: {}; the mod's original provider check remains in force", reason);
        return false;
    }

    /** The caller's original dependency check runs when any evidence is absent or ambiguous. */
    public static boolean ready(Object instance) {
        try {
            if (!(LegacyModContainer1122.active() instanceof LegacyModContainer1122 active)) return reject("no active legacy owner");
            LegacyModRecord owner = active.record();
            if (owner.instance != instance || !"thaumcraftfix".equals(owner.legacyId)
                    || !"1.12.2".equals(owner.version) || !"1.12.2-1.1.11".equals(owner.modVersion())
                    || !ORIGINAL_SHA256.equals(ThaumcraftFixCoreEvidence.hash(owner.originalFile()))) return reject("mod identity or original jar does not match");
            List<LegacyModRecord> targets = LegacyMods.all().stream()
                    .filter(mod -> "thaumcraft".equals(mod.legacyId) && "1.12.2".equals(mod.version)).toList();
            if (targets.size() != 1) return reject("the Thaumcraft target is missing or ambiguous");
            String proof = Flags.COREMOD_TRANSFORM_EVIDENCE.get("");
            if (proof.isBlank() || "unset".equals(proof)) return reject("this run has no cold-translation transformer evidence");
            Path ownerFile = owner.sourceFile().toAbsolutePath().normalize();
            if (!ThaumcraftFixCoreEvidence.verify(Path.of(proof), ownerFile, targets.getFirst().sourceFile()))
                return reject("the original core transformer evidence is incomplete or does not match the loaded jars");
            String requestProof = Flags.COREMOD_MIXIN_REQUESTS.get("");
            if (requestProof.isBlank() || "unset".equals(requestProof)
                    || !ThaumcraftFixRequestsEvidence.verify(Path.of(requestProof), ownerFile))
                return reject("the original early and late mixin requests were not verified in this run");
            String jarKey = owner.originalFile().getFileName().toString().replaceAll("(?i)\\.jar$", "")
                    .replaceAll("[^A-Za-z0-9_-]", "_");
            var requested = new java.util.HashMap<String, String>();
            for (String original : ThaumcraftFixMixinEvidence.ORIGINAL_CONFIGS)
                requested.put(original, "legacyconnector.legacy." + jarKey + "." + original);
            boolean prepared = ThaumcraftFixMixinEvidence.prepared(requested, owner.container.getModInfo().getModId(), owner.originalFile());
            if (!prepared) return reject("the original mixin requests or active-side preparation could not be verified");
            Class<?> callbackHost = Class.forName("org.kylepitcock.legacyconnector.loader.transform.compat.ThaumcraftFixCoreEvidence",
                    false, Thread.currentThread().getContextClassLoader());
            Object notified = callbackHost.getMethod("notifyOnce", String.class).invoke(null, ownerFile.toString());
            if (!Boolean.TRUE.equals(notified)) return reject("the original late mixin notification is unavailable or failed");
            LOG.info("Accepted original ThaumcraftFix preInit after its core transformers and 14 native mixin configurations were prepared; injector application remains unverified");
            return true;
        } catch (Exception | LinkageError failure) {
            return reject("verification failed: " + failure);
        }
    }
}
