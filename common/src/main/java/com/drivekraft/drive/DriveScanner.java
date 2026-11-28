package com.drivekraft.drive;

import com.drivekraft.Drivekraft;
import com.drivekraft.config.DrivekraftConfig;

import java.io.File;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Stream;

/** Finds plugged in USB drives on Windows, macOS and Linux. */
public final class DriveScanner {
    private static final Set<String> REMOVABLE_FS = Set.of("vfat", "exfat", "ntfs", "ntfs3", "fuseblk", "msdos", "hfsplus", "apfs", "udf");

    private DriveScanner() {}

    public static List<UsbDrive> scan() {
        Map<Path, UsbDrive> found = new LinkedHashMap<>();
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        try {
            if (os.contains("win")) scanWindows(found);
            else if (os.contains("mac")) scanMac(found);
            else scanLinux(found);
        } catch (Exception e) {
            Drivekraft.LOG.warn("Drive scan failed", e);
        }
        for (String extra : DrivekraftConfig.get().extraDrives) {
            if (extra == null || extra.isBlank()) continue;
            Path p = Paths.get(extra.trim()).toAbsolutePath().normalize();
            if (Files.isDirectory(p)) {
                found.putIfAbsent(p, new UsbDrive(p, p.getFileName() == null ? p.toString() : p.getFileName().toString(), true));
            }
        }
        return new ArrayList<>(found.values());
    }

    /** The drive a path is on, if it is on one we know about. */
    public static Optional<UsbDrive> driveFor(Path path) {
        return scan().stream().filter(d -> d.contains(path)).max(Comparator.comparingInt(d -> d.root().getNameCount()));
    }

    private static void scanWindows(Map<Path, UsbDrive> out) {
        boolean showAll = DrivekraftConfig.get().showAllDrives;
        String systemDrive = Objects.requireNonNullElse(System.getenv("SystemDrive"), "C:").toUpperCase(Locale.ROOT);
        for (File rootFile : File.listRoots()) {
            Path root = rootFile.toPath();
            String letter = root.toString().replace("\\", "");
            if (letter.equalsIgnoreCase(systemDrive)) continue;
            try {
                FileStore store = Files.getFileStore(root);
                boolean removable = Boolean.TRUE.equals(store.getAttribute("volume:isRemovable"));
                boolean cdrom = Boolean.TRUE.equals(store.getAttribute("volume:isCdrom"));
                if (cdrom || (!removable && !showAll)) continue;
                String name = store.name() == null || store.name().isBlank() ? "USB Drive" : store.name();
                out.put(root, new UsbDrive(root, name + " (" + letter + ")", false));
            } catch (Exception ignored) {
                // empty card reader slot etc.
            }
        }
    }

    private static void scanMac(Map<Path, UsbDrive> out) throws Exception {
        Path volumes = Paths.get("/Volumes");
        if (!Files.isDirectory(volumes)) return;
        try (Stream<Path> s = Files.list(volumes)) {
            for (Path p : s.toList()) {
                // The boot disk shows up as a symlink to "/".
                if (Files.isSymbolicLink(p) || !Files.isDirectory(p)) continue;
                try {
                    if (p.toRealPath().toString().equals("/")) continue;
                } catch (Exception e) {
                    continue;
                }
                String n = p.getFileName().toString();
                if (n.startsWith(".") || n.equals("Recovery") || n.equals("Preboot") || n.equals("VM") || n.equals("Data")) continue;
                out.put(p, new UsbDrive(p, n, false));
            }
        }
    }

    private static void scanLinux(Map<Path, UsbDrive> out) throws Exception {
        Path mounts = Paths.get("/proc/mounts");
        if (!Files.exists(mounts)) return;
        for (String line : Files.readAllLines(mounts)) {
            String[] parts = line.split(" ");
            if (parts.length < 3) continue;
            String mountPoint = parts[1].replace("\\040", " ").replace("\\011", "\t");
            String fs = parts[2];
            boolean userMedia = mountPoint.startsWith("/media/") || mountPoint.startsWith("/run/media/");
            boolean mnt = mountPoint.startsWith("/mnt/") && REMOVABLE_FS.contains(fs) && !mountPoint.startsWith("/mnt/wsl");
            if (!userMedia && !mnt) continue;
            Path p = Paths.get(mountPoint);
            if (Files.isDirectory(p)) out.put(p, new UsbDrive(p, p.getFileName().toString(), false));
        }
    }
}
