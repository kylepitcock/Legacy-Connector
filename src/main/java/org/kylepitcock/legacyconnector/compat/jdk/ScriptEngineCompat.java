package org.kylepitcock.legacyconnector.compat.jdk;

import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import org.openjdk.nashorn.api.scripting.NashornScriptEngineFactory;

/** Restores Java 8's Nashorn lookup when the module service loader cannot see the host provider. */
public final class ScriptEngineCompat {
    private static final StackWalker WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private ScriptEngineCompat() {}

    public static ScriptEngine getEngineByName(ScriptEngineManager manager, String name) {
        ScriptEngine found = manager.getEngineByName(name);
        if (found != null || !"nashorn".equalsIgnoreCase(name)) return found;
        // Java.type must resolve the translated mod's own classes, not just the connector module.
        ClassLoader caller = WALKER.getCallerClass().getClassLoader();
        return new NashornScriptEngineFactory().getScriptEngine(new String[0], caller);
    }
}
