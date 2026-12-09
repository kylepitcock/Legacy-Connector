package org.kylepitcock.legacyconnector.compat.tinkers;

import java.nio.file.Files;
import net.neoforged.fml.ModList;

/**
 * Which 1.21.1 Tinkers' Construct is installed: Modern Foundry (mod id {@code modernfoundry}) or Neo Tinkers' (mod id {@code tconstruct}).
 * Both read the same data pack documents under their own namespace.
 */
final class NativeTinkers {
    private NativeTinkers() {}

    /** The native mod's id and namespace, or null when neither is installed. A legacy Tinkers' Construct does not count: it ships no 1.21.1 data. */
    static String id() {
        for (String id : new String[] {"modernfoundry", "tconstruct"}) {
            var info = ModList.get().getModFileById(id);
            if (info != null && Files.exists(info.getFile().findResource("data/" + id + "/tinkering/materials/definition/iron.json"))) return id;
        }
        return null;
    }

    /** The namespace of the native mod's library (Hilt for Modern Foundry, Mantle for Neo Tinkers'), which holds the fluid textures. */
    static String library(String id) {
        return id.equals("modernfoundry") ? "hilt" : "mantle";
    }

    static String displayName(String id) {
        return id.equals("modernfoundry") ? "Modern Foundry" : "Neo Tinkers'";
    }
}
