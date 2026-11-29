package com.drivekraft.session;

import com.drivekraft.Drivekraft;
import com.drivekraft.config.DrivekraftConfig;
import com.drivekraft.config.PlayMode;
import com.drivekraft.drive.UsbDrive;
import com.drivekraft.remote.RemoteClient;
import com.drivekraft.remote.SyncQueue;
import com.drivekraft.tools.BackupTool;
import com.drivekraft.tools.Notify;
import com.drivekraft.tools.Progress;
import com.drivekraft.world.DrivekraftArchive;
import com.drivekraft.world.FileUtil;
import com.drivekraft.world.WorldManifest;
import com.drivekraft.world.WorldRef;
import com.drivekraft.platform.Platform;
import com.drivekraft.platform.ServerHandle;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * Runs a Drivekraft world from start to finish: prepares it (copy / unpack / download), hands Minecraft a
 * saves folder that points at the drive or the staging folder, saves it back periodically and writes it
 * back to the drive or server when the world is closed. Version specific code calls the {@code on...}
 * hooks from Minecraft's events.
 */
public final class SessionManager {
    private static volatile SessionRecord current;
    private static volatile Object currentServer;
    private static volatile UsbDrive currentDrive;
    private static volatile UsbDrive pendingNewWorldDrive;
    private static volatile boolean autoSyncRunning;
    private static long ticksSinceSync;
    private static boolean warnedUnplugged;

    private SessionManager() {}

    // ------------------------------------------------------------------------------------------ state

    public static SessionRecord current() {
        return current;
    }

    public static UsbDrive currentDrive() {
        return currentDrive;
    }

    public static boolean busy() {
        return current != null;
    }

    /** "Create New on USB": the next world created with the vanilla create screen is moved to this drive. */
    public static void armNewWorld(UsbDrive drive) {
        pendingNewWorldDrive = drive;
    }

    public static void disarmNewWorld() {
        pendingNewWorldDrive = null;
    }

    // ------------------------------------------------------------------------------------ preparation

    /** The result of {@link #prepare}: what to hand to Minecraft's world loader. */
    public record Prepared(SessionRecord record, UsbDrive drive) {
        /** The folder to give Minecraft as its saves folder; the world is {@code record.folderName} inside it. */
        public Path savesDir() {
            return Paths.get(record.stagingDir);
        }
    }

    /** Gets a world ready to be played. Runs on a background thread. */
    public static Prepared prepare(WorldRef world, PlayMode mode, Progress progress) throws Exception {
        if (DrivekraftConfig.get().backupOnOpen && world.onUsb()) {
            BackupTool.backup(world, progress);
        }
        SessionRecord r = new SessionRecord();
        r.sessionId = UUID.randomUUID().toString();
        r.manifest = world.manifest != null ? world.manifest.copy() : new WorldManifest();
        r.manifest.name = world.name;
        r.manifest.id = world.id;
        Path localStage = Drivekraft.stagingDir().resolve(r.sessionId);

        switch (world.kind) {
            case USB_FOLDER -> {
                Path dir = world.path;
                r.targetPath = dir.toString();
                if (mode == PlayMode.PLAY_FROM_USB) {
                    r.target = SessionRecord.Target.DIRECT;
                    r.stagingDir = dir.getParent().toString();
                    r.folderName = dir.getFileName().toString();
                    r.ownsStagingDir = false;
                } else {
                    r.target = SessionRecord.Target.USB_FOLDER;
                    r.stagingDir = localStage.toString();
                    r.folderName = dir.getFileName().toString();
                    save(r);
                    long total = FileUtil.size(dir);
                    FileUtil.copyTree(dir, r.worldDir(), progress.bytes("drivekraft.progress.copying_from_usb", total));
                }
            }
            case ARCHIVE -> {
                Path file = world.path;
                r.target = SessionRecord.Target.ARCHIVE;
                r.targetPath = file.toString();
                r.folderName = r.manifest.folder;
                if (mode == PlayMode.PLAY_FROM_USB) {
                    // unpack next to the file, on the drive itself
                    Path base = world.drive != null ? world.drive.folder().resolve(Drivekraft.USB_PLAY) : file.getParent().resolve(".drivekraft-play");
                    r.stagingDir = base.resolve(r.sessionId).toString();
                    SpaceGuard.check(base, r.manifest.sizeBytes, 0);
                } else {
                    r.stagingDir = localStage.toString();
                }
                save(r);
                DrivekraftArchive.unpack(file, Paths.get(r.stagingDir), r.folderName,
                        progress.bytes("drivekraft.progress.unpacking", r.manifest.sizeBytes));
            }
            case SERVER -> {
                r.target = SessionRecord.Target.SERVER;
                r.serverId = world.id;
                r.stagingDir = localStage.toString();
                r.folderName = "world";
                Files.createDirectories(localStage);
                Path source;
                var pending = SyncQueue.pendingFor(world.id);
                if (pending.isPresent()) {
                    // a newer copy that has not reached the server yet - keep playing that one
                    source = SyncQueue.fileFor(world.id);
                    r.baseSha = pending.get().baseSha;
                    r.fromOutbox = true;
                } else {
                    progress.update("drivekraft.progress.downloading", -1);
                    source = localStage.resolve("download.drivekraft");
                    RemoteClient.fromConfig().download(world.id, source);
                    r.baseSha = world.remote != null ? world.remote.sha256 : "";
                }
                WorldManifest m = DrivekraftArchive.readManifest(source);
                if (m != null) {
                    m.id = world.id;
                    m.name = world.name;
                    r.manifest = m;
                }
                save(r);
                DrivekraftArchive.unpack(source, localStage, r.folderName,
                        progress.bytes("drivekraft.progress.unpacking", r.manifest.sizeBytes));
                if (r.fromOutbox) SyncQueue.remove(world.id);
                else Files.deleteIfExists(source);
            }
            case UNSYNCED -> throw new IOException("Save this world first");
        }
        return new Prepared(r, world.drive);
    }

    /**
     * Marks a prepared world as the one about to start. The version code then opens
     * {@link Prepared#savesDir()} / {@code record.folderName} with Minecraft's world loader and calls
     * {@link #cancelLaunch} if the player backs out before the world starts.
     */
    public static void beginLaunch(Prepared p) {
        current = p.record();
        currentDrive = p.drive();
        currentServer = null;
        warnedUnplugged = false;
        ticksSinceSync = 0;
    }

    public static void cancelLaunch(SessionRecord r) {
        abort(r);
    }

    /** The world never started (cancelled on a warning screen, failed to load...). */
    private static void abort(SessionRecord r) {
        if (current == r) {
            current = null;
            currentDrive = null;
        }
        if (!r.writesBack()) return;
        CompletableFuture.runAsync(() -> {
            try {
                if (r.fromOutbox) {
                    writeBack(r, Progress.NONE, true);
                } else {
                    cleanup(r);
                }
            } catch (Exception e) {
                Drivekraft.LOG.warn("Cleanup after cancelled start failed", e);
            }
        });
    }

    // ------------------------------------------------------------------------------- server lifecycle

    public static void onServerStarted(ServerHandle server) {
        startSession(server);
        // a world gets its .drivekraft file right away (taken with saving paused, like an auto-save)
        Path root = server.worldRoot().toAbsolutePath().normalize();
        String key = autoKey(root);
        String name = server.levelName();
        if (com.drivekraft.tools.AutoArchive.enabled() && !com.drivekraft.tools.AutoArchive.exists(key, name)) {
            server.saveAll();
            Runnable restore = server.freezeSaving();
            CompletableFuture.runAsync(() -> {
                try {
                    com.drivekraft.tools.AutoArchive.write(key, root, name);
                } finally {
                    server.execute(restore);
                }
            }, Drivekraft.io());
        }
    }

    /** Identifies the running world for its automatic .drivekraft copy (stable across temporary copies). */
    private static String autoKey(Path root) {
        SessionRecord r = current;
        if (r != null && r.manifest != null && samePath(root, r.worldDir())) return "id:" + r.manifest.id;
        return root.toString();
    }

    private static void startSession(ServerHandle server) {
        Path root = server.worldRoot().toAbsolutePath().normalize();
        SessionRecord r = current;
        if (r != null) {
            if (samePath(root, r.worldDir())) {
                currentServer = server.id();
                return;
            }
            Drivekraft.LOG.warn("A different world started than the one Drivekraft prepared; leaving it alone");
            abort(r);
        }
        UsbDrive drive = pendingNewWorldDrive;
        if (drive != null) {
            pendingNewWorldDrive = null;
            SessionRecord n = new SessionRecord();
            n.sessionId = UUID.randomUUID().toString();
            n.target = SessionRecord.Target.NEW_ON_USB;
            n.stagingDir = root.getParent().toString();
            n.folderName = root.getFileName().toString();
            n.targetPath = drive.worldsDir().toString();
            n.ownsStagingDir = false;
            n.manifest = new WorldManifest();
            n.manifest.name = server.levelName();
            n.manifest.folder = n.folderName;
            n.manifest.minecraftVersion = Platform.get().gameVersion();
            save(n);
            current = n;
            currentDrive = drive;
            currentServer = server.id();
            ticksSinceSync = 0;
            Notify.info("drivekraft.toast.new_world.title", "drivekraft.toast.new_world.body", drive.label());
        }
    }

    public static void onServerStopped(ServerHandle server) {
        // refresh the world's .drivekraft file (the world is closed now, so the files are stable)
        Path stoppedRoot = server.worldRoot().toAbsolutePath().normalize();
        com.drivekraft.tools.AutoArchive.write(autoKey(stoppedRoot), stoppedRoot, server.levelName());
        Object serverId = server.id();
        SessionRecord r = current;
        if (r == null || currentServer != serverId) return;
        UsbDrive drive = currentDrive;
        current = null;
        currentServer = null;
        currentDrive = null;
        try {
            writeBack(r, Progress.NONE, true);
            if (r.target == SessionRecord.Target.SERVER) {
                Notify.info("drivekraft.toast.queued.title", SyncQueue.online() ? "drivekraft.toast.queued.online" : "drivekraft.toast.queued.offline");
            } else if (DrivekraftConfig.get().ejectReminder) {
                Notify.info("drivekraft.toast.saved.title", "drivekraft.toast.saved.body", drive != null ? drive.label() : "USB");
            }
        } catch (Exception e) {
            Drivekraft.LOG.error("Could not write world back", e);
            Notify.warn("drivekraft.toast.failed.title", "drivekraft.toast.failed.body", String.valueOf(e.getMessage()));
        }
    }

    /** Every few minutes while a copied world is open, save it back so a crash or power cut loses little. */
    public static void onServerTick(ServerHandle server) {
        SessionRecord r = current;
        if (r == null || currentServer != server.id() || autoSyncRunning) return;
        if (r.target == SessionRecord.Target.DIRECT || r.target == SessionRecord.Target.SERVER) return;
        int minutes = DrivekraftConfig.get().autoSyncMinutes;
        if (minutes <= 0) return;
        if (++ticksSinceSync < minutes * 60L * 20L) return;
        ticksSinceSync = 0;
        autoSync(server, r);
    }

    /** Saves now (used by the timer and by {@code /drivekraft sync}). Call on the server thread. */
    public static boolean autoSync(ServerHandle server, SessionRecord r) {
        if (autoSyncRunning || r.target == SessionRecord.Target.DIRECT) return false;
        autoSyncRunning = true;
        server.saveAll();
        // like /save-off: freeze the files while they are copied, then switch saving back on
        Runnable restore = server.freezeSaving();
        CompletableFuture.runAsync(() -> {
            try {
                writeBack(r, Progress.NONE, false);
                Drivekraft.LOG.info("Auto-saved {} back to its drive", r.manifest.name);
            } catch (Exception e) {
                Drivekraft.LOG.warn("Auto-save to drive failed", e);
                Notify.warn("drivekraft.toast.autosync_failed.title", "drivekraft.literal", String.valueOf(e.getMessage()));
            } finally {
                server.execute(() -> {
                    restore.run();
                    autoSyncRunning = false;
                });
            }
        });
        return true;
    }

    /** Called every client tick: warns if the drive of the running world disappears. */
    public static void clientTick(boolean inWorld, long tick) {
        UsbDrive d = currentDrive;
        SessionRecord r = current;
        if (d == null || r == null || !inWorld) return;
        boolean liveOnDrive = r.target == SessionRecord.Target.DIRECT || !r.worldDir().startsWith(Drivekraft.stagingDir());
        if (!liveOnDrive || tick % 40 != 0) return;
        boolean present = d.present();
        if (!present && !warnedUnplugged) {
            warnedUnplugged = true;
            Notify.warn("drivekraft.toast.unplugged.title", "drivekraft.toast.unplugged.body", d.label());
        } else if (present) {
            warnedUnplugged = false;
        }
    }

    // ---------------------------------------------------------------------------------- write back

    /**
     * Copies / packs / queues the world to where it belongs.
     *
     * @param finish when true the temporary copy is removed afterwards
     */
    public static synchronized void writeBack(SessionRecord r, Progress progress, boolean finish) throws IOException {
        Path world = r.worldDir();
        r.manifest.lastPlayed = System.currentTimeMillis();
        r.manifest.minecraftVersion = Platform.get().gameVersion();
        switch (r.target) {
            case DIRECT -> {
                try {
                    WorldManifest m = WorldManifest.forFolder(world);
                    m.lastPlayed = r.manifest.lastPlayed;
                    m.minecraftVersion = r.manifest.minecraftVersion;
                    m.writeTo(world);
                } catch (IOException ignored) {
                }
                return;
            }
            case USB_FOLDER -> copyFolderBack(world, r.target(), r, progress);
            case NEW_ON_USB -> {
                Path worlds = r.target();
                if (worlds.getFileName().toString().equals(Drivekraft.USB_WORLDS)) {
                    // first save: pick a free folder name on the drive and remember it for later saves
                    if (!Files.isDirectory(worlds.getParent().getParent())) throw new IOException("The drive is not connected");
                    Files.createDirectories(worlds);
                    r.targetPath = FileUtil.unique(worlds, FileUtil.safeName(r.manifest.name), "").toString();
                    save(r);
                }
                copyFolderBack(world, r.target(), r, progress);
            }
            case ARCHIVE -> {
                Path file = r.target();
                if (!Files.isDirectory(file.getParent())) throw new IOException("The drive is not connected");
                long size = FileUtil.size(world);
                SpaceGuard.check(file, size, FileUtil.size(file));
                DrivekraftArchive.pack(world, r.manifest, file, progress.bytes("drivekraft.progress.packing", size));
            }
            case SERVER -> {
                Path out = SyncQueue.fileFor(r.serverId);
                long size = FileUtil.size(world);
                DrivekraftArchive.pack(world, r.manifest, out, progress.bytes("drivekraft.progress.packing", size));
                SyncQueue.enqueue(r.serverId, r.manifest.name, r.baseSha);
            }
        }
        if (finish) cleanup(r);
    }

    private static void copyFolderBack(Path world, Path target, SessionRecord r, Progress progress) throws IOException {
        if (!Files.isDirectory(target.getParent())) throw new IOException("The drive is not connected");
        long size = FileUtil.size(world);
        SpaceGuard.check(target, size, FileUtil.size(target));
        Path tmp = target.resolveSibling(target.getFileName() + ".drivekraft-tmp");
        FileUtil.deleteTree(tmp);
        FileUtil.copyTree(world, tmp, progress.bytes("drivekraft.progress.saving_to_usb", size));
        WorldManifest m = r.manifest.copy();
        m.folder = target.getFileName().toString();
        m.writeTo(tmp);
        FileUtil.swapFolder(tmp, target);
    }

    private static void cleanup(SessionRecord r) {
        if (r.ownsStagingDir) FileUtil.deleteQuietly(Paths.get(r.stagingDir));
        else if (r.target == SessionRecord.Target.NEW_ON_USB) FileUtil.deleteQuietly(r.worldDir());
        try {
            Files.deleteIfExists(recordFile(r.sessionId));
        } catch (IOException ignored) {
        }
    }

    // ------------------------------------------------------------------------------ unsynced worlds

    private static Path recordsDir() {
        return Drivekraft.ensure(Drivekraft.dataDir().resolve("sessions"));
    }

    private static Path recordFile(String id) {
        return recordsDir().resolve(id + ".json");
    }

    static void save(SessionRecord r) {
        try {
            Files.writeString(recordFile(r.sessionId), SessionRecord.GSON.toJson(r), StandardCharsets.UTF_8);
        } catch (IOException e) {
            Drivekraft.LOG.error("Could not store session record", e);
        }
    }

    /** Worlds that were played but never written back (crash, unplugged drive, full drive...). */
    public static List<SessionRecord> unsyncedRecords() {
        List<SessionRecord> out = new ArrayList<>();
        SessionRecord active = current;
        try (Stream<Path> s = Files.list(recordsDir())) {
            for (Path f : s.filter(p -> p.toString().endsWith(".json")).toList()) {
                try {
                    SessionRecord r = SessionRecord.GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), SessionRecord.class);
                    if (r == null || r.manifest == null || (active != null && active.sessionId.equals(r.sessionId))) continue;
                    if (Files.isRegularFile(r.worldDir().resolve("level.dat"))) out.add(r);
                    else if (r.worldDir().startsWith(Drivekraft.stagingDir()) || Files.isDirectory(Paths.get(r.stagingDir).getParent())) {
                        Files.deleteIfExists(f); // the copy is gone for good, nothing to recover
                    }
                } catch (Exception ignored) {
                }
            }
        } catch (IOException ignored) {
        }
        return out;
    }

    /** "Keep on this computer": moves an unsynced world into the normal singleplayer list. */
    public static Path keepLocally(SessionRecord r, Progress progress) throws IOException {
        Path saves = Platform.get().localSavesDir();
        Path dest = FileUtil.unique(saves, FileUtil.safeName(r.manifest.name), "");
        FileUtil.copyTree(r.worldDir(), dest, progress.bytes("drivekraft.progress.copying", FileUtil.size(r.worldDir())));
        cleanup(r);
        return dest;
    }

    public static void discard(SessionRecord r) {
        cleanup(r);
    }

    private static boolean samePath(Path a, Path b) {
        try {
            return Files.isSameFile(a, b);
        } catch (IOException e) {
            return a.toAbsolutePath().normalize().equals(b.toAbsolutePath().normalize());
        }
    }
}
