package com.drivekraft.world;

import com.drivekraft.config.PlayMode;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/**
 * Small JSON description of a Drivekraft world. It lives as {@code drivekraft.json} at the root of a
 * {@code .drivekraft} archive and inside every world folder on a drive (Minecraft ignores it).
 */
public class WorldManifest {
    public static final String FILE = "drivekraft.json";
    public static final int FORMAT = 1;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public int format = FORMAT;
    public String id = UUID.randomUUID().toString();
    public String name = "World";
    public long created = System.currentTimeMillis();
    public long lastPlayed = 0;
    public long sizeBytes = 0;
    public String minecraftVersion = "";
    /** Name of the world folder inside an archive. */
    public String folder = "world";
    /** Preferred play mode for this world, or null to use the default from settings. */
    public PlayMode mode = null;

    public static WorldManifest fromJson(String json) {
        WorldManifest m = GSON.fromJson(json, WorldManifest.class);
        if (m == null) throw new IllegalArgumentException("empty manifest");
        if (m.id == null || m.id.isBlank()) m.id = UUID.randomUUID().toString();
        if (m.folder == null || m.folder.isBlank() || m.folder.contains("/") || m.folder.contains("\\") || m.folder.contains("..")) {
            m.folder = "world";
        }
        if (m.name == null) m.name = "World";
        return m;
    }

    public String toJson() {
        return GSON.toJson(this);
    }

    /** Reads the manifest stored inside a world folder, creating one if it does not exist yet. */
    public static WorldManifest forFolder(Path worldDir) {
        Path f = worldDir.resolve(FILE);
        if (Files.exists(f)) {
            try {
                return fromJson(Files.readString(f, StandardCharsets.UTF_8));
            } catch (Exception ignored) {
            }
        }
        WorldManifest m = new WorldManifest();
        m.name = worldDir.getFileName().toString();
        m.folder = m.name;
        return m;
    }

    public void writeTo(Path worldDir) throws IOException {
        Files.writeString(worldDir.resolve(FILE), toJson(), StandardCharsets.UTF_8);
    }

    public WorldManifest copy() {
        return fromJson(toJson());
    }
}
