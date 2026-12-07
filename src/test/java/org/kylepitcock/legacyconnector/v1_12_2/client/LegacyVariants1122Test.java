package org.kylepitcock.legacyconnector.v1_12_2.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

class LegacyVariants1122Test {
    private static JsonObject json(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    private static final JsonObject FORGE = json("{'forge_marker':1,'defaults':{'model':'a:b','textures':{'t':'x'}},"
            + "'variants':{'orient':{'n':{},'e':{'y':90}},'lit':{'true':[{'textures':{'u':'y'}}]}}}");

    @Test
    void forgePropertyEntriesAreMergedOverTheDefaults() {
        assertEquals(json("{'model':'a:b','textures':{'t':'x'}}"), LegacyVariants1122.resolve(FORGE, "orient=n"));
        assertEquals(json("{'model':'a:b','textures':{'t':'x','u':'y'},'y':90}"), LegacyVariants1122.resolve(FORGE, "lit=true,orient=e"));
        assertNull(LegacyVariants1122.resolve(FORGE, "orient=up"));
        assertNull(LegacyVariants1122.resolve(FORGE, "base0"));
    }

    @Test
    void writtenOutVariants() {
        JsonObject file = json("{'variants':{'base':{'model':'a:_c.core'},'':{'model':'a:d'}}}");
        assertEquals(json("{'model':'a:_c.core'}"), LegacyVariants1122.resolve(file, "base"));
        assertEquals(json("{'model':'a:d'}"), LegacyVariants1122.resolve(file, "normal"));
        assertNull(LegacyVariants1122.resolve(file, "orient=n"));
    }
}
