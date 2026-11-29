package com.drivekraft.world;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.Set;
import java.util.function.LongConsumer;
import java.util.stream.Stream;

public final class FileUtil {
    /** Files never copied or archived: lock files and OS junk. */
    public static final Set<String> SKIP = Set.of("session.lock", ".DS_Store", "Thumbs.db", "desktop.ini");

    private FileUtil() {}

    public static boolean skip(Path file) {
        return SKIP.contains(file.getFileName().toString());
    }

    public static long size(Path path) {
        if (!Files.exists(path)) return 0;
        if (Files.isRegularFile(path)) {
            try {
                return Files.size(path);
            } catch (IOException e) {
                return 0;
            }
        }
        long[] total = {0};
        try {
            Files.walkFileTree(path, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    total[0] += attrs.size();
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException exc) {
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException ignored) {
        }
        return total[0];
    }

    /** Copies a folder tree, skipping lock files. {@code progress} receives bytes copied so far. */
    public static void copyTree(Path from, Path to, LongConsumer progress) throws IOException {
        long[] done = {0};
        Files.walkFileTree(from, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                Files.createDirectories(to.resolve(from.relativize(dir).toString()));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                // never follow links: a world folder must not smuggle in files from elsewhere on the computer
                if (!skip(file) && attrs.isRegularFile() && !attrs.isSymbolicLink()) {
                    Files.copy(file, to.resolve(from.relativize(file).toString()),
                            StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES, LinkOption.NOFOLLOW_LINKS);
                    done[0] += attrs.size();
                    if (progress != null) progress.accept(done[0]);
                }
                return FileVisitResult.CONTINUE;
            }
        });
    }

    public static void deleteTree(Path path) throws IOException {
        if (!Files.exists(path, LinkOption.NOFOLLOW_LINKS)) return;
        try (Stream<Path> walk = Files.walk(path)) {
            for (Path p : walk.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(p);
            }
        }
    }

    public static void deleteQuietly(Path path) {
        try {
            deleteTree(path);
        } catch (IOException ignored) {
        }
    }

    /**
     * Replaces {@code target} with the folder {@code fresh} as safely as a plain file system allows:
     * the old copy is kept until the new one is fully in place.
     */
    public static void swapFolder(Path fresh, Path target) throws IOException {
        Path old = target.resolveSibling(target.getFileName() + ".old");
        deleteTree(old);
        if (Files.exists(target)) Files.move(target, old);
        try {
            Files.move(fresh, target);
        } catch (IOException e) {
            if (Files.exists(old) && !Files.exists(target)) Files.move(old, target);
            throw e;
        }
        deleteTree(old);
    }

    /** Moves a finished temp file over the target, atomically when the file system can. */
    public static void replaceFile(Path temp, Path target) throws IOException {
        try {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public static String sha256(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[1 << 16];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            return HexFormat.of().formatHex(md.digest());
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }

    /** Makes a string safe to use as a file or folder name on every OS (and in shells or dialogs). */
    public static String safeName(String name) {
        String s = name.replaceAll("[^\\p{L}\\p{N} ._()+-]", "_").replace("..", "_").trim();
        while (s.endsWith(".")) s = s.substring(0, s.length() - 1);
        if (s.isEmpty()) s = "World";
        if (s.length() > 64) s = s.substring(0, 64);
        // names Windows refuses to create
        if (s.matches("(?i)(CON|PRN|AUX|NUL|COM[0-9]|LPT[0-9])(\\..*)?")) s = "_" + s;
        return s;
    }

    /** Restricts a file to its owner (macOS/Linux); used for files holding the server token. */
    public static void restrictToOwner(Path file) {
        try {
            if (file.getFileSystem().supportedFileAttributeViews().contains("posix")) {
                Files.setPosixFilePermissions(file, java.nio.file.attribute.PosixFilePermissions.fromString("rw-------"));
            }
        } catch (IOException | UnsupportedOperationException ignored) {
        }
    }

    /** Returns a child of {@code dir} named {@code base}, adding " (2)", " (3)"... if it is taken. */
    public static Path unique(Path dir, String base, String suffix) {
        Path p = dir.resolve(base + suffix);
        for (int i = 2; Files.exists(p); i++) p = dir.resolve(base + " (" + i + ")" + suffix);
        return p;
    }

    public static String humanSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double v = bytes;
        String[] units = {"KB", "MB", "GB", "TB"};
        int i = -1;
        do {
            v /= 1024;
            i++;
        } while (v >= 1024 && i < units.length - 1);
        return String.format(v >= 100 ? "%.0f %s" : "%.1f %s", v, units[i]);
    }
}
