package org.kylepitcock.legacyconnector.loader.transform.compat;

import java.io.IOException;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.kylepitcock.legacyconnector.loader.LegacyJar;

/** The audited dual-FML coremod build selected from the explicit 1.12.2 mod directory. */
public final class SerializationIsBadFamily1122 {
    private static final String PLUGIN = "io.dogboy.serializationisbad.legacyforge.SerializationIsBadCoreMod";
    private static final String SHA256 = "2031c8edce4b124f29a33c9ba892b9049d19fcff4c711e2aa276d051cf0d5d31";

    private SerializationIsBadFamily1122() {}

    public static boolean matches(LegacyJar jar) {
        if (jar == null || !PLUGIN.equals(jar.coreModClass) || jar.hasMods() || !jar.containerModIds.isEmpty()
                || jar.coreModContainsMod || jar.tweakClass != null || jar.mixinConfigs != null || jar.path.getParent() == null
                || jar.path.getParent().getFileName() == null || !"1.12.2".equals(jar.path.getParent().getFileName().toString())) return false;
        try (var in = Files.newInputStream(jar.existing())) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) != -1;) digest.update(buffer, 0, n);
            return SHA256.equals(HexFormat.of().formatHex(digest.digest()));
        } catch (IOException | NoSuchAlgorithmException | RuntimeException e) {
            return false;
        }
    }
}
