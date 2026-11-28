package com.drivekraft.session;

import com.drivekraft.config.DrivekraftConfig;
import com.drivekraft.drive.DriveScanner;
import com.drivekraft.drive.UsbDrive;
import com.drivekraft.world.FileUtil;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Makes sure Drivekraft never fills a drive: it always leaves the configured amount free and can be
 * limited to a maximum size for its own folder.
 */
public final class SpaceGuard {
    private static final long MB = 1024L * 1024L;

    private SpaceGuard() {}

    /**
     * @param target   where data is about to be written
     * @param newBytes size of what is written
     * @param oldBytes size of what it replaces (freed afterwards)
     */
    public static void check(Path target, long newBytes, long oldBytes) throws IOException {
        DrivekraftConfig cfg = DrivekraftConfig.get();
        Path probe = target;
        while (probe != null && !probe.toFile().exists()) probe = probe.getParent();
        if (probe == null) throw new IOException("The drive is not connected");
        long free = probe.toFile().getUsableSpace();
        long reserve = Math.max(0, cfg.reserveFreeMb) * MB;
        // a temporary copy is written before the old one is removed, so the full new size is needed
        if (newBytes > free - reserve) {
            throw new IOException("Not enough space: needs " + FileUtil.humanSize(newBytes) + ", "
                    + FileUtil.humanSize(Math.max(0, free - reserve)) + " usable (keeping " + cfg.reserveFreeMb + " MB free)");
        }
        if (cfg.maxDrivekraftMb > 0) {
            Optional<UsbDrive> drive = DriveScanner.driveFor(target);
            if (drive.isPresent()) {
                long used = drive.get().usedByDrivekraft();
                long after = used - oldBytes + newBytes;
                if (after > cfg.maxDrivekraftMb * MB) {
                    throw new IOException("Drivekraft folder limit reached (" + cfg.maxDrivekraftMb + " MB). Raise it in Settings or delete old worlds/backups");
                }
            }
        }
    }
}
