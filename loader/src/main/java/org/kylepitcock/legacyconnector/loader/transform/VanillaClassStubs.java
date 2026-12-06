package org.kylepitcock.legacyconnector.loader.transform;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;

/**
 * Declaration-only stand-ins for Minecraft's own classes, served by the coremod {@code LaunchClassLoader.getClassBytes}. The real LaunchWrapper loader
 * had Minecraft's bytes, and plugins walk a mod class's superclass chain through them (OpenComputers: "is this class a TileEntity?", else its component
 * logic is not injected into the NuclearCraft / ExtraCells tiles). The stand-in carries the class's real name, access, superclass and interfaces from the
 * packaged legacy hierarchy table ({@code legacy/<version>/hierarchy.txt}: {@code name super interfaces access}); no members. It is never defined as a class.
 */
final class VanillaClassStubs {
    private VanillaClassStubs() {}

    private record Entry(String superName, String[] interfaces, int access) {}

    /** The stub provider for a dotted class name of the given legacy Minecraft version (null for a name the table does not know). */
    static Function<String, byte[]> forVersion(String version) {
        Map<String, Entry> table = new HashMap<>();
        try (InputStream in = VanillaClassStubs.class.getResourceAsStream("/legacyconnector/legacy/" + version + "/hierarchy.txt")) {
            if (in != null) {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                    for (String line; (line = reader.readLine()) != null;) {
                        String[] p = line.split(" ");
                        if (p.length < 4 || !p[0].startsWith("net/minecraft/")) continue;
                        try {
                            table.put(p[0], new Entry(p[1].equals("-") ? "java/lang/Object" : p[1], p[2].equals("-") ? new String[0] : p[2].split(","),
                                    Integer.parseInt(p[3])));
                        } catch (NumberFormatException ignored) {
                            // a malformed row is skipped
                        }
                    }
                }
            }
        } catch (IOException e) {
            table.clear();
        }
        return dotted -> {
            Entry e = table.get(dotted.replace('.', '/'));
            if (e == null) return null;
            ClassWriter w = new ClassWriter(0);
            w.visit(Opcodes.V1_8, e.access() & ~Opcodes.ACC_SYNTHETIC, dotted.replace('.', '/'), null, e.superName(), e.interfaces());
            w.visitEnd();
            return w.toByteArray();
        };
    }
}
