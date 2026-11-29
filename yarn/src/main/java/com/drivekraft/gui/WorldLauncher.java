package com.drivekraft.gui;

import com.drivekraft.config.PlayMode;
import com.drivekraft.session.SessionManager;
import com.drivekraft.mc.Toasts;
import net.minecraft.server.integrated.IntegratedServerLoader;
import net.minecraft.world.level.storage.LevelStorage;
import com.drivekraft.world.WorldIndex;
import com.drivekraft.world.WorldRef;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.NoticeScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.nio.file.Path;
import java.util.Optional;

/** Opens Drivekraft worlds from the menu, from a dropped file or from a double-clicked file. */
public final class WorldLauncher {
    private WorldLauncher() {}

    public static void play(Screen parent, WorldRef world) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (world.kind == WorldRef.Kind.UNSYNCED) {
            TaskScreen.run(parent, Text.translatable("drivekraft.task.retry_save"), p -> {
                SessionManager.writeBack(world.record, p, true);
                return null;
            }, r -> {
                Toasts.info(Text.translatable("drivekraft.toast.saved.title"), Text.translatable("drivekraft.toast.retry_ok", world.name));
                client.setScreen(parent);
            });
            return;
        }
        if (world.drive != null && !world.drive.present()) {
            client.setScreen(new NoticeScreen(() -> client.setScreen(parent), Text.translatable("drivekraft.error.title"),
                    Text.translatable("drivekraft.error.drive_missing", world.drive.label())));
            return;
        }
        PlayMode mode = world.mode();
        TaskScreen.run(parent, Text.translatable("drivekraft.task.opening", world.name),
                p -> SessionManager.prepare(world, mode, p),
                prepared -> launch(prepared, parent));
    }

    /** Starts a prepared world with a world loader whose saves folder is the drive or staging folder. */
    private static void launch(SessionManager.Prepared p, Screen parent) {
        MinecraftClient client = MinecraftClient.getInstance();
        SessionManager.beginLaunch(p);
        LevelStorage storage = LevelStorage.create(p.savesDir());
        //#if MC >= 1.20.3
        new IntegratedServerLoader(client, storage).start(p.record().folderName, () -> {
            SessionManager.cancelLaunch(p.record());
            client.setScreen(parent);
        });
        //#else
        new IntegratedServerLoader(client, storage).start(parent, p.record().folderName);
        //#endif
    }

    /** Plays a .drivekraft file from anywhere on disk. */
    public static void playFile(Screen parent, Path file) {
        MinecraftClient client = MinecraftClient.getInstance();
        Optional<WorldRef> ref = WorldIndex.forArchive(file);
        if (ref.isEmpty()) {
            client.setScreen(new NoticeScreen(() -> client.setScreen(parent), Text.translatable("drivekraft.error.title"),
                    Text.translatable("drivekraft.error.not_a_world", file.getFileName().toString())));
            return;
        }
        play(parent, ref.get());
    }
}
