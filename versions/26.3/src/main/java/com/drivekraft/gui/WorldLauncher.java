package com.drivekraft.gui;

import com.drivekraft.config.PlayMode;
import com.drivekraft.session.SessionManager;
import com.drivekraft.mc.Toasts;
import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;
import net.minecraft.world.level.storage.LevelStorageSource;
import com.drivekraft.world.WorldIndex;
import com.drivekraft.world.WorldRef;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;
import java.util.Optional;

/** Opens Drivekraft worlds from the menu, from a dropped file or from a double-clicked file. */
public final class WorldLauncher {
    private WorldLauncher() {}

    public static void play(Screen parent, WorldRef world) {
        Minecraft minecraft = Minecraft.getInstance();
        if (world.kind == WorldRef.Kind.UNSYNCED) {
            TaskScreen.run(parent, Component.translatable("drivekraft.task.retry_save"), p -> {
                SessionManager.writeBack(world.record, p, true);
                return null;
            }, r -> {
                Toasts.info(Component.translatable("drivekraft.toast.saved.title"), Component.translatable("drivekraft.toast.retry_ok", world.name));
                minecraft.gui.setScreen(parent);
            });
            return;
        }
        if (world.drive != null && !world.drive.present()) {
            minecraft.gui.setScreen(new AlertScreen(() -> minecraft.gui.setScreen(parent), Component.translatable("drivekraft.error.title"),
                    Component.translatable("drivekraft.error.drive_missing", world.drive.label())));
            return;
        }
        PlayMode mode = world.mode();
        TaskScreen.run(parent, Component.translatable("drivekraft.task.opening", world.name),
                p -> SessionManager.prepare(world, mode, p),
                prepared -> launch(prepared, parent));
    }

    /** Starts a prepared world with a world loader whose saves folder is the drive or staging folder. */
    private static void launch(SessionManager.Prepared p, Screen parent) {
        Minecraft minecraft = Minecraft.getInstance();
        SessionManager.beginLaunch(p);
        LevelStorageSource storage = LevelStorageSource.createDefault(p.savesDir());
        new WorldOpenFlows(minecraft, storage).openWorld(p.record().folderName, () -> {
            SessionManager.cancelLaunch(p.record());
            minecraft.gui.setScreen(parent);
        });
    }

    /** Plays a .drivekraft file from anywhere on disk. */
    public static void playFile(Screen parent, Path file) {
        Minecraft minecraft = Minecraft.getInstance();
        Optional<WorldRef> ref = WorldIndex.forArchive(file);
        if (ref.isEmpty()) {
            minecraft.gui.setScreen(new AlertScreen(() -> minecraft.gui.setScreen(parent), Component.translatable("drivekraft.error.title"),
                    Component.translatable("drivekraft.error.not_a_world", file.getFileName().toString())));
            return;
        }
        play(parent, ref.get());
    }
}
