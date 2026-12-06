package org.kylepitcock.legacyconnector.loader.transform.compat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayDeque;
import java.util.HexFormat;
import java.util.Map;
import java.util.WeakHashMap;
import org.kylepitcock.legacyconnector.loader.LegacyJar;

/** A bounded exception until legacy early mixin loaders can select their own configs. */
public final class MixinAdmissionPolicy {
    private static final String HASH = "5cd0734ef965b021dcf92b708802e8b5ef61407867eb0d8d20b6bcfe50836314";
    private static final String PLUGIN = "github.kasuminova.stellarcore.mixin.StellarCoreEarlyMixinLoader";
    private static final String CONFIG = "mixins.stellar_core_forge_asmdatatable.json";
    private static final Map<LegacyJar, Boolean> MATCHES = new WeakHashMap<>();
    // The audited original initializes this option to false. An unreadable or ambiguous config fails closed.
    private static volatile boolean enabled;

    private MixinAdmissionPolicy() {}

    /** Snapshot once per discovery, so the cache key and translated config cannot disagree. */
    public static synchronized void configure(Path gameDir) {
        enabled = readEnabled(gameDir.resolve("config/stellar_core.cfg"));
        SledgehammerMixinAdmission.configure(gameDir);
        MATCHES.clear();
    }

    public static boolean admit(LegacyJar jar, String name) {
        return (!CONFIG.equals(name) || !matches(jar) || enabled) && SledgehammerMixinAdmission.admit(jar, name);
    }

    public static void updateDigest(MessageDigest digest, LegacyJar jar) {
        if (matches(jar)) digest.update((enabled ? "|stellar-asmdata=true" : "|stellar-asmdata=false").getBytes(StandardCharsets.UTF_8));
        SledgehammerMixinAdmission.updateDigest(digest, jar);
    }

    private static synchronized boolean matches(LegacyJar jar) {
        if (!PLUGIN.equals(jar.coreModClass)) return false;
        return MATCHES.computeIfAbsent(jar, j -> {
            try {
                MessageDigest md = MessageDigest.getInstance("SHA-256");
                try (var in = Files.newInputStream(j.existing())) {
                    byte[] buf = new byte[16384];
                    for (int n; (n = in.read(buf)) != -1;) md.update(buf, 0, n);
                }
                return HASH.equals(HexFormat.of().formatHex(md.digest()));
            } catch (IOException | NoSuchAlgorithmException e) {
                return false;
            }
        });
    }

    private static boolean readEnabled(Path file) {
        try {
            var stack = new ArrayDeque<String>();
            Boolean found = null;
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                String s = line.trim();
                if (s.isEmpty() || s.startsWith("#")) continue;
                if (s.endsWith("{")) {
                    stack.addLast(s.substring(0, s.length() - 1).trim());
                } else if (s.equals("}")) {
                    if (stack.isEmpty()) return false;
                    stack.removeLast();
                } else if (s.startsWith("B:ASMDataTableCPUUsageImprovements=")
                        && String.join(".", stack).equals("general.performance.forge")) {
                    String value = s.substring(s.indexOf('=') + 1).trim();
                    if (found != null || !(value.equals("true") || value.equals("false"))) return false;
                    found = Boolean.valueOf(value);
                }
            }
            return stack.isEmpty() && Boolean.TRUE.equals(found);
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }
}
