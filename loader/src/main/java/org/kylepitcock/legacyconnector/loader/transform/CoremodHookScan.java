package org.kylepitcock.legacyconnector.loader.transform;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.kylepitcock.legacyconnector.loader.mapping.NotchNames;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The hooks the coremods of a mod set put into the own classes of their Minecraft version (1.7.10; 1.6.4, 1.5.2 and 1.4.7 the same way). Those classes do not exist at run time, so the transformers are shown the
 * original ones (that version's client jar, {@link VanillaJar}) once, when the mod set is translated: first under the obfuscated name, as LaunchWrapper did
 * before FML's deobfuscation, and when a transformer leaves that alone, in SRG names; a transformer whose plugin sorts after the deobfuscation is shown the SRG form only. What they add is
 * read off by {@link CoremodHookDiscovery} and written to a list the run time replays on the modern game ({@code CoremodSites}).
 *
 * <p>Known limit: Forge's full patches are not applied first, so a transformer that looks for most Forge-added instructions finds nothing. A small 1.12.2
 * overlay supplies selected Forge methods for post-deobfuscation scanning; it is not a full Forge-patched class set.
 */
public final class CoremodHookScan {
    private static final Logger LOG = LoggerFactory.getLogger("Legacy Connector");

    private CoremodHookScan() {}

    /** One transformed class: which transformer, the class (SRG name), the form it was shown in, before and after (both in SRG names). */
    public record Change(String transformer, String className, boolean obfuscated, ClassNode before, ClassNode after) {}

    /** Every change the transformers make to the classes of {@code vanillaJar}. */
    public static List<Change> changes(LegacyCoreModTransformers transformers, Path vanillaJar, String mc) throws IOException {
        NotchNames notch = NotchNames.get(mc);
        Map<String, byte[]> vanilla = new TreeMap<>();
        Map<String, String[]> supers = new HashMap<>();
        try (ZipFile zip = new ZipFile(vanillaJar.toFile())) {
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry e = entries.nextElement();
                if (!e.getName().endsWith(".class")) continue;
                String name = e.getName().substring(0, e.getName().length() - 6);
                if (name.contains("/") && !name.startsWith("net/minecraft/")) continue;
                try (InputStream in = zip.getInputStream(e)) {
                    byte[] bytes = in.readAllBytes();
                    vanilla.put(name, bytes);
                    ClassReader r = new ClassReader(bytes);
                    String[] ifaces = r.getInterfaces();
                    String[] sup = new String[ifaces.length + 1];
                    sup[0] = r.getSuperName();
                    System.arraycopy(ifaces, 0, sup, 1, ifaces.length);
                    supers.put(name, sup);
                }
            }
        }
        Remapper srg = new Remapper() {
            @Override
            public String map(String name) {
                String mcp = notch.mcpClass(name);
                return mcp != null ? mcp : name;
            }

            @Override
            public String mapFieldName(String owner, String name, String desc) {
                String s = notch.field(owner, name, supers);
                return s != null ? s : name;
            }

            @Override
            public String mapMethodName(String owner, String name, String desc) {
                String s = notch.method(owner, name, desc, supers);
                return s != null ? s : name;
            }
        };
        List<Change> out = new ArrayList<>();
        for (var e : vanilla.entrySet()) {
            String obf = e.getKey();
            String deobf = srg.map(obf);
            byte[] original = e.getValue();
            byte[] originalSrg = remap(original, srg);
            Map<String, Boolean> seen = new HashMap<>();
            transformers.applyToVanilla(obf.replace('/', '.'), deobf.replace('/', '.'), original, false, mc, (name, result) -> {
                seen.put(name, true);
                out.add(new Change(name, deobf, true, node(originalSrg), node(remap(result, srg))));
            });
            transformers.applyToVanilla(deobf.replace('/', '.'), deobf.replace('/', '.'), originalSrg, false, mc, (name, result) -> {
                if (seen.put(name, true) == null) out.add(new Change(name, deobf, false, node(originalSrg), node(result)));
            });
            // a plugin without a sorting index whose transformer still expects the deobfuscated class under its obfuscated name
            if (!obf.equals(deobf)) transformers.applyToVanilla(obf.replace('/', '.'), deobf.replace('/', '.'), originalSrg, false, mc, (name, result) -> {
                if (seen.put(name, true) == null) out.add(new Change(name, deobf, false, node(originalSrg), node(result)));
            });
            // sorted after the deobfuscation: once, the class in SRG names under the name it has in the jar (some run only once per class)
            byte[] forgeSrg = Forge1122ScanOverlay.apply(mc, deobf, originalSrg);
            transformers.applyToVanilla(obf.replace('/', '.'), deobf.replace('/', '.'), forgeSrg, true, mc, (name, result) -> {
                out.add(new Change(name, deobf, false, node(forgeSrg), node(result)));
            });
        }
        return out;
    }

    /** The hooks of every change, each once. */
    public static List<CoremodHookDiscovery.Hook> hooks(List<Change> changes) {
        Map<String, CoremodHookDiscovery.Hook> out = new LinkedHashMap<>();
        for (Change c : changes) {
            try {
                for (CoremodHookDiscovery.Hook h : CoremodHookDiscovery.hooks(c.before(), c.after())) out.putIfAbsent(h.toString(), h);
            } catch (RuntimeException e) {
                LOG.debug("Legacy Connector: the changes of {} to {} could not be read", c.transformer(), c.className(), e);
            }
        }
        return new ArrayList<>(out.values());
    }

    /**
     * Scans and writes the hook list ({@code site TAB owner TAB name TAB descriptor} per line); an empty list removes the file. Never throws: without the list
     * the mods load as before, without their hooks in Minecraft's classes.
     */
    public static void write(LegacyCoreModTransformers transformers, Path vanillaJar, Path file, String mc) {
        try {
            long start = System.nanoTime();
            List<Change> changes = changes(transformers, vanillaJar, mc);
            List<CoremodHookDiscovery.Hook> hooks = hooks(changes);
            CoremodAdditionMixins.record(mc, changes);
            writeStructure(changes, file.resolveSibling(file.getFileName().toString().replace("coremod-hooks-", "coremod-structure-")), mc);
            if (hooks.isEmpty()) {
                Files.deleteIfExists(file);
                return;
            }
            StringBuilder text = new StringBuilder();
            for (CoremodHookDiscovery.Hook h : hooks) {
                // pre-1.7 lists name 1.7.10's classes: the run time's places (CoremodSites) are keyed by those (PreSeventeenKeys)
                text.append(PreSeventeenKeys.toSeventeen(mc, h.site())).append('\t').append(h.owner()).append('\t').append(h.name()).append('\t')
                        .append(PreSeventeenKeys.toSeventeen(mc, h.desc())).append('\t').append(h.combineOp()).append('\n');
            }
            Files.createDirectories(file.getParent());
            Files.writeString(file, text, StandardCharsets.UTF_8);
            LOG.info("Legacy Connector: legacy coremods put {} hook call(s) into {} of Minecraft {}'s classes ({} ms); the run time replays the ones it has a place for",
                    hooks.size(), changes.stream().map(Change::className).distinct().count(), mc, (System.nanoTime() - start) / 1_000_000);
        } catch (IOException | RuntimeException | LinkageError e) {
            LOG.warn("Legacy Connector: the hooks legacy coremods put into Minecraft's classes could not be listed: {}", e.toString());
            LOG.debug("Legacy Connector: coremod hook scan failure", e);
        }
    }

    /** The structural additions of every change, each once ({@code kind TAB class TAB name TAB desc TAB access} per line); an empty list removes the file. */
    static void writeStructure(List<Change> changes, Path file, String mc) throws IOException {
        Map<String, CoremodHookDiscovery.Addition> out = new LinkedHashMap<>();
        for (Change c : changes) {
            try {
                for (CoremodHookDiscovery.Addition a : CoremodHookDiscovery.additions(c.before(), c.after())) out.putIfAbsent(a.toString(), a);
            } catch (RuntimeException e) {
                LOG.debug("Legacy Connector: the additions of {} to {} could not be read", c.transformer(), c.className(), e);
            }
        }
        if (out.isEmpty()) {
            Files.deleteIfExists(file);
            return;
        }
        StringBuilder text = new StringBuilder();
        for (CoremodHookDiscovery.Addition a : out.values()) text.append(a).append('\n');
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
        LOG.info("Legacy Connector: legacy coremods added {} interface(s), field(s) and method(s) to {} of Minecraft {}'s classes (listed in {}; interfaces of mod jars and their accessors are applied as mixins)",
                out.size(), out.values().stream().map(CoremodHookDiscovery.Addition::className).distinct().count(), mc, file.getFileName());
    }

    private static byte[] remap(byte[] bytes, Remapper remapper) {
        ClassWriter writer = new ClassWriter(0);
        new ClassReader(bytes).accept(new ClassRemapper(writer, remapper), 0);
        return writer.toByteArray();
    }

    private static ClassNode node(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return node;
    }
}
