package legacyconnector.v1_12_2.net.minecraftforge.fml.common.versioning;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import legacyconnector.v1_12_2.net.minecraftforge.fml.relauncher.Side;

/**
 * FML's parser of a {@code @Mod(dependencies = "required-after:x@[1.0,);before:y")} string. A mod that has addons (Animania) parses their
 * dependency strings itself.
 */
public class DependencyParser {
    private final String modId;
    private final Side side;

    public DependencyParser(String modId, Side side) {
        this.modId = modId;
        this.side = side;
    }

    public DependencyInfo parseDependencies(String dependencyString) {
        DependencyInfo info = new DependencyInfo();
        if (dependencyString == null || dependencyString.isEmpty()) return info;
        for (String dep : dependencyString.split(";")) {
            String[] parts = dep.trim().split(":", 2);
            if (parts.length != 2 || parts[1].isEmpty()) continue;
            String instruction = parts[0].trim();
            String target = parts[1].trim();
            boolean all = target.startsWith("*");
            if (all && target.length() > 1) continue;
            boolean client = false;
            boolean server = false;
            if (instruction.startsWith("client-") || instruction.startsWith("server-")) {
                client = instruction.startsWith("client-");
                server = !client;
                instruction = instruction.substring(7);
            }
            if ((client && side == Side.SERVER) || (server && side == Side.CLIENT)) continue;
            ArtifactVersion ref = all ? null : VersionParser.parseVersionReference(target);
            switch (instruction) {
                case "required-before" -> {
                    if (ref != null) {
                        info.requirements.add(ref);
                        info.dependants.add(ref);
                    }
                }
                case "required-after" -> {
                    if (ref != null) {
                        info.requirements.add(ref);
                        info.dependencies.add(ref);
                    }
                }
                case "before" -> {
                    if (ref != null) info.dependants.add(ref);
                }
                case "after" -> {
                    if (ref != null) info.dependencies.add(ref);
                }
                default -> {
                }
            }
        }
        return info;
    }

    public static class DependencyInfo {
        public Set<ArtifactVersion> requirements = new LinkedHashSet<>();
        public List<ArtifactVersion> dependencies = new ArrayList<>();
        public List<ArtifactVersion> dependants = new ArrayList<>();
    }
}
