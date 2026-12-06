package legacyconnector.v1_12_2.net.minecraft.client.resources;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;

/** Avoid re-entering the same pack and resource when a pack delegates to the resource manager. */
public final class RuntimePackGuard {
    private static final ThreadLocal<Map<IResourcePack, Set<ResourceLocation>>> ACTIVE = ThreadLocal.withInitial(IdentityHashMap::new);

    private RuntimePackGuard() {}

    private static boolean enter(IResourcePack pack, ResourceLocation location) {
        return ACTIVE.get().computeIfAbsent(pack, ignored -> new HashSet<>()).add(location);
    }

    private static void exit(IResourcePack pack, ResourceLocation location) {
        Map<IResourcePack, Set<ResourceLocation>> active = ACTIVE.get();
        Set<ResourceLocation> locations = active.get(pack);
        if (locations != null && locations.remove(location) && locations.isEmpty()) active.remove(pack);
        if (active.isEmpty()) ACTIVE.remove();
    }

    public static boolean exists(IResourcePack pack, ResourceLocation location) {
        if (!enter(pack, location)) return false;
        try { return pack.resourceExists(location); }
        finally { exit(pack, location); }
    }

    public static InputStream open(IResourcePack pack, ResourceLocation location) throws IOException {
        if (!enter(pack, location)) throw new FileNotFoundException(location.toString());
        try { return pack.getInputStream(location); }
        finally { exit(pack, location); }
    }
}
