package com.drivekraft.opener;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Optional;
import java.util.Properties;

/**
 * Hand-off between the double-click opener (a separate, tiny Java process) and the running game.
 * Both sides only use plain Java so this class can be loaded without Minecraft.
 * <ul>
 *   <li>{@code ~/.drivekraft/launch-request.properties} - "please open this file"</li>
 *   <li>{@code ~/.drivekraft/game-heartbeat} - touched every few seconds while the game runs</li>
 * </ul>
 */
public final class LaunchRequest {
    /** Requests older than this are ignored (the game was started much later for something else). */
    public static final long MAX_AGE_MS = 5 * 60 * 1000;
    public static final long HEARTBEAT_FRESH_MS = 10_000;

    private LaunchRequest() {}

    public static Path home() throws IOException {
        Path dir = Paths.get(System.getProperty("user.home"), ".drivekraft");
        Files.createDirectories(dir);
        return dir;
    }

    private static Path requestFile() throws IOException {
        return home().resolve("launch-request.properties");
    }

    private static Path heartbeatFile() throws IOException {
        return home().resolve("game-heartbeat");
    }

    public static void write(Path worldFile) throws IOException {
        Properties p = new Properties();
        p.setProperty("file", worldFile.toAbsolutePath().toString());
        p.setProperty("time", Long.toString(System.currentTimeMillis()));
        Path tmp = requestFile().resolveSibling("launch-request.tmp");
        try (var out = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
            p.store(out, "Drivekraft: open this world");
        }
        Files.move(tmp, requestFile(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }

    /** Reads (without removing) a fresh request. */
    public static Optional<Path> peek() {
        try {
            Path f = requestFile();
            if (!Files.exists(f)) return Optional.empty();
            Properties p = new Properties();
            try (var in = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                p.load(in);
            }
            long time = Long.parseLong(p.getProperty("time", "0"));
            String file = p.getProperty("file");
            if (file == null || System.currentTimeMillis() - time > MAX_AGE_MS) {
                Files.deleteIfExists(f);
                return Optional.empty();
            }
            Path world = Paths.get(file);
            // only ever open Drivekraft world files
            if (!world.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".drivekraft") || !Files.isRegularFile(world)) {
                Files.deleteIfExists(f);
                return Optional.empty();
            }
            return Optional.of(world);
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    public static void clear() {
        try {
            Files.deleteIfExists(requestFile());
        } catch (IOException ignored) {
        }
    }

    public static void beat() {
        try {
            Files.writeString(heartbeatFile(), Long.toString(System.currentTimeMillis()));
        } catch (IOException ignored) {
        }
    }

    public static boolean gameRunning() {
        try {
            Path f = heartbeatFile();
            return Files.exists(f) && System.currentTimeMillis() - Files.getLastModifiedTime(f).toMillis() < HEARTBEAT_FRESH_MS;
        } catch (IOException e) {
            return false;
        }
    }
}
