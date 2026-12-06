package org.kylepitcock.legacyconnector.v1_12_2.bridge;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Original ordered 1.12.2 SoundEvents names, separate from modern backing sound IDs. */
final class VanillaSoundIds1122 {
    private static final String RESOURCE = "/legacyconnector/v1_12_2/vanilla-sound-ids.txt";
    static final Map<String, String> IDS = read();
    private VanillaSoundIds1122() {}

    private static Map<String, String> read() {
        var stream = VanillaSoundIds1122.class.getResourceAsStream(RESOURCE);
        if (stream == null) throw new IllegalStateException("missing " + RESOURCE);
        var result = new LinkedHashMap<String, String>();
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            for (String line; (line = reader.readLine()) != null;) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] parts = line.split(" ", -1);
                if (parts.length != 2 || parts[0].isEmpty() || parts[1].isEmpty() || result.putIfAbsent(parts[0], parts[1]) != null)
                    throw new IllegalStateException("invalid vanilla sound entry: " + line);
            }
        } catch (java.io.IOException e) {
            throw new IllegalStateException("cannot read " + RESOURCE, e);
        }
        if (result.size() != 549) throw new IllegalStateException("incomplete 1.12.2 sound table: " + result.size());
        return Collections.unmodifiableMap(result);
    }
}
