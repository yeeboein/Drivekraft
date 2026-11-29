package com.drivekraft.world;

import com.drivekraft.Drivekraft;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.function.LongConsumer;
import java.util.zip.*;

/**
 * The {@code .drivekraft} file format: a zip archive holding everything about a world.
 * <pre>
 *   drivekraft.json   manifest (id, name, version, play mode ...)
 *   icon.png          world icon, for fast listing without unpacking
 *   world/...         the complete Minecraft world folder
 * </pre>
 */
public final class DrivekraftArchive {
    public static final String ICON = "icon.png";

    private DrivekraftArchive() {}

    public static boolean isArchive(Path file) {
        return file.getFileName().toString().toLowerCase().endsWith(Drivekraft.EXTENSION) && Files.isRegularFile(file);
    }

    /** Packs a world folder into {@code out}. The old file is only replaced once the new one is complete. */
    public static void pack(Path worldDir, WorldManifest manifest, Path out, LongConsumer progress) throws IOException {
        WorldManifest m = manifest.copy();
        m.folder = "world";
        m.sizeBytes = FileUtil.size(worldDir);
        Files.createDirectories(out.toAbsolutePath().getParent());
        Path tmp = out.resolveSibling(out.getFileName() + ".tmp");
        long[] done = {0};
        try (ZipOutputStream zip = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp), 1 << 16))) {
            zip.setLevel(Deflater.BEST_SPEED);
            zip.putNextEntry(new ZipEntry(WorldManifest.FILE));
            zip.write(m.toJson().getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
            Path icon = worldDir.resolve("icon.png");
            if (Files.isRegularFile(icon, LinkOption.NOFOLLOW_LINKS)) {
                zip.putNextEntry(new ZipEntry(ICON));
                Files.copy(icon, zip);
                zip.closeEntry();
            }
            Files.walkFileTree(worldDir, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                    String rel = worldDir.relativize(dir).toString().replace('\\', '/');
                    zip.putNextEntry(new ZipEntry(rel.isEmpty() ? "world/" : "world/" + rel + "/"));
                    zip.closeEntry();
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                    // only real files: a symlink in a world folder must never pull other files into the archive
                    if (FileUtil.skip(file) || !attrs.isRegularFile() || attrs.isSymbolicLink()) return FileVisitResult.CONTINUE;
                    String rel = worldDir.relativize(file).toString().replace('\\', '/');
                    ZipEntry e = new ZipEntry("world/" + rel);
                    e.setTime(attrs.lastModifiedTime().toMillis());
                    zip.putNextEntry(e);
                    Files.copy(file, zip);
                    zip.closeEntry();
                    done[0] += attrs.size();
                    if (progress != null) progress.accept(done[0]);
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            Files.deleteIfExists(tmp);
            throw e;
        }
        FileUtil.replaceFile(tmp, out);
    }

    /** Reads only the manifest. Returns null for files that are not valid Drivekraft archives. */
    public static WorldManifest readManifest(Path file) {
        try (ZipFile zip = new ZipFile(file.toFile())) {
            ZipEntry e = zip.getEntry(WorldManifest.FILE);
            if (e == null) return null;
            try (InputStream in = zip.getInputStream(e)) {
                byte[] data = in.readNBytes(256 * 1024); // a manifest is a few hundred bytes
                return WorldManifest.fromJson(new String(data, StandardCharsets.UTF_8));
            }
        } catch (Exception e) {
            return null;
        }
    }

    public static byte[] readIcon(Path file) {
        try (ZipFile zip = new ZipFile(file.toFile())) {
            ZipEntry e = zip.getEntry(ICON);
            if (e == null || e.getSize() > 1_000_000) return null;
            try (InputStream in = zip.getInputStream(e)) {
                return in.readAllBytes();
            }
        } catch (Exception e) {
            return null;
        }
    }

    /** Safety limits for archives from other people. */
    static final int MAX_ENTRIES = 200_000;
    static final long MAX_BYTES = 64L * 1024 * 1024 * 1024;

    /**
     * Unpacks the world into {@code destParent/folderName}. Returns the world folder.
     * Entries that would escape the destination are rejected, and unpacking stops before an archive
     * (for example a "zip bomb") could fill the disk.
     */
    public static Path unpack(Path file, Path destParent, String folderName, LongConsumer progress) throws IOException {
        Path worldDir = destParent.resolve(folderName).normalize();
        if (!worldDir.startsWith(destParent.normalize())) throw new IOException("Bad world folder name");
        FileUtil.deleteTree(worldDir);
        Files.createDirectories(worldDir);
        long reserve = Math.max(0, com.drivekraft.config.DrivekraftConfig.get().reserveFreeMb) * 1024L * 1024L;
        long budget = Math.min(MAX_BYTES, worldDir.toFile().getUsableSpace() - reserve);
        int entries = 0;
        long done = 0;
        boolean sawLevel = false;
        try (ZipInputStream zip = new ZipInputStream(new BufferedInputStream(Files.newInputStream(file), 1 << 16))) {
            ZipEntry e;
            while ((e = zip.getNextEntry()) != null) {
                String name = e.getName().replace('\\', '/');
                if (!name.startsWith("world/")) continue;
                String rel = name.substring("world/".length());
                if (rel.isEmpty()) continue;
                Path target = worldDir.resolve(rel).normalize();
                if (!target.startsWith(worldDir)) throw new IOException("Unsafe path in archive: " + name);
                if (e.isDirectory()) {
                    Files.createDirectories(target);
                    continue;
                }
                if (++entries > MAX_ENTRIES) throw new IOException("Archive has too many files");
                Files.createDirectories(target.getParent());
                done += copyLimited(zip, target, budget - done);
                if (e.getTime() > 0) Files.setLastModifiedTime(target, java.nio.file.attribute.FileTime.fromMillis(e.getTime()));
                if (rel.equals("level.dat")) sawLevel = true;
                if (progress != null) progress.accept(done);
            }
        }
        if (!sawLevel) throw new IOException("Archive does not contain a world (level.dat missing)");
        return worldDir;
    }

    /** Copies one entry, refusing to write more than {@code allowed} bytes. Returns the bytes written. */
    private static long copyLimited(InputStream in, Path target, long allowed) throws IOException {
        long n = 0;
        byte[] buf = new byte[1 << 16];
        try (OutputStream out = Files.newOutputStream(target)) {
            int r;
            while ((r = in.read(buf)) > 0) {
                n += r;
                if (n > allowed) throw new IOException("Not enough space to unpack this world (or the archive is damaged)");
                out.write(buf, 0, r);
            }
        } catch (IOException e) {
            Files.deleteIfExists(target);
            throw e;
        }
        return n;
    }

    /** Reads every entry (checking CRCs) and makes sure the world data is there. Returns a report line. */
    public static String verify(Path file) throws IOException {
        int files = 0;
        long bytes = 0;
        boolean level = false;
        boolean manifest = false;
        byte[] buf = new byte[1 << 16];
        try (ZipInputStream zip = new ZipInputStream(new BufferedInputStream(Files.newInputStream(file), 1 << 16))) {
            ZipEntry e;
            while ((e = zip.getNextEntry()) != null) {
                int n;
                while ((n = zip.read(buf)) > 0) bytes += n; // throws ZipException on a CRC mismatch
                if (e.getName().equals("world/level.dat")) level = true;
                if (e.getName().equals(WorldManifest.FILE)) manifest = true;
                if (!e.isDirectory()) files++;
            }
        }
        if (!manifest) throw new IOException("drivekraft.json is missing");
        if (!level) throw new IOException("world/level.dat is missing");
        return files + " files, " + FileUtil.humanSize(bytes) + " - all checksums OK";
    }
}
