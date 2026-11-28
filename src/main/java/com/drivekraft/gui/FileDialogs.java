package com.drivekraft.gui;

import org.jetbrains.annotations.Nullable;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.nio.file.Path;
import java.nio.file.Paths;

/** Native open/save dialogs (LWJGL tinyfd, shipped with Minecraft). Call on the render thread. */
public final class FileDialogs {
    private FileDialogs() {}

    @Nullable
    public static Path openWorldFile(String title) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            String r = TinyFileDialogs.tinyfd_openFileDialog(title, System.getProperty("user.home") + "/", filters(stack), "Drivekraft world (*.drivekraft)", false);
            return r == null ? null : Paths.get(r);
        } catch (Throwable t) {
            return null;
        }
    }

    @Nullable
    public static Path saveWorldFile(String title, String defaultName) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            String def = Paths.get(System.getProperty("user.home"), defaultName).toString();
            String r = TinyFileDialogs.tinyfd_saveFileDialog(title, def, filters(stack), "Drivekraft world (*.drivekraft)");
            if (r == null) return null;
            if (!r.toLowerCase().endsWith(".drivekraft")) r += ".drivekraft";
            return Paths.get(r);
        } catch (Throwable t) {
            return null;
        }
    }

    private static PointerBuffer filters(MemoryStack stack) {
        PointerBuffer p = stack.mallocPointer(1);
        p.put(stack.UTF8("*.drivekraft"));
        p.flip();
        return p;
    }
}
