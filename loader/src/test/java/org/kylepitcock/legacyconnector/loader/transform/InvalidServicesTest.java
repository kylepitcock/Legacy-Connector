package org.kylepitcock.legacyconnector.loader.transform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Service files with comma-separated entries (xpp3's XmlPullParserFactory) leave META-INF/services; valid ones stay (issue #372). */
class InvalidServicesTest {
    @Test
    void commaSeparatedFileMoves() {
        Map<String, byte[]> other = new LinkedHashMap<>();
        other.put("META-INF/services/org.xmlpull.v1.XmlPullParserFactory", "org.xmlpull.mxp1.MXParser,org.xmlpull.mxp1_serializer.MXSerializer\n".getBytes(StandardCharsets.UTF_8));
        other.put("META-INF/services/a.B", "# c\nx.Y\nx.Z\n".getBytes(StandardCharsets.UTF_8));
        Map<String, String> redirects = new HashMap<>();
        int moved = LegacyJarTransformer.relocateInvalidServices(other, redirects::put);
        assertEquals(1, moved);
        assertTrue(other.containsKey("META-INF/legacy-services/org.xmlpull.v1.XmlPullParserFactory"));
        assertTrue(other.containsKey("META-INF/services/a.B"));
        assertEquals("META-INF/legacy-services/org.xmlpull.v1.XmlPullParserFactory", redirects.get("META-INF/services/org.xmlpull.v1.XmlPullParserFactory"));
    }
}
