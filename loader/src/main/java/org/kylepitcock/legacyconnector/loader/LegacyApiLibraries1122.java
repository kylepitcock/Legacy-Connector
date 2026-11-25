package org.kylepitcock.legacyconnector.loader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Loads classes from user-supplied 1.12.2 API jars without running the old mod alongside its native replacement. */
final class LegacyApiLibraries1122 {
    private static final Logger LOG = LoggerFactory.getLogger("Legacy Connector");

    static List<SideBySide.Unit> discover(Path modsDir, Path workDir, Set<String> modern, List<LegacyJar> jars) throws IOException {
        Path dir = modsDir.resolve("1.12.2/api");
        if (!Files.isDirectory(dir)) return List.of();
        Files.createDirectories(workDir);
        List<SideBySide.Unit> units = new ArrayList<>();
        try (var paths = Files.list(dir)) {
            for (Path path : paths.filter(p -> p.getFileName().toString().endsWith(".jar")).sorted().toList()) {
                try {
                    add(path, workDir, modern, jars, units);
                } catch (IOException | RuntimeException e) {
                    LOG.warn("Legacy Connector: skipping API library {}: {}", path, e.toString());
                }
            }
        }
        return units;
    }

    private static void add(Path path, Path workDir, Set<String> modern, List<LegacyJar> jars, List<SideBySide.Unit> units) throws IOException {
        LegacyJar source = LegacyJarInspector.inspect(path);
        if (source == null || source.version != LegacyVersion.V1_12_2 || !source.hasMods()) {
            LOG.warn("Legacy Connector: {} is not a Forge 1.12.2 mod with an identifiable API package", path);
            return;
        }
        String id = source.mods.getFirst().modernId();
        String nativeId = LibraryBridges.alias(id);
        boolean duplicate = units.stream().anyMatch(u -> u.modId().equals(id))
                || jars.stream().anyMatch(j -> j.version == source.version && j.mods.stream().anyMatch(m -> m.modernId().equals(id)));
        if (!modern.contains(nativeId) || duplicate) {
            LOG.warn("Legacy Connector: skipping {} API: native {} present={}, legacy copy present={}", id, nativeId, modern.contains(nativeId), duplicate);
            return;
        }
        Set<String> roots = new TreeSet<>();
        for (var mod : source.mods) {
            int split = mod.mainClass.lastIndexOf('/');
            if (split <= 0) throw new IOException("main class has no package: " + mod.mainClass);
            roots.add(mod.mainClass.substring(0, split));
        }
        // Forge APIs are often published in packages beside (not beneath) the @Mod entrypoint package.
        // Those classes still belong to the declared API library and callers need the same side-by-side
        // relocation as classes under the mod's main package.
        for (String[] api : source.apis) {
            if (api.length > 3 && api[3] != null && !api[3].isBlank()) {
                roots.add(api[3].replace('.', '/'));
            }
        }
        if (units.stream().flatMap(u -> u.roots().stream()).anyMatch(a -> roots.stream().anyMatch(b -> a.equals(b) || a.startsWith(b + "/") || b.startsWith(a + "/")))) {
            throw new IOException("overlapping API package roots " + roots);
        }
        Path jarPath = workDir.resolve(id + "-legacy-api.jar");
        Path tmp = Files.createTempFile(workDir, id + "-api-", ".tmp");
        try {
            try (ZipFile zip = new ZipFile(path.toFile()); ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(tmp))) {
                for (var entry : zip.stream().filter(e -> e.getName().endsWith(".class")).toList()) {
                    String name = entry.getName();
                    if (roots.stream().noneMatch(root -> name.startsWith(root + "/"))) continue;
                    ZipEntry target = new ZipEntry(name);
                    target.setTime(0L);
                    out.putNextEntry(target);
                    try (var in = zip.getInputStream(entry)) {
                        out.write(removeEntrypoints(in.readAllBytes(), nativeId));
                    }
                    out.closeEntry();
                }
            }
            if (!Files.exists(jarPath) || Files.mismatch(tmp, jarPath) != -1) {
                Files.move(tmp, jarPath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
        LegacyJar api = new LegacyJar(jarPath);
        api.version = source.version;
        api.versionEvidence = "original API classes for native " + nativeId;
        jars.add(api);
        units.add(new SideBySide.Unit(source.version, id, id, roots, api.versionEvidence));
        LOG.info("Legacy Connector: isolated {} API packages {} for native {}", id, roots, nativeId);
    }

    private static byte[] removeEntrypoints(byte[] bytes, String nativeId) {
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(reader, 0);
        var node = new org.objectweb.asm.tree.ClassNode();
        reader.accept(new ClassVisitor(Opcodes.ASM9, node) {
            @Override
            public AnnotationVisitor visitAnnotation(String descriptor, boolean visible) {
                if (descriptor.equals("Lnet/minecraftforge/fml/common/Mod;")
                        || descriptor.equals("Lnet/minecraftforge/fml/common/Mod$EventBusSubscriber;")
                        || descriptor.equals("Lnet/minecraftforge/common/config/Config;")) return null;
                return super.visitAnnotation(descriptor, visible);
            }
        }, 0);
        org.kylepitcock.legacyconnector.loader.transform.compat.TinkersApiBootstrap1122.isolate(nativeId, node);
        node.accept(writer);
        return writer.toByteArray();
    }
}
