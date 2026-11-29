package com.drivekraft.world;

import com.drivekraft.Drivekraft;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/** USB worlds for the vanilla Singleplayer list, scanned in the background and cached briefly. */
public final class UsbWorldCache {
    private static volatile List<WorldRef> cached = List.of();
    private static volatile long cachedAt;
    private static volatile CompletableFuture<List<WorldRef>> running;

    private UsbWorldCache() {}

    /** Calls {@code onReady} (from a background thread) with the USB worlds, rescanning if older than 5 seconds. */
    public static void get(Consumer<List<WorldRef>> onReady) {
        if (System.currentTimeMillis() - cachedAt < 5000) {
            onReady.accept(cached);
            return;
        }
        CompletableFuture<List<WorldRef>> job = running;
        if (job == null || job.isDone()) {
            job = CompletableFuture.supplyAsync(() -> WorldIndex.scanLocal().worlds().stream()
                    .filter(w -> w.kind == WorldRef.Kind.USB_FOLDER || w.kind == WorldRef.Kind.ARCHIVE)
                    .sorted((a, b) -> Long.compare(b.lastPlayed, a.lastPlayed))
                    .toList(), Drivekraft.io());
            job.thenAccept(list -> {
                cached = list;
                cachedAt = System.currentTimeMillis();
            });
            running = job;
        }
        job.thenAccept(onReady);
    }

    /** Whether any USB world exists right now (scans synchronously if the cache is old). */
    public static boolean anyNow() {
        if (System.currentTimeMillis() - cachedAt >= 5000) {
            List<WorldRef> list = WorldIndex.scanLocal().worlds().stream()
                    .filter(w -> w.kind == WorldRef.Kind.USB_FOLDER || w.kind == WorldRef.Kind.ARCHIVE)
                    .sorted((a, b) -> Long.compare(b.lastPlayed, a.lastPlayed))
                    .toList();
            cached = list;
            cachedAt = System.currentTimeMillis();
        }
        return !cached.isEmpty();
    }

    public static void invalidate() {
        cachedAt = 0;
    }
}
