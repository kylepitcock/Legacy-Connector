package net.minecraftforge.fml.relauncher;

import java.io.File;
import java.io.FilenameFilter;
import java.util.Arrays;
import java.util.Comparator;

/** Forge 1.12 file ordering for coremods running during the staging scan. */
public final class FileListHelper {
    private static final Comparator<File> BY_NAME = (a, b) ->
            a != null && b != null ? a.getName().compareToIgnoreCase(b.getName()) : a == null ? -1 : 1;

    public static File[] sortFileList(File[] files) {
        Arrays.sort(files, BY_NAME);
        return files;
    }

    public static File[] sortFileList(File directory, FilenameFilter filter) {
        return sortFileList(directory.listFiles(filter));
    }
}
