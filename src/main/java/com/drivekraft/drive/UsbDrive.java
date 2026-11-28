package com.drivekraft.drive;

import com.drivekraft.Drivekraft;
import com.drivekraft.world.FileUtil;

import java.nio.file.Files;
import java.nio.file.Path;

/** A removable drive (or a folder the user told us to treat like one). */
public record UsbDrive(Path root, String label, boolean custom) {

    /** The only folder Drivekraft writes to on this drive. Everything else on the drive is left alone. */
    public Path folder() {
        return root.resolve(Drivekraft.USB_FOLDER);
    }

    public Path worldsDir() {
        return folder().resolve(Drivekraft.USB_WORLDS);
    }

    public Path backupsDir() {
        return folder().resolve(Drivekraft.USB_BACKUPS);
    }

    public boolean present() {
        return Files.isDirectory(root);
    }

    public long freeBytes() {
        return root.toFile().getUsableSpace();
    }

    public long totalBytes() {
        return root.toFile().getTotalSpace();
    }

    /** Bytes used by Drivekraft on this drive. */
    public long usedByDrivekraft() {
        return FileUtil.size(folder());
    }

    public boolean contains(Path p) {
        return p.toAbsolutePath().normalize().startsWith(root.toAbsolutePath().normalize());
    }

    public String summary() {
        return label + " - " + FileUtil.humanSize(freeBytes()) + " free of " + FileUtil.humanSize(totalBytes());
    }
}
