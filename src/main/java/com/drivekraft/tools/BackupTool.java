package com.drivekraft.tools;

import com.drivekraft.config.DrivekraftConfig;
import com.drivekraft.remote.SyncQueue;
import com.drivekraft.session.SpaceGuard;
import com.drivekraft.world.DrivekraftArchive;
import com.drivekraft.world.FileUtil;
import com.drivekraft.world.WorldManifest;
import com.drivekraft.world.WorldRef;
import net.minecraft.text.Text;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/** Timestamped .drivekraft snapshots in {@code <drive>/Drivekraft/backups/<world id>/}. */
public final class BackupTool {
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    private BackupTool() {}

    public static Path backupDir(WorldRef world) throws IOException {
        if (world.drive == null) throw new IOException("Backups are only available for worlds on a drive");
        return world.drive.backupsDir().resolve(SyncQueue.safeId(world.id));
    }

    public static Path backup(WorldRef world, Progress progress) throws IOException {
        Path dir = backupDir(world);
        Files.createDirectories(dir);
        Path out = dir.resolve(FileUtil.safeName(world.name) + " " + LocalDateTime.now().format(STAMP) + ".drivekraft");
        switch (world.kind) {
            case USB_FOLDER -> {
                long size = FileUtil.size(world.path);
                SpaceGuard.check(out, size, 0);
                WorldManifest m = world.manifest != null ? world.manifest : WorldManifest.forFolder(world.path);
                DrivekraftArchive.pack(world.path, m, out, progress.bytes(Text.translatable("drivekraft.progress.backing_up"), size));
            }
            case ARCHIVE -> {
                SpaceGuard.check(out, Files.size(world.path), 0);
                progress.update(Text.translatable("drivekraft.progress.backing_up"), -1);
                Files.copy(world.path, out);
            }
            default -> throw new IOException("This world cannot be backed up here");
        }
        prune(dir);
        return out;
    }

    public static List<Path> list(WorldRef world) {
        try {
            Path dir = backupDir(world);
            if (!Files.isDirectory(dir)) return List.of();
            try (Stream<Path> s = Files.list(dir)) {
                return s.filter(DrivekraftArchive::isArchive)
                        .sorted(Comparator.comparing((Path p) -> p.toFile().lastModified()).reversed())
                        .toList();
            }
        } catch (IOException e) {
            return List.of();
        }
    }

    private static void prune(Path dir) throws IOException {
        int keep = Math.max(1, DrivekraftConfig.get().backupsToKeep);
        List<Path> all;
        try (Stream<Path> s = Files.list(dir)) {
            all = s.filter(DrivekraftArchive::isArchive)
                    .sorted(Comparator.comparing((Path p) -> p.toFile().lastModified()).reversed())
                    .toList();
        }
        for (int i = keep; i < all.size(); i++) Files.deleteIfExists(all.get(i));
    }

    /** Puts a backup back in place of the world. The current state is backed up first, just in case. */
    public static void restore(WorldRef world, Path backup, Progress progress) throws IOException {
        DrivekraftArchive.verify(backup);
        backup(world, progress);
        switch (world.kind) {
            case USB_FOLDER -> {
                Path tmpParent = world.path.resolveSibling(world.path.getFileName() + ".restore-tmp");
                FileUtil.deleteTree(tmpParent);
                WorldManifest m = DrivekraftArchive.readManifest(backup);
                Path fresh = DrivekraftArchive.unpack(backup, tmpParent, "world",
                        progress.bytes(Text.translatable("drivekraft.progress.restoring"), m == null ? 0 : m.sizeBytes));
                if (m != null) {
                    m.folder = world.path.getFileName().toString();
                    m.writeTo(fresh);
                }
                FileUtil.swapFolder(fresh, world.path);
                FileUtil.deleteTree(tmpParent);
            }
            case ARCHIVE -> {
                Path tmp = world.path.resolveSibling(world.path.getFileName() + ".tmp");
                Files.copy(backup, tmp, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                FileUtil.replaceFile(tmp, world.path);
            }
            default -> throw new IOException("Cannot restore this kind of world");
        }
    }
}
