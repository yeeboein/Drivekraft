package com.drivekraft;

import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Shared constants and well known folders. */
public final class Drivekraft {
    public static final String MOD_ID = "drivekraft";
    public static final Logger LOG = LoggerFactory.getLogger("Drivekraft");

    /** Name of the only folder Drivekraft ever writes to on a USB drive. */
    public static final String USB_FOLDER = "Drivekraft";
    public static final String USB_WORLDS = "worlds";
    public static final String USB_BACKUPS = "backups";
    public static final String USB_PLAY = ".play";
    public static final String EXTENSION = ".drivekraft";

    private Drivekraft() {}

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
