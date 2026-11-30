package legacyconnector.v1_12_2.net.minecraftforge.fml.common.discovery;

import org.kylepitcock.legacyconnector.core.flags.Flags;
import java.io.File;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.neoforged.fml.ModList;

/**
 * FML's annotation index over all mods, built from NeoForge's scan data. Legacy annotation names are accepted both
 * as written by the mod ("cpw.mods.fml.common.Mod$Instance") and as relocated into the shim.
 */
public class ASMDataTable {
    private static ASMDataTable instance;
    private final Map<String, Set<ASMData>> byAnnotation = new HashMap<>();
    private final Map<String, Set<ModCandidate>> byPackage = new HashMap<>();

    public static synchronized ASMDataTable mcc$get() {
        if (instance == null) instance = new ASMDataTable(true);
        return instance;
    }

    public ASMDataTable() {
    }

    private ASMDataTable(boolean scan) {
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (var scanData : ModList.get().getAllScanData()) {
            File file = null;
            try {
                if (!scanData.getIModInfoData().isEmpty()) file = scanData.getIModInfoData().get(0).getFile().getFilePath().toFile();
            } catch (RuntimeException ignored) {
                // file system without java.io.File paths
            }
            ModCandidate candidate = new ModCandidate(file);
            for (var c : scanData.getClasses()) candidate.mcc$addClass(c.clazz().getInternalName());
            for (String pkg : candidate.getContainedPackages()) byPackage.computeIfAbsent(pkg, k -> new LinkedHashSet<>()).add(candidate);
            // NeoForge's scan lists the annotations nested in a repeatable container ({@code @A({@code @B(1)}, {@code @B(2)})}) as entries of their own; FML's did not
            java.util.Set<String> nested = new java.util.HashSet<>();
            for (var a : scanData.getAnnotations()) {
                if (a.annotationData().get("value") instanceof java.util.List<?> list) {
                    for (Object element : list) {
                        if (element instanceof Map<?, ?>) nested.add(a.clazz().getClassName() + "|" + a.memberName() + "|" + element);
                    }
                }
            }
            for (var a : scanData.getAnnotations()) {
                if (nested.contains(a.clazz().getClassName() + "|" + a.memberName() + "|" + a.annotationData())) continue;
                String annotation = a.annotationType().getClassName();
                String className = a.clazz().getClassName();
                if (Flags.DEBUG_ASM.get() != null && className.contains(Flags.DEBUG_ASM.get())) {
                    org.slf4j.LoggerFactory.getLogger("LegacyConnector/Asm").info("{} on {} member {}: {}", annotation, className, a.memberName(), a.annotationData());
                }
                // the same class can be in two scan results (a translated jar and its split companion): one entry per class and member
                if (!seen.add(annotation + "|" + className + "|" + a.memberName())) continue;
                ASMData data = new ASMData(candidate, annotation, className, a.memberName(), convert(a.annotationData()));
                byAnnotation.computeIfAbsent(annotation, k -> new LinkedHashSet<>()).add(data);
            }
        }
        scanLibraryJars(seen);
    }

    /**
     * FML scanned every jar of the mods folder, also those without a mod of their own: an addon jar (Animania's farm/extra/pets) is only
     * found through the base mod's {@code ASMDataTable.getAll(annotation)}. The game's scan data holds the mods only, so the translated
     * 1.12.2 jars that were made game libraries (no {@code @Mod}) are read here.
     */
    private void scanLibraryJars(java.util.Set<String> seen) {
        ModuleLayer own = ASMDataTable.class.getModule().getLayer();
        if (own == null) return;
        java.util.Set<ModuleLayer> layers = new java.util.LinkedHashSet<>();
        java.util.ArrayDeque<ModuleLayer> todo = new java.util.ArrayDeque<>(java.util.List.of(own));
        while (!todo.isEmpty()) {
            ModuleLayer l = todo.poll();
            if (l != ModuleLayer.boot() && layers.add(l)) todo.addAll(l.parents());
        }
        for (ModuleLayer layer : layers) for (Module module : layer.modules()) {
            java.util.Optional<java.net.URI> location = module.getDescriptor() == null ? java.util.Optional.empty() : layer.configuration().findModule(module.getName()).flatMap(r -> r.reference().location());
            if (location.isEmpty()) continue;
            File file;
            try {
                // a module's location is "file:/x.jar" or the union file system's "union:/x.jar%23151!/"
                java.net.URI uri = location.get();
                String path = "file".equals(uri.getScheme()) ? uri.getPath() : java.net.URLDecoder.decode(uri.getRawPath().replaceAll("%23\\d+!.*$", ""), java.nio.charset.StandardCharsets.UTF_8);
                file = new File(path);
            } catch (RuntimeException e) {
                continue;
            }
            if (!file.isFile()) continue;
            try (java.util.jar.JarFile jar = new java.util.jar.JarFile(file)) {
                java.util.jar.Manifest manifest = jar.getManifest();
                if (manifest == null || !"1.12.2".equals(manifest.getMainAttributes().getValue("LegacyConnector-Legacy-Version"))
                        || !"GAMELIBRARY".equals(manifest.getMainAttributes().getValue("FMLModType"))) continue;
                ModCandidate candidate = new ModCandidate(file);
                var entries = jar.entries();
                while (entries.hasMoreElements()) {
                    var entry = entries.nextElement();
                    String n = entry.getName();
                    if (!n.endsWith(".class") || n.startsWith("META-INF/")) continue;
                    candidate.mcc$addClass(n.substring(0, n.length() - ".class".length()));
                    try (java.io.InputStream in = jar.getInputStream(entry)) {
                        var parser = new legacyconnector.v1_12_2.net.minecraftforge.fml.common.discovery.asm.ASMModParser(in);
                        var scratch = new ASMDataTable();
                        parser.sendToTable(scratch, candidate);
                        for (var set : scratch.byAnnotation.values()) {
                            for (ASMData d : set) {
                                if (!seen.add(d.getAnnotationName() + "|" + d.getClassName() + "|" + d.getObjectName())) continue;
                                byAnnotation.computeIfAbsent(d.getAnnotationName(), k -> new LinkedHashSet<>()).add(d);
                            }
                        }
                    } catch (java.io.IOException | RuntimeException e) {
                        // an unreadable class: skip it
                    }
                }
                for (String pkg : candidate.getContainedPackages()) byPackage.computeIfAbsent(pkg, k -> new LinkedHashSet<>()).add(candidate);
            } catch (java.io.IOException | RuntimeException e) {
                // not a readable jar: skip it
            }
        }
    }

    /** NeoForge's scan data holds its own enum holders; legacy code casts them to FML's. */
    private static Map<String, Object> convert(Map<String, Object> data) {
        Map<String, Object> out = new HashMap<>();
        for (var e : data.entrySet()) out.put(e.getKey(), convertValue(e.getValue()));
        return out;
    }

    private static Object convertValue(Object v) {
        if (v instanceof net.neoforged.fml.loading.modscan.ModAnnotation.EnumHolder h) {
            return new legacyconnector.v1_12_2.net.minecraftforge.fml.common.discovery.asm.ModAnnotation.EnumHolder(h.desc(), h.value());
        }
        if (v instanceof java.util.List<?> list) {
            java.util.List<Object> out = new java.util.ArrayList<>();
            for (Object o : list) out.add(convertValue(o));
            return out;
        }
        return v;
    }

    /**
     * The mod (of those in one jar) an annotated class belongs to: the only one, else the one whose packages hold the class, else the
     * one whose main class shares the longest package prefix with it.
     */
    public static String getOwnerModID(Set<legacyconnector.v1_12_2.net.minecraftforge.fml.common.ModContainer> mods, ASMData targ) {
        if (mods == null || mods.isEmpty()) return null;
        if (mods.size() == 1 || targ == null) return mods.iterator().next().getModId();
        String cls = targ.getClassName();
        String pkg = cls.lastIndexOf('.') < 0 ? "" : cls.substring(0, cls.lastIndexOf('.'));
        for (var m : mods) if (m.getOwnedPackages().contains(pkg)) return m.getModId();
        String best = null;
        int bestLength = -1;
        for (var m : mods) {
            Object mod = m.getMod();
            if (mod == null) continue;
            String modPkg = mod.getClass().getPackageName();
            if ((pkg.equals(modPkg) || pkg.startsWith(modPkg + ".")) && modPkg.length() > bestLength) {
                best = m.getModId();
                bestLength = modPkg.length();
            }
        }
        return best != null ? best : mods.iterator().next().getModId();
    }

    public Set<ASMData> getAll(String annotation) {
        Set<ASMData> out = new LinkedHashSet<>(byAnnotation.getOrDefault(annotation, Set.of()));
        if (!annotation.startsWith("legacyconnector.")) out.addAll(byAnnotation.getOrDefault("legacyconnector.v1_12_2." + annotation, Set.of()));
        else out.addAll(byAnnotation.getOrDefault(annotation.substring("legacyconnector.v1_12_2.".length()), Set.of()));
        return out;
    }

    public com.google.common.collect.SetMultimap<String, ASMData> getAnnotationsFor(legacyconnector.v1_12_2.net.minecraftforge.fml.common.ModContainer container) {
        com.google.common.collect.SetMultimap<String, ASMData> out = com.google.common.collect.LinkedHashMultimap.create();
        File source = container == null ? null : container.getSource();
        if (source == null) return out;
        // the candidates are the translated jars (cache), the container's source is the jar the user installed
        File translated = container instanceof org.kylepitcock.legacyconnector.v1_12_2.LegacyModContainer1122 c ? c.record().sourceFile().toFile() : null;
        for (var e : byAnnotation.entrySet()) {
            for (ASMData d : e.getValue()) {
                File file = d.getCandidate() == null ? null : d.getCandidate().getModContainer();
                if (file != null && (source.equals(file) || file.equals(translated))) out.put(e.getKey(), d);
            }
        }
        return out;
    }

    public Set<ModCandidate> getCandidatesFor(String pkg) {
        return new LinkedHashSet<>(byPackage.getOrDefault(pkg, Set.of()));
    }

    public void addASMData(ModCandidate candidate, String annotation, String className, String objectName, Map<String, Object> info) {
        byAnnotation.computeIfAbsent(annotation, k -> new LinkedHashSet<>()).add(new ASMData(candidate, annotation, className, objectName, info));
    }

    public static final class ASMData implements Cloneable {
        private final ModCandidate candidate;
        private final String annotationName;
        private final String className;
        private final String objectName;
        private final Map<String, Object> annotationInfo;

        public ASMData(ModCandidate candidate, String annotationName, String className, String objectName, Map<String, Object> info) {
            this.candidate = candidate;
            this.annotationName = annotationName;
            this.className = className;
            this.objectName = objectName;
            this.annotationInfo = info;
        }

        public ModCandidate getCandidate() {
            return candidate;
        }

        public String getAnnotationName() {
            return annotationName;
        }

        public String getClassName() {
            return className;
        }

        public String getObjectName() {
            return objectName;
        }

        public Map<String, Object> getAnnotationInfo() {
            return annotationInfo;
        }

        public ASMData copy(Map<String, Object> newInfo) {
            return new ASMData(candidate, annotationName, className, objectName, newInfo);
        }
    }
}
