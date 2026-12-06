package org.kylepitcock.legacyconnector.loader.transform.compat;

import java.io.IOException;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.WeakHashMap;
import org.kylepitcock.legacyconnector.loader.LegacyJar;

/** Keeps an audited optional mixin off when its discarded original plugin would reject it. */
final class SledgehammerMixinAdmission {
    private static final String HASH = "2b6e65e8822b728c37b12123b46955455cf6817c8357ff6b5e0b0b5c37ed1a83";
    private static final String CONFIG = "mixins.sledgehammer.astralsorcery.json";
    private static final String PLUGIN = "io.github.lxgaming.sledgehammer.launch.SledgehammerLoadingPlugin";
    private static final Map<LegacyJar, Boolean> MATCHES = new WeakHashMap<>();
    private static final Map<LegacyJar, Boolean> SUPPRESS = new WeakHashMap<>();
    private static Path configFile;

    private SledgehammerMixinAdmission() {}

    static synchronized void configure(Path gameDir) {
        configFile = gameDir.resolve("config/sledgehammer.conf");
        MATCHES.clear();
        SUPPRESS.clear();
    }

    static boolean admit(LegacyJar jar, String name) {
        return !CONFIG.equals(name) || !matches(jar) || !suppress(jar);
    }

    static void updateDigest(MessageDigest digest, LegacyJar jar) {
        if (matches(jar)) digest.update((suppress(jar) ? "|sledge-astral=suppressed" : "|sledge-astral=unmodified").getBytes(StandardCharsets.UTF_8));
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

    /** Use this exact jar's shaded HOCON parser; unknown or unreadable configuration leaves translation unchanged. */
    private static synchronized boolean suppress(LegacyJar jar) {
        return SUPPRESS.computeIfAbsent(jar, j -> {
            if (configFile == null) return false;
            if (Files.notExists(configFile)) return true; // original default: false
            try (var loader = new URLClassLoader(new java.net.URL[]{j.existing().toUri().toURL()}, ClassLoader.getPlatformClassLoader())) {
                var factory = Class.forName("io.github.lxgaming.sledgehammer.lib.config.ConfigFactory", true, loader);
                var configType = Class.forName("io.github.lxgaming.sledgehammer.lib.config.Config", true, loader);
                Object config;
                try (var reader = Files.newBufferedReader(configFile, StandardCharsets.UTF_8)) {
                    config = factory.getMethod("parseReader", java.io.Reader.class).invoke(null, reader);
                }
                config = configType.getMethod("resolve").invoke(config);
                String key = "mixin.astral-sorcery.data-serializers";
                if (!(Boolean) configType.getMethod("hasPath", String.class).invoke(config, key)) return true;
                return !(Boolean) configType.getMethod("getBoolean", String.class).invoke(config, key);
            } catch (Exception | LinkageError e) {
                return false;
            }
        });
    }
}
