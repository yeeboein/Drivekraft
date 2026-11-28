package com.drivekraft.tools;

import com.drivekraft.platform.Platform;

/** Minecraft style pop-up toasts, safe to call from any thread. Texts are translation keys. */
public final class Notify {
    private Notify() {}

    public static void info(String titleKey, String bodyKey, Object... args) {
        Platform.get().toast(false, titleKey, bodyKey, args);
    }

    public static void warn(String titleKey, String bodyKey, Object... args) {
        Platform.get().toast(true, titleKey, bodyKey, args);
    }
}
