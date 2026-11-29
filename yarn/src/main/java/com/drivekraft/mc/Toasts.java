package com.drivekraft.mc;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.toast.SystemToast;
import net.minecraft.text.Text;

/** Minecraft style pop-up toasts, safe to call from any thread. */
public final class Toasts {
    //#if MC >= 1.20.3
    private static final SystemToast.Type INFO = new SystemToast.Type(5000L);
    private static final SystemToast.Type WARN = new SystemToast.Type(10000L);
    //#elif MC >= 1.18
    private static final SystemToast.Type INFO = SystemToast.Type.PERIODIC_NOTIFICATION;
    private static final SystemToast.Type WARN = SystemToast.Type.WORLD_ACCESS_FAILURE;
    //#else
    private static final SystemToast.Type INFO = SystemToast.Type.WORLD_BACKUP;
    private static final SystemToast.Type WARN = SystemToast.Type.WORLD_BACKUP;
    //#endif

    private Toasts() {}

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
