package com.drivekraft.tools;

import com.drivekraft.Drivekraft;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Files Drivekraft saved for you (exports, downloads from your server). They go to your normal Downloads
 * folder, are listed in the in-game "Downloads" window, and can be shown in your file manager with the
 * file selected, ready to drag into a browser, chat app or email.
 */
public final class Downloads {
    private static final Gson GSON = new Gson();
    private static final int MAX = 50;

    public record Entry(String path, long time) {
        public Path file() {
            return Paths.get(path);
        }
    }

    private Downloads() {}

    /** The user's Downloads folder (respects XDG settings on Linux). */
    public static Path folder() {
        Path home = Paths.get(System.getProperty("user.home"));
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (!os.contains("win") && !os.contains("mac")) {
            String xdg = System.getenv("XDG_DOWNLOAD_DIR");
            if (xdg == null) xdg = readXdgUserDir(home);
            if (xdg != null && !xdg.isBlank()) return Paths.get(xdg.replace("$HOME", home.toString()));
        }
        Path p = home.resolve("Downloads");
        try {
            Files.createDirectories(p);
        } catch (IOException ignored) {
        }
        return p;
    }

    private static String readXdgUserDir(Path home) {
        try {
            for (String line : Files.readAllLines(home.resolve(".config/user-dirs.dirs"))) {
                if (line.startsWith("XDG_DOWNLOAD_DIR=")) return line.substring(17).replace("\"", "");
            }
        } catch (IOException ignored) {
        }
        return null;
    }

    private static Path listFile() {
        return Drivekraft.dataDir().resolve("downloads.json");
    }

    /** Recent files that still exist, newest first. */
    public static synchronized List<Entry> list() {
        List<Entry> all = new ArrayList<>();
        try {
            if (Files.exists(listFile())) {
                List<Entry> read = GSON.fromJson(Files.readString(listFile(), StandardCharsets.UTF_8), new TypeToken<List<Entry>>() {}.getType());
                if (read != null) all.addAll(read);
            }
        } catch (Exception ignored) {
        }
        all.removeIf(e -> e == null || e.path() == null || !Files.isRegularFile(e.file()));
        all.sort((a, b) -> Long.compare(b.time(), a.time()));
        return all;
    }

    /** Remembers a file Drivekraft just saved. */
    public static synchronized void add(Path file) {
        List<Entry> all = list();
        String p = file.toAbsolutePath().toString();
        all.removeIf(e -> e.path().equals(p));
        all.add(0, new Entry(p, System.currentTimeMillis()));
        while (all.size() > MAX) all.remove(all.size() - 1);
        try {
            Files.writeString(listFile(), GSON.toJson(all), StandardCharsets.UTF_8);
        } catch (IOException e) {
            Drivekraft.LOG.warn("Could not save downloads list", e);
        }
    }

    public static synchronized void forget(Path file) {
        List<Entry> all = list();
        all.removeIf(e -> e.path().equals(file.toAbsolutePath().toString()));
        try {
            Files.writeString(listFile(), GSON.toJson(all), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }

    /** A free file name in the Downloads folder. */
    public static Path target(String fileName) {
        String base = fileName.endsWith(".drivekraft") ? fileName.substring(0, fileName.length() - 11) : fileName;
        return com.drivekraft.world.FileUtil.unique(folder(), base, ".drivekraft");
    }

    /**
     * Opens the system file manager with the file selected (Explorer, Finder, or the Linux file manager),
     * so it can be dragged into Brave, Chrome, Discord, an email...
     */
    public static void reveal(Path file) {
        String abs = file.toAbsolutePath().toString();
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        try {
            if (os.contains("win")) {
                new ProcessBuilder("explorer.exe", "/select,", abs).start();
            } else if (os.contains("mac")) {
                new ProcessBuilder("open", "-R", abs).start();
            } else {
                // freedesktop file managers (Nautilus, Dolphin, Nemo, Thunar...) can select a file over D-Bus
                Process p = new ProcessBuilder("dbus-send", "--session", "--print-reply", "--dest=org.freedesktop.FileManager1",
                        "--type=method_call", "/org/freedesktop/FileManager1", "org.freedesktop.FileManager1.ShowItems",
                        "array:string:" + file.toAbsolutePath().toUri().toString().replace(",", "%2C"), "string:").start();
                if (p.waitFor() != 0) new ProcessBuilder("xdg-open", file.toAbsolutePath().getParent().toString()).start();
            }
        } catch (Exception e) {
            try {
                new ProcessBuilder("xdg-open", file.toAbsolutePath().getParent().toString()).start();
            } catch (IOException ignored) {
                Drivekraft.LOG.warn("Could not open file manager for {}", abs, e);
            }
        }
    }
}
