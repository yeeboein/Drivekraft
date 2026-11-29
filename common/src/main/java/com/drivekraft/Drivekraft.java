package com.drivekraft;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Shared constants and well known folders. */
public final class Drivekraft {
    public static final String MOD_ID = "drivekraft";
    public static final Log LOG = Log.get("Drivekraft");

    /** Name of the only folder Drivekraft ever writes to on a USB drive. */
    public static final String USB_FOLDER = "Drivekraft";
    public static final String USB_WORLDS = "worlds";
    public static final String USB_BACKUPS = "backups";
    public static final String USB_PLAY = ".play";
    public static final String EXTENSION = ".drivekraft";

    private static final java.util.concurrent.ExecutorService IO = java.util.concurrent.Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "Drivekraft-IO");
        t.setDaemon(true);
        return t;
    });

    private Drivekraft() {}

    /** Background threads for file and network work. */
    public static java.util.concurrent.ExecutorService io() {
        return IO;
    }

    /** {@code .minecraft/drivekraft} - local working data (config, staging, outbox). */
    public static Path dataDir() {
        return ensure(FabricLoader.getInstance().getGameDir().resolve(MOD_ID));
    }

    /** Where worlds live while being played when they are not played straight off the drive. */
    public static Path stagingDir() {
        return ensure(dataDir().resolve("staging"));
    }

    /** Server uploads waiting for a connection. */
    public static Path outboxDir() {
        return ensure(dataDir().resolve("outbox"));
    }

    public static Path ensure(Path dir) {
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            LOG.error("Could not create {}", dir, e);
        }
        return dir;
    }
}
