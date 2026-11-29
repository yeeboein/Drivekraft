package com.drivekraft;

import com.drivekraft.config.DrivekraftConfig;
import com.drivekraft.drive.DriveScanner;
import com.drivekraft.drive.UsbDrive;
import com.drivekraft.gui.DrivekraftWorldsScreen;
import com.drivekraft.gui.IconButton;
import com.drivekraft.gui.ImportWorldScreen;
import net.minecraft.client.gui.screen.world.WorldListWidget;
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
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Optional;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public class DrivekraftClient implements ClientModInitializer {
    private int tick;
    private boolean warnedRequestInWorld;
    private boolean checkedStartupArg;

    @Override
    public void onInitializeClient() {
        Platform.set(new McPlatform());
        DrivekraftConfig.get();
        SyncQueue.start();

        // "Drivekraft Worlds" button in the vanilla world selection screen
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof SelectWorldScreen) {
                int w = Math.min(110, width / 2 - 112);
                boolean fits = w >= 70;
                ButtonWidget button = ButtonWidget.builder(Text.translatable("drivekraft.button.open_menu"),
                                b -> client.setScreen(new DrivekraftWorldsScreen(screen)))
                        .dimensions(6, fits ? 22 : 2, fits ? w : 100, fits ? 20 : 18)
                        .tooltip(Tooltip.of(Text.translatable("drivekraft.button.open_menu.tip")))
                        .build();
                Screens.getButtons(screen).add(button);
                // "→ Drivekraft": turn the selected world into a Drivekraft world (USB folder, .drivekraft file...)
                int rx = width / 2 + 104;
                int rw = Math.min(110, width - rx - 6);
                boolean rfits = rw >= 70;
                Screens.getButtons(screen).add(ButtonWidget.builder(Text.translatable("drivekraft.button.convert"), b -> {
                            String selected = null;
                            for (var child : screen.children()) {
                                if (child instanceof WorldListWidget wl) {
                                    selected = wl.getSelectedAsOptional().map(e -> ((com.drivekraft.mixin.WorldEntryAccessor) (Object) e).drivekraft$level().getName()).orElse(null);
                                }
                            }
                            DrivekraftWorldsScreen dk = new DrivekraftWorldsScreen(screen);
                            client.setScreen(new ImportWorldScreen(dk, DriveScanner.scan(), selected));
                        })
                        .dimensions(rfits ? rx : width - 106, rfits ? 22 : 2, rfits ? rw : 100, rfits ? 20 : 18)
                        .tooltip(Tooltip.of(Text.translatable("drivekraft.button.convert.tip")))
                        .build());
            } else if (screen instanceof TitleScreen) {
                // Shortcut left of "Singleplayer" - vanilla skips the world list when there are no local worlds,
                // so this is the way in for people who keep all their worlds on USB.
                Screens.getButtons(screen).add(new IconButton(width / 2 - 124, height / 4 + 48, Text.translatable("drivekraft.button.open_menu"),
                        b -> client.setScreen(new DrivekraftWorldsScreen(screen))));
            }
        });

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            if (server instanceof IntegratedServer) SessionManager.onServerStarted(new McServer(server));
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            if (server instanceof IntegratedServer) SessionManager.onServerStopped(server);
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> SessionManager.onServerTick(new McServer(server)));

        ClientTickEvents.END_CLIENT_TICK.register(this::clientTick);
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> registerCommands(dispatcher));
    }

    private void clientTick(MinecraftClient client) {
        SessionManager.clientTick(client.world != null, client.world != null ? client.world.getTime() : 0);
        tick++;
        if (tick % 100 == 0) Util.getIoWorkerExecutor().execute(LaunchRequest::beat);
        if (tick % 20 != 0) return;

        Screen screen = client.currentScreen;
        boolean atMenu = client.world == null && client.getOverlay() == null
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
        } else if (client.world != null && !warnedRequestInWorld) {
            warnedRequestInWorld = true;
            Toasts.info(Text.translatable("drivekraft.toast.request.title"),
                    Text.translatable("drivekraft.toast.request.body", request.get().getFileName().toString()));
        }
    }

    private void registerCommands(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(literal("drivekraft")
                .executes(ctx -> status(ctx.getSource()))
                .then(literal("status").executes(ctx -> status(ctx.getSource())))
                .then(literal("drives").executes(ctx -> {
                    var drives = DriveScanner.scan();
                    if (drives.isEmpty()) ctx.getSource().sendFeedback(Text.translatable("drivekraft.status.no_drive").formatted(Formatting.YELLOW));
                    for (UsbDrive d : drives) {
                        ctx.getSource().sendFeedback(Text.literal("• " + d.summary() + "  [" + d.root() + "]").formatted(Formatting.AQUA));
                    }
                    return drives.size();
                }))
                .then(literal("sync").executes(ctx -> {
                    MinecraftClient client = ctx.getSource().getClient();
                    IntegratedServer server = client.getServer();
                    SessionRecord r = SessionManager.current();
                    if (server == null || r == null) {
                        ctx.getSource().sendError(Text.translatable("drivekraft.cmd.not_drivekraft"));
                        return 0;
                    }
                    if (r.target == SessionRecord.Target.DIRECT) {
                        ctx.getSource().sendFeedback(Text.translatable("drivekraft.cmd.direct"));
                        return 1;
                    }
                    if (r.target == SessionRecord.Target.SERVER) {
                        ctx.getSource().sendFeedback(Text.translatable("drivekraft.cmd.server_on_exit"));
                        return 1;
                    }
                    server.execute(() -> SessionManager.autoSync(new McServer(server), r));
                    ctx.getSource().sendFeedback(Text.translatable("drivekraft.cmd.syncing"));
                    return 1;
                }))
                .then(literal("menu").executes(ctx -> {
                    MinecraftClient client = ctx.getSource().getClient();
                    if (client.world != null) {
                        ctx.getSource().sendError(Text.translatable("drivekraft.cmd.leave_first"));
                        return 0;
                    }
                    client.send(() -> client.setScreen(new DrivekraftWorldsScreen(client.currentScreen)));
                    return 1;
                })));
    }

    private int status(FabricClientCommandSource src) {
        SessionRecord r = SessionManager.current();
        if (r == null) {
            src.sendFeedback(Text.translatable("drivekraft.cmd.no_session"));
        } else {
            src.sendFeedback(Text.literal("Drivekraft: ").formatted(Formatting.GOLD).append(Text.literal(r.manifest.name).formatted(Formatting.WHITE)));
            String how = switch (r.target) {
                case DIRECT -> "Playing straight from the USB drive";
                case USB_FOLDER, NEW_ON_USB -> "Playing a copy, saved back to the USB drive";
                case ARCHIVE -> "Playing an unpacked .drivekraft file, packed again when you leave";
                case SERVER -> "Server world, uploaded when you leave";
            };
            src.sendFeedback(Text.literal(" " + how).formatted(Formatting.GRAY));
            if (r.targetPath != null) src.sendFeedback(Text.literal(" Saves to: " + r.targetPath).formatted(Formatting.GRAY));
            src.sendFeedback(Text.literal(" World size: " + FileUtil.humanSize(FileUtil.size(r.worldDir()))).formatted(Formatting.GRAY));
            UsbDrive d = SessionManager.currentDrive();
            if (d != null) src.sendFeedback(Text.literal(" Drive: " + (d.present() ? d.summary() : d.label() + " - NOT CONNECTED")).formatted(d.present() ? Formatting.GRAY : Formatting.RED));
        }
        String sync = SyncQueue.status();
        if (!sync.isEmpty()) src.sendFeedback(Text.literal(" Server: " + sync).formatted(Formatting.LIGHT_PURPLE));
        return 1;
    }
}
