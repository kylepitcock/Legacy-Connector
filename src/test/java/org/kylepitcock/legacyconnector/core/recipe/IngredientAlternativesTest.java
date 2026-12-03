package org.kylepitcock.legacyconnector.core.recipe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class IngredientAlternativesTest {
    private static JsonElement json(String s) {
        return JsonParser.parseString(s);
    }

    @Test
    void anAlternativeThatIsItselfAListIsMergedIntoOneArray() {
        assertEquals(json("[{\"item\":\"a\"},{\"item\":\"b\"},{\"item\":\"c\"}]"),
                IngredientAlternatives.of(List.of(json("[{\"item\":\"a\"},{\"item\":\"b\"}]"), json("{\"item\":\"c\"}"), json("{\"item\":\"a\"}"))));
        // a one-entry list around a list (an ore list of a single wildcard stack)
        assertEquals(json("[{\"item\":\"a\"},{\"item\":\"b\"}]"), IngredientAlternatives.of(List.of(json("[{\"item\":\"a\"},{\"item\":\"b\"}]"))));
    }

    @Test
    void customIngredientsGoIntoACompoundAndNothingIsNull() {
        JsonElement custom = json("{\"type\":\"neoforge:components\",\"items\":\"a\"}");
        assertEquals(custom, IngredientAlternatives.of(List.of(custom)));
        assertEquals(json("{\"type\":\"neoforge:compound\",\"children\":[{\"type\":\"neoforge:components\",\"items\":\"a\"},{\"item\":\"b\"}]}"),
                IngredientAlternatives.of(List.of(custom, json("{\"item\":\"b\"}"))));
        assertNull(IngredientAlternatives.of(Arrays.asList((JsonElement) null)));
    }
}
