package legacyconnector.v1_12_2.net.minecraftforge.fml.common;

import com.google.common.collect.ImmutableList;
import java.nio.ByteBuffer;
import java.security.cert.Certificate;

/** Forge's SHA-1 fingerprints for certificates and byte buffers. */
public class CertificateHelper {
    public static ImmutableList<String> getFingerprints(Certificate[] certificates) {
        var result = ImmutableList.<String>builder();
        if (certificates != null) for (Certificate certificate : certificates) result.add(getFingerprint(certificate));
        return result.build();
    }
    public static String getFingerprint(Certificate certificate) {
        String result = legacyconnector.v1_7_10.cpw.mods.fml.common.CertificateHelper.getFingerprint(certificate);
        return result == null ? "CERTIFICATE FINGERPRINT EXCEPTION" : result;
    }
    public static String getFingerprint(ByteBuffer buffer) {
        String result = legacyconnector.v1_7_10.cpw.mods.fml.common.CertificateHelper.getFingerprint(buffer);
        return result == null ? "CERTIFICATE FINGERPRINT EXCEPTION" : result;
    }
}
