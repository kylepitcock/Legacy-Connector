package org.kylepitcock.legacyconnector.loader.transform;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Classes of the NATIVE 1.21.1 mod jars of the mods folder (libraries a translated 1.20.1 mod runs against: Architectury, Curios, GeckoLib...). The migration
 * tables only know Minecraft and NeoForge; where a rewrite depends on what such a library declares today (the parameter types of a functional interface a
 * mod's lambda implements, or the Minecraft class above a library base class a mod extends), the class is read from its jar here. Only the supertypes and
 * method names and descriptors are kept; nothing is loaded or initialised.
 */
public final class NativeClasses1201 {
    private NativeClasses1201() {}

    /** What a native jar says about one of its classes: direct supertypes (super class first) and declared {@code name + descriptor}. */
    public record Info(List<String> supers, Set<String> methods) {}

    private static volatile List<Path> jars = List.of();
    private static volatile Map<String, Path> index;
    private static final Map<String, Info> CLASSES = new ConcurrentHashMap<>();

    /** The native mod jars of the mods folder (set once per launch by the locator, before any jar is translated). */
    public static void setJars(List<Path> nativeJars) {
        synchronized (NativeClasses1201.class) {
            jars = List.copyOf(nativeJars);
            index = null;
            CLASSES.clear();
        }
    }

    /** Names and sizes of the jars: part of the translation cache key, because a rewrite can depend on a library class. */
    public static String fingerprint() {
        List<String> out = new ArrayList<>();
        for (Path jar : jars) {
            try {
                out.add(jar.getFileName() + ":" + Files.size(jar));
            } catch (IOException e) {
                out.add(String.valueOf(jar.getFileName()));
            }
        }
        Collections.sort(out);
        return String.join(",", out);
    }

    private static Map<String, Path> index() {
        Map<String, Path> i = index;
        if (i != null) return i;
        synchronized (NativeClasses1201.class) {
            if (index != null) return index;
            Map<String, Path> map = new HashMap<>();
            for (Path jar : jars) {
                try (ZipFile zip = new ZipFile(jar.toFile())) {
                    for (var en = zip.entries(); en.hasMoreElements(); ) {
                        String n = en.nextElement().getName();
                        if (n.endsWith(".class") && !n.startsWith("META-INF/")) map.putIfAbsent(n.substring(0, n.length() - 6), jar);
                    }
                } catch (IOException | RuntimeException ignored) {
                    // an unreadable jar is FML's to report
                }
            }
            return index = map;
        }
    }

    /** The class as its native jar declares it, or null when no native jar of the set holds it. */
    public static Info info(String internalName) {
        Info known = CLASSES.get(internalName);
        if (known != null) return known;
        if (jars.isEmpty()) return null;
        Path jar = index().get(internalName);
        if (jar == null) return null;
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            ZipEntry e = zip.getEntry(internalName + ".class");
            if (e == null) return null;
            List<String> supers = new ArrayList<>(3);
            Set<String> methods = new HashSet<>();
            try (InputStream in = zip.getInputStream(e)) {
                new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                    @Override
                    public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                        if (superName != null) supers.add(superName);
                        if (interfaces != null) Collections.addAll(supers, interfaces);
                    }

                    @Override
                    public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                        methods.add(name + descriptor);
                        return null;
                    }
                }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            }
            Info info = new Info(List.copyOf(supers), Set.copyOf(methods));
            CLASSES.put(internalName, info);
            return info;
        } catch (IOException | RuntimeException ignored) {
            return null;
        }
    }

    /** {@code name + descriptor} of the methods the class declares, or null when no native jar of the set holds it. */
    public static Set<String> methods(String internalName) {
        Info i = info(internalName);
        return i == null ? null : i.methods();
    }
}
