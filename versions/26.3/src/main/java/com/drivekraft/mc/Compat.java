package com.drivekraft.mc;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.gui.screens.Overlay;
import net.minecraft.client.gui.screens.Screen;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.file.Path;

/**
 * Small differences between Minecraft 26.1, 26.2 and 26.3, resolved at runtime so one jar runs on all of
 * them (26.x is not obfuscated, so these names are the same at runtime as in the source).
 * <ul>
 *   <li>26.1: screen, overlay and toasts live on {@code Minecraft}; 26.2+: on {@code minecraft.gui}</li>
 *   <li>26.1/26.2: folders open through {@code Util.getPlatform()}; 26.3: through {@code Blaze3D}</li>
 * </ul>
 */
public final class Compat {
    private static final MethodHandles.Lookup L = MethodHandles.publicLookup();
    private static final MethodHandle SET_SCREEN, GET_SCREEN, GET_OVERLAY, TOASTS;
    private static MethodHandle blazeOpen, platform, osOpen;
    private static final boolean ON_GUI;

    static {
        boolean onGui;
        try {
            Class<?> gui = Class.forName("net.minecraft.client.gui.Gui");
            gui.getMethod("setScreen", Screen.class);
            onGui = true;
        } catch (ReflectiveOperationException e) {
            onGui = false;
        }
        ON_GUI = onGui;
        try {
            Class<?> owner = ON_GUI ? Class.forName("net.minecraft.client.gui.Gui") : Minecraft.class;
            SET_SCREEN = L.findVirtual(owner, "setScreen", MethodType.methodType(void.class, Screen.class));
            if (ON_GUI) {
                GET_SCREEN = L.findVirtual(owner, "screen", MethodType.methodType(Screen.class));
                GET_OVERLAY = L.findVirtual(owner, "overlay", MethodType.methodType(Overlay.class));
                TOASTS = L.findVirtual(owner, "toastManager", MethodType.methodType(ToastManager.class));
            } else {
                GET_SCREEN = L.findGetter(owner, "screen", Screen.class);
                GET_OVERLAY = L.findVirtual(owner, "getOverlay", MethodType.methodType(Overlay.class));
                TOASTS = L.findVirtual(owner, "getToastManager", MethodType.methodType(ToastManager.class));
            }
            try {
                blazeOpen = L.findStatic(Class.forName("com.mojang.blaze3d.Blaze3D"), "openPath", MethodType.methodType(void.class, Path.class));
            } catch (ReflectiveOperationException e) {
                Class<?> os = Class.forName("net.minecraft.util.Util$OS");
                platform = L.findStatic(Class.forName("net.minecraft.util.Util"), "getPlatform", MethodType.methodType(os));
                osOpen = L.findVirtual(os, "openPath", MethodType.methodType(void.class, Path.class));
            }
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private Compat() {}

    private static Object owner() {
        Minecraft mc = Minecraft.getInstance();
        return ON_GUI ? mc.gui : mc;
    }

    public static void setScreen(Screen screen) {
        try {
            SET_SCREEN.invoke(owner(), screen);
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }

    public static Screen screen() {
        try {
            return (Screen) GET_SCREEN.invoke(owner());
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }

    public static Overlay overlay() {
        try {
            return (Overlay) GET_OVERLAY.invoke(owner());
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }

    public static ToastManager toasts() {
        try {
            return (ToastManager) TOASTS.invoke(owner());
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }

    public static void openPath(Path path) {
        try {
            if (blazeOpen != null) blazeOpen.invoke(path);
            else osOpen.invoke(platform.invoke(), path);
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }
}
