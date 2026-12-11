package org.kylepitcock.legacyconnector.compat.jdk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.CodeSource;
import java.security.cert.Certificate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@code CodeSource.getLocation()} as FML's class loaders answered it, and the plain file the layer itself reads. */
class ResourceCompatLocationTest {
    @TempDir
    Path dir;

    private static CodeSource source(URL url) {
        return new CodeSource(url, (Certificate[]) null);
    }

    @Test
    void aJarIsAJarUrlAsLaunchWrapperGaveIt() throws Exception {
        Path jar = Files.createFile(dir.resolve("mod.jar"));
        URL file = jar.toUri().toURL();
        assertEquals("jar:" + file + "!/", ResourceCompat.getLocation(source(file)).toString());
        assertEquals(file, ResourceCompat.fileLocation(source(file)));
    }

    @Test
    void aUnionJarBecomesAJarUrlToo() throws Exception {
        Path jar = Files.createFile(dir.resolve("mod.jar"));
        URL union = new URL(null, "union:" + jar.toUri().getPath() + "%2342!/", new java.net.URLStreamHandler() {
            @Override
            protected java.net.URLConnection openConnection(URL u) {
                throw new UnsupportedOperationException();
            }
        });
        assertEquals("jar:file:" + jar.toUri().getPath() + "!/", ResourceCompat.getLocation(source(union)).toString());
        assertEquals("file:" + jar.toUri().getPath(), ResourceCompat.fileLocation(source(union)).toString());
    }

    @Test
    void aFolderStaysAFileUrl() throws Exception {
        URL folder = dir.toUri().toURL();
        assertEquals(folder, ResourceCompat.getLocation(source(folder)));
    }

    /** What OpenComputers' {@code FileSystem.fromClass} and Computronics' file mount do with the location. */
    @Test
    void cuttingAtTheBangFindsTheJar() throws Exception {
        Path jar = Files.createFile(dir.resolve("OpenComputers.jar"));
        String path = ResourceCompat.getLocation(source(jar.toUri().toURL())).getPath();
        assertTrue(path.contains(".jar!"), path);
        File found = new File(new URL(path.substring(0, path.lastIndexOf('!'))).toURI());
        assertEquals(jar.toFile(), found);
    }
}
