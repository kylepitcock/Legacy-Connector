package org.kylepitcock.legacyconnector.core;

import java.util.Map;
import net.neoforged.bus.api.IEventBus;

/**
 * Entry points of the developer script consoles ({@link DevScript}, {@code ServerScript}, {@code ServerDevScript},
 * {@code ServerTickScript}). The release jar leaves those classes out (see the {@code jar} task in build.gradle), so they are only
 * reached by name: in a release every call here does nothing.
 */
public final class DevConsoles {
    private static final String PACKAGE = "org.kylepitcock.legacyconnector.core.";

    private DevConsoles() {}

    public static void register(IEventBus game) {
        registerServerScript();
        call("ServerTickScript", "register", new Class<?>[] {IEventBus.class}, game);
        call("ServerDevScript", "register", new Class<?>[0]);
    }

    public static void registerServerScript() {
        call("ServerScript", "register", new Class<?>[0]);
    }

    public static String eval(String code, Map<String, Object> bindings) throws Exception {
        Object result = call("DevScript", "eval", new Class<?>[] {String.class, Map.class}, code, bindings);
        return result == null ? "the script console is only part of development builds" : (String) result;
    }

    private static Object call(String name, String method, Class<?>[] types, Object... args) {
        try {
            return Class.forName(PACKAGE + name).getMethod(method, types).invoke(null, args);
        } catch (ClassNotFoundException e) {
            return null; // a release build
        } catch (java.lang.reflect.InvocationTargetException e) {
            throw new IllegalStateException(name + "." + method + " failed", e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(name + "." + method + " is not callable", e);
        }
    }
}
