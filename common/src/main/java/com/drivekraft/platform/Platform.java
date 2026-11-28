package com.drivekraft.platform;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;

/**
 * The few things the shared Drivekraft code needs from Minecraft. Each supported Minecraft version
 * ships its own implementation (see {@code versions/<mc>/}), so everything else is written once.
 */
public interface Platform {
    /** Basic info about a world folder, as shown in the world list. */
    record LevelInfo(String displayName, long lastPlayed, boolean hardcore, String version) {}

    /** Reads the worlds in a saves-style folder: folder name -> info. */
    Map<String, LevelInfo> readLevels(Path savesDir);

    /** Throws if the level.dat cannot be parsed. */
    void checkLevelDat(Path levelDat) throws IOException;

    /** Changes the world's display name stored in its level.dat. */
    void renameLevel(Path worldDir, String newName) throws IOException;

    /** The normal singleplayer saves folder of this game. */
    Path localSavesDir();

    /** e.g. "1.21.1" or "26.3". */
    String gameVersion();

    /** Shows a toast. Text values are translation keys; args are inserted into the body. Any thread. */
    void toast(boolean warning, String titleKey, String bodyKey, Object... args);

    // ------------------------------------------------------------------------------------------

    final class Holder {
        private static Platform instance;

        private Holder() {}
    }

    static Platform get() {
        if (Holder.instance == null) throw new IllegalStateException("Drivekraft platform not initialised");
        return Holder.instance;
    }

    static void set(Platform platform) {
        Holder.instance = platform;
    }
}
