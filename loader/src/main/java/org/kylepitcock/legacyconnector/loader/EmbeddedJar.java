package org.kylepitcock.legacyconnector.loader;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * A jar the loader carries as plain entries instead of as a nested jar file: the entries live under {@code <base>/}, and
 * {@code <base>.index} holds a content hash followed by the entry names. Written at build time by {@code gradle/embed-jar.gradle};
 * this class puts the jar back together.
 */
public final class EmbeddedJar {
    private final String base;
    private final byte[] sha256;
    private final List<String> entries;

    private EmbeddedJar(String base, byte[] sha256, List<String> entries) {
        this.base = base;
        this.sha256 = sha256;
        this.entries = entries;
    }

    /** @param base absolute resource path without a trailing slash; null when this build does not carry it */
    public static EmbeddedJar find(String base) throws IOException {
        try (InputStream in = EmbeddedJar.class.getResourceAsStream(base + ".index")) {
            if (in == null) return null;
            List<String> lines = new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().filter(l -> !l.isEmpty()).toList();
            return new EmbeddedJar(base, HexFormat.of().parseHex(lines.get(0)), lines.subList(1, lines.size()));
        }
    }

    /** Hash of the entry names and contents; changes whenever the jar does. */
    public byte[] sha256() {
        return sha256.clone();
    }

    public byte[] bytes() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        write(out);
        return out.toByteArray();
    }

    /** Writes the jar to {@code target}, replacing it atomically: an interrupted launch leaves no half-written jar behind. */
    public void extract(Path target) throws IOException {
        Path tmp = Files.createTempFile(target.toAbsolutePath().getParent(), target.getFileName().toString(), ".tmp");
        try {
            try (OutputStream out = Files.newOutputStream(tmp)) {
                write(out);
            }
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    private void write(OutputStream out) throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            for (String name : entries) {
                ZipEntry entry = new ZipEntry(name);
                entry.setTime(0);
                zip.putNextEntry(entry);
                if (!name.endsWith("/")) {
                    try (InputStream in = EmbeddedJar.class.getResourceAsStream(base + "/" + name)) {
                        if (in == null) throw new IOException("missing embedded file " + base + "/" + name);
                        in.transferTo(zip);
                    }
                }
                zip.closeEntry();
            }
        }
    }
}
