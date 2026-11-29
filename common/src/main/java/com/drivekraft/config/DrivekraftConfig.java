package com.drivekraft.config;

import com.drivekraft.Drivekraft;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Stored in {@code .minecraft/drivekraft/config.json}. */
public class DrivekraftConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static DrivekraftConfig instance;

    /** How worlds are played by default. */
    public PlayMode defaultMode = PlayMode.PLAY_FROM_USB;
    /** Never fill a drive past this point: always leave this many MB free. */
    public int reserveFreeMb = 256;
    /** Upper limit for everything inside the Drivekraft folder on one drive, in MB. 0 = no limit. */
    public int maxDrivekraftMb = 0;
    /** While playing a copied world, save it back every N minutes. 0 = only when you leave the world. */
    public int autoSyncMinutes = 5;
    /** Backups kept per world; older ones are removed. */
    public int backupsToKeep = 5;
    /** Make a backup automatically every time a world is opened. */
    public boolean backupOnOpen = false;
    /** Windows: also list fixed drives other than C: (for USB hard drives that report as "fixed"). */
    public boolean showAllDrives = false;
    /** What the Singleplayer button opens: "ask" (not decided yet), "vanilla" or "drivekraft". */
    public String singleplayer = "ask";
    /** Make .drivekraft files open with Minecraft (with the Drivekraft icon) automatically. */
    public boolean autoRegisterFileType = true;
    /** Drivekraft version that last registered the file type (re-registered after updates). */
    public String fileTypeRegisteredFor = "";
    /** Keep an up-to-date .drivekraft copy of every world in Downloads/Drivekraft Worlds. */
    public boolean autoArchive = true;
    /** Show your USB worlds in the normal Singleplayer world list too. */
    public boolean usbWorldsInSingleplayer = true;

    public boolean singleplayerOpensDrivekraft() {
        return "drivekraft".equals(singleplayer);
    }

    /** Show a reminder that it is safe to unplug the drive after leaving a world. */
    public boolean ejectReminder = true;

    /** Per world play mode chosen in the Drivekraft Worlds menu (world id -> mode). */
    public java.util.Map<String, PlayMode> worldModes = new java.util.HashMap<>();

    /** Extra folders treated like USB drives (SD cards, network shares, testing). */
    public List<String> extraDrives = new ArrayList<>();

    /** Your own Drivekraft server, e.g. https://example.com:8765 . Empty = disabled. */
    public String serverUrl = "";
    public String serverToken = "";

    public boolean serverEnabled() {
        return serverUrl != null && !serverUrl.isBlank();
    }

    public static DrivekraftConfig get() {
        if (instance == null) {
            instance = load();
        }
        return instance;
    }

    private static Path file() {
        return Drivekraft.dataDir().resolve("config.json");
    }

    private static DrivekraftConfig load() {
        Path file = file();
        if (Files.exists(file)) {
            try {
                DrivekraftConfig cfg = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), DrivekraftConfig.class);
                if (cfg != null) {
                    if (cfg.defaultMode == null) cfg.defaultMode = PlayMode.PLAY_FROM_USB;
                    if (cfg.extraDrives == null) cfg.extraDrives = new ArrayList<>();
                    if (cfg.worldModes == null) cfg.worldModes = new java.util.HashMap<>();
                    if (cfg.singleplayer == null) cfg.singleplayer = "ask";
                    return cfg;
                }
            } catch (Exception e) {
                Drivekraft.LOG.error("Broken config, using defaults", e);
            }
        }
        DrivekraftConfig cfg = new DrivekraftConfig();
        cfg.save();
        return cfg;
    }

    public void save() {
        try {
            Files.writeString(file(), GSON.toJson(this), StandardCharsets.UTF_8);
            com.drivekraft.world.FileUtil.restrictToOwner(file()); // holds your server access token
        } catch (IOException e) {
            Drivekraft.LOG.error("Could not save config", e);
        }
    }
}
