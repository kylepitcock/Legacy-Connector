package legacyconnector.v1_12_2.net.minecraftforge.client.resource;

import java.util.Arrays;
import java.util.HashSet;
import java.util.function.Predicate;

/** Forge's reusable resource-reload predicates. */
public final class ReloadRequirements {
    public ReloadRequirements() {}

    public static Predicate<IResourceType> all() {
        return type -> true;
    }

    public static Predicate<IResourceType> include(IResourceType... types) {
        var included = new HashSet<>(Arrays.asList(types));
        return included::contains;
    }
}
