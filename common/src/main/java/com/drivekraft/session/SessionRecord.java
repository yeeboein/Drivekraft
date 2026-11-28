package com.drivekraft.session;

import com.drivekraft.world.WorldManifest;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Describes a world that is being played from a temporary copy and where it has to be written back to.
 * It is saved to disk before play starts, so if the game crashes or the drive is unplugged nothing is
 * lost: the world shows up as "Not saved yet" in the Drivekraft menu and can be saved again.
 */
public class SessionRecord {
    static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public enum Target {
        /** Played straight off the drive, nothing to write back. */
        DIRECT,
        /** Copy of a world folder on a drive. */
        USB_FOLDER,
        /** Unpacked .drivekraft file. */
        ARCHIVE,
        /** Downloaded from your server. */
        SERVER,
        /** Brand new world created with "Create New on USB". */
        NEW_ON_USB
    }

    public String sessionId;
    public Target target;
    /** Folder used as Minecraft's "saves" folder for this session. */
    public String stagingDir;
    /** Name of the world folder inside {@link #stagingDir}. */
    public String folderName;
    /** World folder / .drivekraft file / drive worlds folder the world is written back to. */
    public String targetPath;
    public String serverId;
    public String baseSha;
    /** The world came out of the upload queue, so it must go back there even if the start is cancelled. */
    public boolean fromOutbox;
    /** Whether {@link #stagingDir} belongs to Drivekraft and can be removed completely afterwards. */
    public boolean ownsStagingDir = true;
    public WorldManifest manifest;

    public Path worldDir() {
        return Paths.get(stagingDir).resolve(folderName);
    }

    public Path target() {
        return targetPath == null ? null : Paths.get(targetPath);
    }

    public boolean writesBack() {
        return target != Target.DIRECT;
    }
}
