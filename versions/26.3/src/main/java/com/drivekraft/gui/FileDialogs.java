package com.drivekraft.gui;

import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Minecraft 26.x no longer ships a native file dialog library, so exports go to a fixed
 * "Drivekraft Exports" folder in your home folder and files are opened by dragging them onto the window.
 */
public final class FileDialogs {
    private FileDialogs() {}

    public static Path exportsDir() throws IOException {
        Path dir = Paths.get(System.getProperty("user.home"), "Drivekraft Exports");
        Files.createDirectories(dir);
        return dir;
    }

    /** Not available on 26.x: returns null, callers then explain drag and drop. */
    public static @Nullable Path openWorldFile(String title) {
        return null;
    }

    public static @Nullable Path saveWorldFile(String title, String defaultName) {
        try {
            String base = defaultName.endsWith(".drivekraft") ? defaultName.substring(0, defaultName.length() - 11) : defaultName;
            return com.drivekraft.world.FileUtil.unique(exportsDir(), base, ".drivekraft");
        } catch (IOException e) {
            return null;
        }
    }
}
