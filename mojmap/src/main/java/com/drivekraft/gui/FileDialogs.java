package com.drivekraft.gui;

import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Minecraft 26.x no longer ships a native file dialog library, so exports go to your Downloads folder
 * (and show up in the Downloads window) and files are opened by dragging them onto the window.
 */
public final class FileDialogs {
    private FileDialogs() {}

    /** Not available on 26.x: returns null, callers then explain drag and drop. */
    public static @Nullable Path openWorldFile(String title) {
        return null;
    }

    /** Saves go straight to your Downloads folder (26.x has no native save dialog). */
    public static @Nullable Path saveWorldFile(String title, String defaultName) {
        return com.drivekraft.tools.Downloads.target(defaultName);
    }
}
