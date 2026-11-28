package com.drivekraft.mc;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;

/** Minecraft style pop-up toasts, safe to call from any thread. */
public final class Toasts {
    private static final SystemToast.SystemToastId INFO = new SystemToast.SystemToastId(5000L);
    private static final SystemToast.SystemToastId WARN = new SystemToast.SystemToastId(10000L);

    private Toasts() {}

    public static void info(Component title, Component body) {
        show(INFO, title, body);
    }

    public static void warn(Component title, Component body) {
        show(WARN, title, body);
    }

    private static void show(SystemToast.SystemToastId id, Component title, Component body) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> SystemToast.addOrUpdate(mc.gui.toastManager(), id, title, body));
    }
}
