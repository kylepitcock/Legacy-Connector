package org.kylepitcock.legacyconnector.compat.jdk;

import static org.junit.jupiter.api.Assertions.*;
import javax.script.ScriptEngineManager;
import org.junit.jupiter.api.Test;

class ScriptEngineCompatTest {
    @Test void missingPlatformProviderFallsBackAndLoadsCallerClasses() throws Exception {
        var manager = new ScriptEngineManager(null);
        var engine = ScriptEngineCompat.getEngineByName(manager, "Nashorn");
        assertNotNull(engine);
        assertEquals(42, ((Number) engine.eval("Java.type('" + Probe.class.getName() + "').value()")).intValue());
        assertNull(ScriptEngineCompat.getEngineByName(manager, "not-a-real-engine"));
    }
    public static class Probe { public static int value() { return 42; } }
}
