package com.drivekraft.tools;

import com.drivekraft.Drivekraft;
import com.drivekraft.config.DrivekraftConfig;
import com.drivekraft.session.SpaceGuard;
import com.drivekraft.world.DrivekraftArchive;
import com.drivekraft.world.FileUtil;
import com.drivekraft.world.WorldManifest;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

/**
 * Keeps an up-to-date .drivekraft copy of every world you play (created when the world is made, refreshed
 * every time you leave it) in "Downloads/Drivekraft Worlds", so the file is always there to double-click,
 * share or drag into a browser.
 */
public final class AutoArchive {
    private static final Gson GSON = new Gson();

    private AutoArchive() {}

    public static boolean enabled() {
        return DrivekraftConfig.get().autoArchive;
    }

    public static Path folder() {
        return Drivekraft.ensure(Downloads.folder().resolve("Drivekraft Worlds"));
    }

    private static Path mapFile() {
        return Drivekraft.dataDir().resolve("auto-archives.json");
    }

    private static synchronized Map<String, String> map() {
        try {
            if (Files.exists(mapFile())) {
                Map<String, String> m = GSON.fromJson(Files.readString(mapFile(), StandardCharsets.UTF_8), new TypeToken<Map<String, String>>() {}.getType());
                if (m != null) return m;
            }
        } catch (Exception ignored) {
        }
        return new HashMap<>();
    }

    /**
     * The .drivekraft file belonging to a world. {@code key} identifies the world across sessions (its Drivekraft
     * id, or the folder for plain worlds on this computer), so each world keeps one file, even with equal names.
     */
    public static synchronized Path fileFor(String key, String name) {
        Map<String, String> m = map();
        String known = m.get(key);
        if (known != null) {
            Path p = Paths.get(known);
            if (p.startsWith(folder())) return p;
        }
        Path p = FileUtil.unique(folder(), FileUtil.safeName(name), ".drivekraft");
        m.put(key, p.toString());
        try {
            Files.writeString(mapFile(), GSON.toJson(m), StandardCharsets.UTF_8);
        } catch (IOException e) {
            Drivekraft.LOG.warn("Could not save auto-archive list", e);
        }
        return p;
    }

    public static boolean exists(String key, String name) {
        return Files.isRegularFile(fileFor(key, name));
    }

    /** Packs the world into its .drivekraft file. The world must not be written to while this runs. */
    public static void write(String key, Path worldDir, String name) {
        if (!enabled() || !Files.isRegularFile(worldDir.resolve("level.dat"))) return;
        try {
            Path out = fileFor(key, name);
            SpaceGuard.check(out, FileUtil.size(worldDir), FileUtil.size(out));
            WorldManifest m = WorldManifest.forFolder(worldDir);
            m.name = name;
            m.lastPlayed = System.currentTimeMillis();
            DrivekraftArchive.pack(worldDir, m, out, null);
            Downloads.add(out);
            Drivekraft.LOG.info("Updated {}", out);
        } catch (Exception e) {
            Drivekraft.LOG.warn("Could not write the .drivekraft copy of {}", name, e);
        }
    }
}
