package com.drivekraft.world;

import com.drivekraft.config.DrivekraftConfig;
import com.drivekraft.platform.Platform.LevelInfo;
import com.drivekraft.config.PlayMode;
import com.drivekraft.drive.UsbDrive;
import com.drivekraft.remote.RemoteWorld;
import com.drivekraft.session.SessionRecord;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Supplier;

/** One entry in the Drivekraft Worlds list. */
public final class WorldRef {
    public enum Kind {
        /** A normal world folder in {@code <drive>/Drivekraft/worlds}. */
        USB_FOLDER,
        /** A single {@code .drivekraft} file. */
        ARCHIVE,
        /** A world stored on your own Drivekraft server. */
        SERVER,
        /** A world that was played but could not be written back yet (drive unplugged, ...). */
        UNSYNCED
    }

    public final Kind kind;
    public final String id;
    public final String name;
    public final Path path;
    public final UsbDrive drive;
    public final long sizeBytes;
    public final long lastPlayed;
    public final WorldManifest manifest;
    public final LevelInfo summary;
    public final RemoteWorld remote;
    public final SessionRecord record;
    /** Extra status line (translation key), e.g. "Waiting for connection". */
    public String status;

    private WorldRef(Kind kind, String id, String name, Path path, UsbDrive drive, long sizeBytes, long lastPlayed,
                     WorldManifest manifest, LevelInfo summary, RemoteWorld remote, SessionRecord record) {
        this.kind = kind;
        this.id = id;
        this.name = name;
        this.path = path;
        this.drive = drive;
        this.sizeBytes = sizeBytes;
        this.lastPlayed = lastPlayed;
        this.manifest = manifest;
        this.summary = summary;
        this.remote = remote;
        this.record = record;
    }

    public static WorldRef folder(UsbDrive drive, Path dir, WorldManifest manifest, LevelInfo summary) {
        String name = summary != null ? summary.displayName() : manifest.name;
        long last = summary != null ? summary.lastPlayed() : manifest.lastPlayed;
        return new WorldRef(Kind.USB_FOLDER, manifest.id, name, dir, drive, FileUtil.size(dir), last, manifest, summary, null, null);
    }

    public static WorldRef archive(UsbDrive drive, Path file, WorldManifest manifest) {
        long size;
        try {
            size = Files.size(file);
        } catch (Exception e) {
            size = 0;
        }
        return new WorldRef(Kind.ARCHIVE, manifest.id, manifest.name, file, drive, size, manifest.lastPlayed, manifest, null, null, null);
    }

    public static WorldRef server(RemoteWorld remote) {
        return new WorldRef(Kind.SERVER, remote.id, remote.name, null, null, remote.size, remote.modified, null, null, remote, null);
    }

    public static WorldRef unsynced(SessionRecord record) {
        return new WorldRef(Kind.UNSYNCED, record.sessionId, record.manifest.name, record.worldDir(), null, -1,
                record.manifest.lastPlayed, record.manifest, null, null, record);
    }

    public boolean onUsb() {
        return kind == Kind.USB_FOLDER || kind == Kind.ARCHIVE;
    }

    public PlayMode mode() {
        if (kind == Kind.SERVER) return PlayMode.SAVE_TO_USB; // server worlds are always played from a local copy
        PlayMode saved = DrivekraftConfig.get().worldModes.get(id);
        if (saved != null) return saved;
        if (manifest != null && manifest.mode != null) return manifest.mode;
        return DrivekraftConfig.get().defaultMode;
    }

    public void setMode(PlayMode mode) {
        DrivekraftConfig cfg = DrivekraftConfig.get();
        cfg.worldModes.put(id, mode);
        cfg.save();
    }

    /** Lazily computed size for folders (walking big worlds is slow). */
    private long cachedSize = -1;

    public long size(Supplier<Long> compute) {
        if (sizeBytes >= 0) return sizeBytes;
        if (cachedSize < 0) cachedSize = compute.get();
        return cachedSize;
    }
}
