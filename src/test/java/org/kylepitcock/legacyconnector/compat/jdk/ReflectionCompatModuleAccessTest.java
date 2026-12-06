package org.kylepitcock.legacyconnector.compat.jdk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReflectionCompatModuleAccessTest {
    @TempDir Path temp;

    @Test
    void methodOnPackagePrivateClassInUnexportedDependencyModuleCanBeInvoked() throws Exception {
        Path source = temp.resolve("source");
        Path classes = temp.resolve("classes");
        Files.createDirectories(source.resolve("nonapi/fixture"));
        Files.createDirectories(classes);
        Files.writeString(source.resolve("module-info.java"), "module hidden.fixture { }\n");
        Files.writeString(source.resolve("nonapi/fixture/HiddenHandler.java"), """
                package nonapi.fixture;
                class HiddenHandler {
                    public static boolean canHandle(Object value) { return value != null; }
                }
                """);
        int compiled = ToolProvider.getSystemJavaCompiler().run(null, null, null,
                "-d", classes.toString(), source.resolve("module-info.java").toString(),
                source.resolve("nonapi/fixture/HiddenHandler.java").toString());
        assertEquals(0, compiled, "fixture module should compile");

        var finder = java.lang.module.ModuleFinder.of(classes);
        var configuration = ModuleLayer.boot().configuration().resolve(finder,
                java.lang.module.ModuleFinder.of(), Set.of("hidden.fixture"));
        ModuleLayer layer = ModuleLayer.boot().defineModulesWithOneLoader(configuration,
                ClassLoader.getSystemClassLoader());
        Class<?> handler = Class.forName("nonapi.fixture.HiddenHandler", true, layer.findLoader("hidden.fixture"));
        Method method = handler.getMethod("canHandle", Object.class);

        assertThrows(IllegalAccessException.class, () -> method.invoke(null, "loader"),
                "direct invocation from the connector's module should demonstrate the closed package");
        assertEquals(Boolean.TRUE, ReflectionCompat.invoke(method, null, "loader"));
    }
}
