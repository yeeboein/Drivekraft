package com.drivekraft.remote;

import com.drivekraft.Drivekraft;
import com.drivekraft.config.DrivekraftConfig;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * Uploads finished server worlds. Every save first lands in {@code .minecraft/drivekraft/outbox}; a
 * background thread pushes it to your server and keeps retrying while there is no internet, so nothing
 * is lost when you play offline. It is uploaded as soon as the connection is back.
 */
public final class SyncQueue {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Object LOCK = new Object();
    private static final long RETRY_MS = 30_000;
    private static Thread thread;
    private static volatile String status = "";
    private static volatile boolean online = false;
    private static final Map<String, String> knownSha = new ConcurrentHashMap<>();

    public static class Pending {
        public String id;
        public String name;
        public String baseSha;
        public long queuedAt;
        public String lastError;
    }

    private SyncQueue() {}

    public static synchronized void start() {
        if (thread != null) return;
        loadState();
        thread = new Thread(SyncQueue::run, "Drivekraft-Sync");
        thread.setDaemon(true);
        thread.start();
    }

    /** Wakes the uploader right away (after a save or when settings change). */
    public static void kick() {
        synchronized (LOCK) {
            LOCK.notifyAll();
        }
    }

    public static String status() {
        return status;
    }

    public static boolean online() {
        return online;
    }

    public static Path fileFor(String id) {
        return Drivekraft.outboxDir().resolve(safeId(id) + ".drivekraft");
    }

    private static Path metaFor(String id) {
        return Drivekraft.outboxDir().resolve(safeId(id) + ".json");
    }

    public static String safeId(String id) {
        return id.replaceAll("[^A-Za-z0-9_-]", "_");
    }

    /** Adds a packed world to the outbox. The file must already be at {@link #fileFor(String)}. */
    public static void enqueue(String id, String name, String baseSha) throws IOException {
        Pending p = new Pending();
        p.id = id;
        p.name = name;
        p.baseSha = baseSha;
        p.queuedAt = System.currentTimeMillis();
        Files.writeString(metaFor(id), GSON.toJson(p), StandardCharsets.UTF_8);
        kick();
    }

    public static List<Pending> pending() {
        List<Pending> out = new ArrayList<>();
        try (Stream<Path> s = Files.list(Drivekraft.outboxDir())) {
            for (Path meta : s.filter(p -> p.toString().endsWith(".json")).toList()) {
                try {
                    Pending p = GSON.fromJson(Files.readString(meta, StandardCharsets.UTF_8), Pending.class);
                    if (p != null && p.id != null && Files.exists(fileFor(p.id))) out.add(p);
                } catch (Exception ignored) {
                }
            }
        } catch (IOException ignored) {
        }
        out.sort(Comparator.comparingLong(p -> p.queuedAt));
        return out;
    }

    public static Optional<Pending> pendingFor(String id) {
        return pending().stream().filter(p -> p.id.equals(id)).findFirst();
    }

    /** Removes an outbox entry (used when a pending upload is opened to keep playing it). */
    public static void remove(String id) {
        try {
            Files.deleteIfExists(metaFor(id));
            Files.deleteIfExists(fileFor(id));
        } catch (IOException ignored) {
        }
    }

    public static String knownSha(String id) {
        return knownSha.getOrDefault(id, "");
    }

    public static void rememberSha(String id, String sha) {
        if (sha == null) return;
        knownSha.put(id, sha);
        saveState();
    }

    private static void run() {
        while (true) {
            try {
                processOnce();
            } catch (Throwable t) {
                Drivekraft.LOG.warn("Sync loop error", t);
            }
            synchronized (LOCK) {
                try {
                    LOCK.wait(RETRY_MS);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }
    }

    private static void processOnce() {
        DrivekraftConfig cfg = DrivekraftConfig.get();
        List<Pending> queue = pending();
        if (!cfg.serverEnabled()) {
            status = queue.isEmpty() ? "" : queue.size() + " upload(s) waiting - no server set up";
            return;
        }
        RemoteClient client = RemoteClient.fromConfig();
        try {
            client.ping();
            online = true;
        } catch (Exception e) {
            online = false;
            status = queue.isEmpty() ? "Server offline" : queue.size() + " upload(s) waiting for connection";
            return;
        }
        for (Pending p : queue) {
            status = "Uploading " + p.name + "...";
            Path file = fileFor(p.id);
            try {
                String sha = client.upload(p.id, p.name, file, p.baseSha);
                rememberSha(p.id, sha);
                remove(p.id);
                Drivekraft.LOG.info("Uploaded {} to server", p.name);
            } catch (RemoteClient.ConflictException e) {
                // Someone else saved this world in the meantime: keep both instead of overwriting.
                try {
                    String newId = UUID.randomUUID().toString();
                    String name = p.name + " (conflict copy)";
                    String sha = client.upload(newId, name, file, "");
                    rememberSha(newId, sha);
                    remove(p.id);
                    Drivekraft.LOG.warn("Conflict on {} - uploaded as '{}'", p.name, name);
                } catch (Exception e2) {
                    markError(p, e2);
                }
            } catch (Exception e) {
                markError(p, e);
                online = false;
                break;
            }
        }
        int left = pending().size();
        status = left == 0 ? "All worlds saved to server" : left + " upload(s) waiting";
    }

    private static void markError(Pending p, Exception e) {
        p.lastError = e.getMessage();
        try {
            Files.writeString(metaFor(p.id), GSON.toJson(p), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
        Drivekraft.LOG.warn("Upload of {} failed: {}", p.name, e.toString());
    }

    private static Path stateFile() {
        return Drivekraft.dataDir().resolve("server-state.json");
    }

    private static void loadState() {
        try {
            if (Files.exists(stateFile())) {
                Map<String, String> m = GSON.fromJson(Files.readString(stateFile()), new TypeToken<Map<String, String>>() {}.getType());
                if (m != null) knownSha.putAll(m);
            }
        } catch (Exception ignored) {
        }
    }

    private static synchronized void saveState() {
        try {
            Files.writeString(stateFile(), GSON.toJson(new TreeMap<>(knownSha)), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }
}
