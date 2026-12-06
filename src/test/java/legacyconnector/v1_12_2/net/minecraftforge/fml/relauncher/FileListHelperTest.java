package legacyconnector.v1_12_2.net.minecraftforge.fml.relauncher;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.nio.file.Files;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileListHelperTest {
    @Test void sortsTheSameArrayByFilenameIgnoringCaseWithoutRemovingDuplicates() {
        File[] files = {new File("other/Z.jar"), new File("other/a.jar"), new File("other/A.jar"), new File("other/B.jar")};
        assertSame(files, FileListHelper.sortFileList(files));
        assertArrayEquals(new String[] {"a.jar", "A.jar", "B.jar", "Z.jar"},
                java.util.Arrays.stream(files).map(File::getName).toArray(String[]::new));
    }

    @Test void sortsOnlyTheFilesAcceptedByTheFilter(@TempDir java.nio.file.Path dir) throws Exception {
        Files.writeString(dir.resolve("b.jar"), "same");
        Files.writeString(dir.resolve("A.jar"), "same");
        Files.writeString(dir.resolve("ignored.txt"), "same");
        var sorted = FileListHelper.sortFileList(dir.toFile(), (parent, name) -> name.endsWith(".jar"));
        assertArrayEquals(new String[] {"A.jar", "b.jar"},
                java.util.Arrays.stream(sorted).map(File::getName).toArray(String[]::new));
    }
}
