package org.kylepitcock.legacyconnector.compat.mods.railcraft;

import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.cert.Certificate;
import java.util.HexFormat;
import java.util.jar.JarFile;
import java.util.jar.JarInputStream;
import org.kylepitcock.legacyconnector.core.LegacyMods;

/** Supplies the original distribution's certificates only to Railcraft's emblem check.
 * This does not claim that translated code is signed or change any protection domain. */
public final class OriginalCertificate {
    private static final String MAIN = "mods.railcraft.common.core.Railcraft";
    private static final String ENTRY = "mods/railcraft/common/core/Railcraft.class";
    private OriginalCertificate() {}

    public static Certificate[] certificates(Class<?> type) {
        if (type == null || !MAIN.equals(type.getName())) return null;
        var domain = type.getProtectionDomain();
        if (domain != null && domain.getCodeSource() != null && domain.getCodeSource().getCertificates() != null)
            return domain.getCodeSource().getCertificates();
        try {
            for (var mod : LegacyMods.all()) {
                if (!"1.12.2".equals(mod.version) || !"railcraft".equals(mod.legacyId) || mod.mainClass != type) continue;
                byte[] original = Files.readAllBytes(mod.originalFile());
                String actual = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(original));
                try (JarFile translated = new JarFile(mod.sourceFile().toFile(), false)) {
                    var provenance = translated.getJarEntry("META-INF/legacyconnector/provenance.json");
                    if (provenance == null) return null;
                    try (var in = new InputStreamReader(translated.getInputStream(provenance), StandardCharsets.UTF_8)) {
                        if (!actual.equalsIgnoreCase(JsonParser.parseReader(in).getAsJsonObject().get("originalSha256").getAsString())) return null;
                    }
                }
                // Verify and hash the same immutable byte snapshot, preventing the source changing between the checks.
                try (var jar = new JarInputStream(new ByteArrayInputStream(original), true)) {
                    for (var entry = jar.getNextJarEntry(); entry != null; entry = jar.getNextJarEntry()) {
                        if (!ENTRY.equals(entry.getName())) continue;
                        jar.transferTo(java.io.OutputStream.nullOutputStream());
                        return entry.getCertificates();
                    }
                }
                return null;
            }
        } catch (Exception | LinkageError ignored) {
            // Preserve the original mod's failure path when the provenance or signature cannot be verified.
        }
        return null;
    }
}
