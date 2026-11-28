package com.drivekraft.world;

import com.drivekraft.Drivekraft;
import com.drivekraft.drive.DriveScanner;
import com.drivekraft.drive.UsbDrive;
import com.drivekraft.session.SessionManager;
import com.drivekraft.session.SessionRecord;
import net.minecraft.world.level.storage.LevelStorage;
import net.minecraft.world.level.storage.LevelSummary;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

/**
 * Finds Drivekraft worlds. Only two places on a drive are looked at: the {@code Drivekraft} folder and
 * {@code .drivekraft} files sitting in the top level of the drive. Nothing else on the drive is read.
 */
public final class WorldIndex {
    private WorldIndex() {}

    public record Result(List<UsbDrive> drives, List<WorldRef> worlds) {}

    public static Result scanLocal() {
        List<UsbDrive> drives = DriveScanner.scan();
        List<WorldRef> worlds = new ArrayList<>();
        for (SessionRecord r : SessionManager.unsyncedRecords()) worlds.add(WorldRef.unsynced(r));
        for (UsbDrive drive : drives) {
            worlds.addAll(scanFolders(drive));
            worlds.addAll(scanArchives(drive, drive.folder()));
            worlds.addAll(scanArchives(drive, drive.root()));
        }
        return new Result(drives, worlds);
    }

    private static List<WorldRef> scanFolders(UsbDrive drive) {
        Path dir = drive.worldsDir();
        if (!Files.isDirectory(dir)) return List.of();
        Map<String, LevelSummary> summaries = new HashMap<>();
        try {
            LevelStorage storage = LevelStorage.create(dir);
            for (LevelSummary s : storage.loadSummaries(storage.getLevelList()).join()) summaries.put(s.getName(), s);
        } catch (Exception e) {
            Drivekraft.LOG.warn("Could not read worlds on {}", drive.label(), e);
        }
        List<WorldRef> out = new ArrayList<>();
        try (Stream<Path> s = Files.list(dir)) {
            for (Path world : s.filter(p -> Files.isRegularFile(p.resolve("level.dat"))).toList()) {
                WorldManifest m = WorldManifest.forFolder(world);
                if (!Files.exists(world.resolve(WorldManifest.FILE))) {
                    try {
                        m.writeTo(world); // gives the world a stable id for backups and settings
                    } catch (Exception ignored) {
                    }
                }
                out.add(WorldRef.folder(drive, world, m, summaries.get(world.getFileName().toString())));
            }
        } catch (Exception e) {
            Drivekraft.LOG.warn("Could not list {}", dir, e);
        }
        return out;
    }

    private static List<WorldRef> scanArchives(UsbDrive drive, Path dir) {
        if (!Files.isDirectory(dir)) return List.of();
        List<WorldRef> out = new ArrayList<>();
        try (Stream<Path> s = Files.list(dir)) {
            for (Path f : s.filter(DrivekraftArchive::isArchive).toList()) {
                WorldManifest m = DrivekraftArchive.readManifest(f);
                if (m != null) out.add(WorldRef.archive(drive, f, m));
            }
        } catch (Exception e) {
            Drivekraft.LOG.warn("Could not list {}", dir, e);
        }
        return out;
    }

    /** Builds an entry for a .drivekraft file opened from anywhere (double click / drag and drop). */
    public static Optional<WorldRef> forArchive(Path file) {
        WorldManifest m = DrivekraftArchive.readManifest(file);
        if (m == null) return Optional.empty();
        return Optional.of(WorldRef.archive(DriveScanner.driveFor(file).orElse(null), file, m));
    }
}
