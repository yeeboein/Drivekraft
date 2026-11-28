package com.drivekraft.tools;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.toast.SystemToast;
import net.minecraft.text.Text;

/** Minecraft style pop-up toasts, safe to call from any thread. */
public final class Notify {
    private static final SystemToast.Type INFO = new SystemToast.Type(5000L);
    private static final SystemToast.Type WARN = new SystemToast.Type(10000L);

    private Notify() {}

    public static void info(Text title, Text body) {
        show(INFO, title, body);
    }

    public static void warn(Text title, Text body) {
        show(WARN, title, body);
    }

    private static void show(SystemToast.Type type, Text title, Text body) {
        MinecraftClient client = MinecraftClient.getInstance();
        client.execute(() -> SystemToast.show(client.getToastManager(), type, title, body));
    }
}
