package org.kylepitcock.legacyconnector.loader.transform.compat;

import com.google.gson.JsonObject;
import java.io.InputStream;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.kylepitcock.legacyconnector.loader.LegacyJar;
import org.kylepitcock.legacyconnector.loader.LegacyVersion;

/** Admits only the audited ZenUtils parser plugin, through its guarded compatibility adapter. */
public final class ZenUtilsPlugin1122 {
    private static final String ORIGINAL = "youyihj.zenutils.impl.mixin.crafttweaker.CraftTweakerMixinPlugin";
    private static final String ADAPTER = "org.kylepitcock.legacyconnector.compat.mods.zenutils.CraftTweakerPluginAdapter";
    private static final String SHA256 = "ebf05491a5b819965c78df6cb21e7be9bf6482bbeb8cbb7166db2c5e3464d20d";
    private ZenUtilsPlugin1122() {}

    public static boolean admit(LegacyJar jar, String name, JsonObject config) {
        if (jar.version != LegacyVersion.V1_12_2 || !"mixins.zenutils.json".equals(name)
                || !config.has("plugin") || !config.get("plugin").isJsonPrimitive()
                || !ORIGINAL.equals(config.get("plugin").getAsString())) return false;
        try (InputStream in = Files.newInputStream(jar.existing())) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[16384];
            for (int n; (n = in.read(buffer)) != -1;) digest.update(buffer, 0, n);
            if (!SHA256.equals(HexFormat.of().formatHex(digest.digest()))) return false;
            config.addProperty("plugin", ADAPTER);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
