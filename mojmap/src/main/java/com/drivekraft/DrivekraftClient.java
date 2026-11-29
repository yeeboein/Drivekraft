package com.drivekraft;

import com.drivekraft.mc.Compat;
import com.drivekraft.config.DrivekraftConfig;
import com.drivekraft.drive.DriveScanner;
import com.drivekraft.drive.UsbDrive;
import com.drivekraft.gui.DrivekraftWorldsScreen;
import com.drivekraft.gui.IconButton;
import com.drivekraft.gui.ImportWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList;
import com.drivekraft.gui.WorldLauncher;
import com.drivekraft.opener.LaunchRequest;
import com.drivekraft.remote.SyncQueue;
import com.drivekraft.session.SessionManager;
import com.drivekraft.session.SessionRecord;
import com.drivekraft.mc.McPlatform;
import com.drivekraft.mc.McServer;
import com.drivekraft.mc.Toasts;
import com.drivekraft.platform.Platform;
import com.drivekraft.world.FileUtil;
import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.util.Util;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Optional;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

public class DrivekraftClient implements ClientModInitializer {
    private int tick;
    private boolean warnedRequestInWorld;
    private boolean checkedStartupArg;

    @Override
    public void onInitializeClient() {
        Platform.set(new McPlatform());
        DrivekraftConfig.get();
        SyncQueue.start();
        com.drivekraft.opener.FileTypeSetup.autoRegister();

        // "Drivekraft Worlds" button in the vanilla world selection screen
        ScreenEvents.AFTER_INIT.register((minecraft, screen, width, height) -> {
            if (screen instanceof SelectWorldScreen) {
                int w = Math.min(110, width / 2 - 112);
                boolean fits = w >= 70;
                Button button = Button.builder(Component.translatable("drivekraft.button.open_menu"),
                                b -> Compat.setScreen(new DrivekraftWorldsScreen(screen)))
                        .bounds(6, fits ? 22 : 2, fits ? w : 100, fits ? 20 : 18)
                        .tooltip(Tooltip.create(Component.translatable("drivekraft.button.open_menu.tip")))
                        .build();
                Screens.getWidgets(screen).add(button);
                // "→ Drivekraft": turn the selected world into a Drivekraft world (USB folder, .drivekraft file...)
                int rx = width / 2 + 104;
                int rw = Math.min(110, width - rx - 6);
                boolean rfits = rw >= 70;
                Screens.getWidgets(screen).add(Button.builder(Component.translatable("drivekraft.button.convert"), b -> {
                            String selected = null;
                            for (var child : screen.children()) {
                                if (child instanceof WorldSelectionList wl) {
                                    selected = wl.getSelectedOpt().map(e -> e.getLevelSummary().getLevelId()).orElse(null);
                                }
                            }
                            DrivekraftWorldsScreen dk = new DrivekraftWorldsScreen(screen);
                            Compat.setScreen(new ImportWorldScreen(dk, DriveScanner.scan(), selected));
                        })
                        .bounds(rfits ? rx : width - 106, rfits ? 22 : 2, rfits ? rw : 100, rfits ? 20 : 18)
                        .tooltip(Tooltip.create(Component.translatable("drivekraft.button.convert.tip")))
                        .build());
                playFromUsbButton(screen);
            } else if (screen instanceof TitleScreen) {
                // first start: ask whether Singleplayer should open Drivekraft Worlds
                if ("ask".equals(DrivekraftConfig.get().singleplayer) && !askedStartChoice) {
                    askedStartChoice = true;
                    minecraft.execute(() -> Compat.setScreen(new net.minecraft.client.gui.screens.ConfirmScreen(yes -> {
                        DrivekraftConfig cfg = DrivekraftConfig.get();
                        cfg.singleplayer = yes ? "drivekraft" : "vanilla";
                        cfg.save();
                        Compat.setScreen(new TitleScreen());
                    }, Component.translatable("drivekraft.start.title"), Component.translatable("drivekraft.start.question"),
                            Component.translatable("drivekraft.start.yes"), Component.translatable("drivekraft.start.no"))));
                }
                // Shortcut left of "Singleplayer" - vanilla skips the world list when there are no local worlds,
                // so this is the way in for people who keep all their worlds on USB.
                Screens.getWidgets(screen).add(new IconButton(width / 2 - 124, height / 4 + 48, Component.translatable("drivekraft.button.open_menu"),
                        b -> Compat.setScreen(new DrivekraftWorldsScreen(screen))));
            }
        });

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            if (server instanceof IntegratedServer) SessionManager.onServerStarted(new McServer(server));
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            if (server instanceof IntegratedServer) SessionManager.onServerStopped(new McServer(server));
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> SessionManager.onServerTick(new McServer(server)));

        ClientTickEvents.END_CLIENT_TICK.register(this::clientTick);
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> registerCommands(dispatcher));
    }

    private static boolean askedStartChoice;

    /**
     * When a USB world is selected in the vanilla list, the vanilla Play button (which only knows worlds on this
     * computer) is swapped for "Play from USB" in the same place.
     */
    private static void playFromUsbButton(Screen screen) {
        Button vanillaPlay = null;
        WorldSelectionList list = null;
        for (var child : screen.children()) {
            if (child instanceof Button b && b.getMessage().getString().equals(net.minecraft.world.level.storage.LevelSummary.PLAY_WORLD.getString())) vanillaPlay = b;
            if (child instanceof WorldSelectionList wl) list = wl;
        }
        if (vanillaPlay == null || list == null) return;
        Button play = vanillaPlay;
        WorldSelectionList worlds = list;
        Button usbPlay = Button.builder(Component.translatable("drivekraft.button.play_usb"), b -> {
            if (worlds.getSelected() instanceof com.drivekraft.gui.UsbListEntries.Row row) row.play();
        }).bounds(play.getX(), play.getY(), play.getWidth(), play.getHeight()).build();
        usbPlay.visible = false;
        Screens.getWidgets(screen).add(usbPlay);
        ScreenEvents.afterTick(screen).register(s -> {
            boolean usb = worlds.getSelected() instanceof com.drivekraft.gui.UsbListEntries.Row;
            usbPlay.visible = usb;
            play.visible = !usb;
            usbPlay.setPosition(play.getX(), play.getY());
        });
    }

    private void clientTick(Minecraft minecraft) {
        SessionManager.clientTick(minecraft.level != null, minecraft.level != null ? minecraft.level.getGameTime() : 0);
        tick++;
        if (tick % 100 == 0) Util.ioPool().execute(LaunchRequest::beat);
        if (tick % 20 != 0) return;

        Screen screen = Compat.screen();
        boolean atMenu = minecraft.level == null && Compat.overlay() == null
                && (screen instanceof TitleScreen || screen instanceof SelectWorldScreen || screen instanceof DrivekraftWorldsScreen);

        // -Ddrivekraft.open=<file> on the game's command line
        if (!checkedStartupArg && atMenu) {
            checkedStartupArg = true;
            String arg = System.getProperty("drivekraft.open");
            if (arg != null && !arg.isBlank()) {
                WorldLauncher.playFile(new DrivekraftWorldsScreen(screen), Paths.get(arg));
                return;
            }
        }

        // a .drivekraft file was double-clicked
        Optional<Path> request = LaunchRequest.peek();
        if (request.isEmpty()) {
            warnedRequestInWorld = false;
            return;
        }
        if (atMenu) {
            LaunchRequest.clear();
            WorldLauncher.playFile(new DrivekraftWorldsScreen(screen), request.get());
        } else if (minecraft.level != null && !warnedRequestInWorld) {
            warnedRequestInWorld = true;
            Toasts.info(Component.translatable("drivekraft.toast.request.title"),
                    Component.translatable("drivekraft.toast.request.body", request.get().getFileName().toString()));
        }
    }

    private void registerCommands(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(literal("drivekraft")
                .executes(ctx -> status(ctx.getSource()))
                .then(literal("status").executes(ctx -> status(ctx.getSource())))
                .then(literal("drives").executes(ctx -> {
                    var drives = DriveScanner.scan();
                    if (drives.isEmpty()) ctx.getSource().sendFeedback(Component.translatable("drivekraft.status.no_drive").withStyle(ChatFormatting.YELLOW));
                    for (UsbDrive d : drives) {
                        ctx.getSource().sendFeedback(Component.literal("• " + d.summary() + "  [" + d.root() + "]").withStyle(ChatFormatting.AQUA));
                    }
                    return drives.size();
                }))
                .then(literal("sync").executes(ctx -> {
                    Minecraft minecraft = ctx.getSource().getClient();
                    IntegratedServer server = minecraft.getSingleplayerServer();
                    SessionRecord r = SessionManager.current();
                    if (server == null || r == null) {
                        ctx.getSource().sendError(Component.translatable("drivekraft.cmd.not_drivekraft"));
                        return 0;
                    }
                    if (r.target == SessionRecord.Target.DIRECT) {
                        ctx.getSource().sendFeedback(Component.translatable("drivekraft.cmd.direct"));
                        return 1;
                    }
                    if (r.target == SessionRecord.Target.SERVER) {
                        ctx.getSource().sendFeedback(Component.translatable("drivekraft.cmd.server_on_exit"));
                        return 1;
                    }
                    server.execute(() -> SessionManager.autoSync(new McServer(server), r));
                    ctx.getSource().sendFeedback(Component.translatable("drivekraft.cmd.syncing"));
                    return 1;
                }))
                .then(literal("menu").executes(ctx -> {
                    Minecraft minecraft = ctx.getSource().getClient();
                    if (minecraft.level != null) {
                        ctx.getSource().sendError(Component.translatable("drivekraft.cmd.leave_first"));
                        return 0;
                    }
                    minecraft.execute(() -> Compat.setScreen(new DrivekraftWorldsScreen(Compat.screen())));
                    return 1;
                })));
    }

    private int status(FabricClientCommandSource src) {
        SessionRecord r = SessionManager.current();
        if (r == null) {
            src.sendFeedback(Component.translatable("drivekraft.cmd.no_session"));
        } else {
            src.sendFeedback(Component.literal("Drivekraft: ").withStyle(ChatFormatting.GOLD).append(Component.literal(r.manifest.name).withStyle(ChatFormatting.WHITE)));
            String how = switch (r.target) {
                case DIRECT -> "Playing straight from the USB drive";
                case USB_FOLDER, NEW_ON_USB -> "Playing a copy, saved back to the USB drive";
                case ARCHIVE -> "Playing an unpacked .drivekraft file, packed again when you leave";
                case SERVER -> "Server world, uploaded when you leave";
            };
            src.sendFeedback(Component.literal(" " + how).withStyle(ChatFormatting.GRAY));
            if (r.targetPath != null) src.sendFeedback(Component.literal(" Saves to: " + r.targetPath).withStyle(ChatFormatting.GRAY));
            src.sendFeedback(Component.literal(" World size: " + FileUtil.humanSize(FileUtil.size(r.worldDir()))).withStyle(ChatFormatting.GRAY));
            UsbDrive d = SessionManager.currentDrive();
            if (d != null) src.sendFeedback(Component.literal(" Drive: " + (d.present() ? d.summary() : d.label() + " - NOT CONNECTED")).withStyle(d.present() ? ChatFormatting.GRAY : ChatFormatting.RED));
        }
        String sync = SyncQueue.status();
        if (!sync.isEmpty()) src.sendFeedback(Component.literal(" Server: " + sync).withStyle(ChatFormatting.LIGHT_PURPLE));
        return 1;
    }
}
