package com.drivekraft.tools;

import com.drivekraft.drive.UsbDrive;
import com.drivekraft.remote.RemoteClient;
import com.drivekraft.remote.SyncQueue;
import com.drivekraft.session.SpaceGuard;
import com.drivekraft.world.DrivekraftArchive;
import com.drivekraft.world.FileUtil;
import com.drivekraft.world.WorldManifest;
import com.drivekraft.world.WorldRef;
import net.minecraft.SharedConstants;
import net.minecraft.client.MinecraftClient;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtSizeTracker;
import net.minecraft.text.Text;
import net.minecraft.world.level.storage.LevelStorage;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

/** The actions behind the Tools menu. All of them run on a background thread. */
public final class WorldTools {
    private WorldTools() {}

    /** Checks that a world can be read: level.dat parses, region files are well formed, archives pass CRC checks. */
    public static String verify(WorldRef world, Progress progress) throws IOException {
        progress.update(Text.translatable("drivekraft.progress.verifying"), -1);
        return switch (world.kind) {
            case ARCHIVE -> DrivekraftArchive.verify(world.path);
            case USB_FOLDER, UNSYNCED -> verifyFolder(world.path);
            case SERVER -> throw new IOException("Download the world to check it");
        };
    }

    public static String verifyFolder(Path dir) throws IOException {
        NbtCompound level = NbtIo.readCompressed(dir.resolve("level.dat"), NbtSizeTracker.ofUnlimitedBytes());
        if (!level.contains("Data")) throw new IOException("level.dat has no Data section");
        int regions = 0;
        int bad = 0;
        try (Stream<Path> s = Files.walk(dir)) {
            for (Path p : s.filter(f -> f.toString().endsWith(".mca")).toList()) {
                regions++;
                long size = Files.size(p);
                // region files are a 8 KiB header followed by 4 KiB sectors (empty files are fine)
                if (size != 0 && (size < 8192 || size % 4096 != 0)) bad++;
            }
        }
        if (bad > 0) throw new IOException(bad + " of " + regions + " region files look damaged");
        return "level.dat OK, " + regions + " region files OK, " + FileUtil.humanSize(FileUtil.size(dir));
    }

    /** Folder world -> single .drivekraft file on the same drive (the folder is removed afterwards). */
    public static Path folderToArchive(WorldRef world, Progress progress) throws IOException {
        Path out = FileUtil.unique(world.drive.folder(), FileUtil.safeName(world.name), ".drivekraft");
        long size = FileUtil.size(world.path);
        SpaceGuard.check(out, size, 0);
        WorldManifest m = world.manifest != null ? world.manifest : WorldManifest.forFolder(world.path);
        m.name = world.name;
        DrivekraftArchive.pack(world.path, m, out, progress.bytes(Text.translatable("drivekraft.progress.packing"), size));
        DrivekraftArchive.verify(out);
        FileUtil.deleteTree(world.path);
        return out;
    }

    /** .drivekraft file -> world folder in {@code Drivekraft/worlds} (the file is removed afterwards). */
    public static Path archiveToFolder(WorldRef world, Progress progress) throws IOException {
        UsbDrive drive = world.drive;
        if (drive == null) throw new IOException("This file is not on a drive");
        Files.createDirectories(drive.worldsDir());
        Path dest = FileUtil.unique(drive.worldsDir(), FileUtil.safeName(world.name), "");
        SpaceGuard.check(dest, world.manifest.sizeBytes, 0);
        Path dir = DrivekraftArchive.unpack(world.path, drive.worldsDir(), dest.getFileName().toString(),
                progress.bytes(Text.translatable("drivekraft.progress.unpacking"), world.manifest.sizeBytes));
        WorldManifest m = world.manifest.copy();
        m.folder = dir.getFileName().toString();
        m.writeTo(dir);
        Files.delete(world.path);
        return dir;
    }

    /** Copies a Drivekraft world into the normal singleplayer world list on this computer. */
    public static Path copyToComputer(WorldRef world, Progress progress) throws IOException {
        Path saves = MinecraftClient.getInstance().getLevelStorage().getSavesDirectory();
        Path dest = FileUtil.unique(saves, FileUtil.safeName(world.name), "");
        switch (world.kind) {
            case USB_FOLDER, UNSYNCED -> {
                FileUtil.copyTree(world.path, dest, progress.bytes(Text.translatable("drivekraft.progress.copying"), FileUtil.size(world.path)));
                Files.deleteIfExists(dest.resolve(WorldManifest.FILE));
            }
            case ARCHIVE -> DrivekraftArchive.unpack(world.path, saves, dest.getFileName().toString(),
                    progress.bytes(Text.translatable("drivekraft.progress.unpacking"), world.manifest.sizeBytes));
            case SERVER -> {
                Path tmp = Files.createTempFile("drivekraft", ".drivekraft");
                try {
                    progress.update(Text.translatable("drivekraft.progress.downloading"), -1);
                    RemoteClient.fromConfig().download(world.id, tmp);
                    DrivekraftArchive.unpack(tmp, saves, dest.getFileName().toString(), progress.bytes(Text.translatable("drivekraft.progress.unpacking"), 0));
                } catch (InterruptedException e) {
                    throw new IOException(e);
                } finally {
                    Files.deleteIfExists(tmp);
                }
            }
        }
        return dest;
    }

    /** Copies (or moves) a world from this computer to a drive, as a folder or as a .drivekraft file. */
    public static Path importLocal(Path localWorld, String displayName, UsbDrive drive, boolean asArchive, boolean move, Progress progress) throws IOException {
        long size = FileUtil.size(localWorld);
        WorldManifest m = new WorldManifest();
        m.name = displayName;
        m.minecraftVersion = SharedConstants.getGameVersion().getName();
        m.lastPlayed = localWorld.resolve("level.dat").toFile().lastModified();
        Path result;
        if (asArchive) {
            result = FileUtil.unique(drive.folder(), FileUtil.safeName(displayName), ".drivekraft");
            SpaceGuard.check(result, size, 0);
            DrivekraftArchive.pack(localWorld, m, result, progress.bytes(Text.translatable("drivekraft.progress.packing"), size));
        } else {
            Files.createDirectories(drive.worldsDir());
            result = FileUtil.unique(drive.worldsDir(), localWorld.getFileName().toString(), "");
            SpaceGuard.check(result, size, 0);
            Path tmp = result.resolveSibling(result.getFileName() + ".drivekraft-tmp");
            FileUtil.copyTree(localWorld, tmp, progress.bytes(Text.translatable("drivekraft.progress.saving_to_usb"), size));
            m.folder = result.getFileName().toString();
            m.writeTo(tmp);
            Files.move(tmp, result);
        }
        if (move) FileUtil.deleteTree(localWorld);
        return result;
    }

    /** Packs a world from this computer into a .drivekraft file anywhere (no drive needed). */
    public static void exportLocal(Path localWorld, String displayName, Path out, Progress progress) throws IOException {
        WorldManifest m = new WorldManifest();
        m.name = displayName;
        m.minecraftVersion = SharedConstants.getGameVersion().getName();
        m.lastPlayed = localWorld.resolve("level.dat").toFile().lastModified();
        long size = FileUtil.size(localWorld);
        SpaceGuard.check(out, size, 0);
        DrivekraftArchive.pack(localWorld, m, out, progress.bytes(Text.translatable("drivekraft.progress.packing"), size));
    }

    /** Exports any world to a .drivekraft file at a path the player picked. */
    public static void exportArchive(WorldRef world, Path out, Progress progress) throws IOException {
        switch (world.kind) {
            case ARCHIVE -> Files.copy(world.path, out, StandardCopyOption.REPLACE_EXISTING);
            case USB_FOLDER, UNSYNCED -> {
                WorldManifest m = world.manifest != null ? world.manifest : WorldManifest.forFolder(world.path);
                DrivekraftArchive.pack(world.path, m, out, progress.bytes(Text.translatable("drivekraft.progress.packing"), FileUtil.size(world.path)));
            }
            case SERVER -> {
                try {
                    progress.update(Text.translatable("drivekraft.progress.downloading"), -1);
                    RemoteClient.fromConfig().download(world.id, out);
                } catch (InterruptedException e) {
                    throw new IOException(e);
                }
            }
        }
    }

    /** Sends a world from a drive to your server (a new server world, the drive copy stays). */
    public static void uploadToServer(WorldRef world, Progress progress) throws IOException {
        String id = UUID.randomUUID().toString();
        Path out = SyncQueue.fileFor(id);
        WorldManifest m = world.manifest != null ? world.manifest.copy() : new WorldManifest();
        m.id = id;
        m.name = world.name;
        if (world.kind == WorldRef.Kind.ARCHIVE) {
            Files.copy(world.path, out, StandardCopyOption.REPLACE_EXISTING);
        } else {
            DrivekraftArchive.pack(world.path, m, out, progress.bytes(Text.translatable("drivekraft.progress.packing"), FileUtil.size(world.path)));
        }
        SyncQueue.enqueue(id, world.name, "");
    }

    /** Copies a server world to a drive as a .drivekraft file. */
    public static Path downloadToDrive(WorldRef world, UsbDrive drive, Progress progress) throws IOException {
        Files.createDirectories(drive.folder());
        Path out = FileUtil.unique(drive.folder(), FileUtil.safeName(world.name), ".drivekraft");
        SpaceGuard.check(out, Math.max(0, world.sizeBytes), 0);
        try {
            progress.update(Text.translatable("drivekraft.progress.downloading"), -1);
            RemoteClient.fromConfig().download(world.id, out);
        } catch (InterruptedException e) {
            throw new IOException(e);
        }
        return out;
    }

    public static void deleteFromServer(WorldRef world) throws IOException {
        try {
            RemoteClient.fromConfig().delete(world.id);
        } catch (InterruptedException e) {
            throw new IOException(e);
        }
    }

    public static void rename(WorldRef world, String newName) throws IOException {
        switch (world.kind) {
            case USB_FOLDER -> {
                LevelStorage storage = LevelStorage.create(world.path.getParent());
                try (LevelStorage.Session s = storage.createSessionWithoutSymlinkCheck(world.path.getFileName().toString())) {
                    s.save(newName);
                }
                WorldManifest m = WorldManifest.forFolder(world.path);
                m.name = newName;
                m.writeTo(world.path);
            }
            case ARCHIVE -> {
                WorldManifest m = world.manifest.copy();
                m.name = newName;
                try (FileSystem zip = FileSystems.newFileSystem(URI.create("jar:" + world.path.toUri()), Map.of())) {
                    Files.writeString(zip.getPath(WorldManifest.FILE), m.toJson(), StandardCharsets.UTF_8);
                }
                Path renamed = FileUtil.unique(world.path.getParent(), FileUtil.safeName(newName), ".drivekraft");
                Files.move(world.path, renamed);
            }
            default -> throw new IOException("This world cannot be renamed here");
        }
    }

    public static void delete(WorldRef world) throws IOException {
        switch (world.kind) {
            case USB_FOLDER -> FileUtil.deleteTree(world.path);
            case ARCHIVE -> Files.delete(world.path);
            case SERVER -> deleteFromServer(world);
            case UNSYNCED -> com.drivekraft.session.SessionManager.discard(world.record);
        }
    }

    /** Cheap check used before writing: is the drive still there and writable? */
    public static void testWritable(UsbDrive drive) throws IOException {
        Files.createDirectories(drive.folder());
        Path probe = drive.folder().resolve(".write-test");
        Files.writeString(probe, "ok");
        try (InputStream in = Files.newInputStream(probe)) {
            in.readAllBytes();
        }
        Files.delete(probe);
    }
}
