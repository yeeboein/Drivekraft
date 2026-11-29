package com.drivekraft;

import com.drivekraft.gui.Nav;
import com.drivekraft.gui.Txt;
import com.drivekraft.config.DrivekraftConfig;
import com.drivekraft.drive.DriveScanner;
import com.drivekraft.drive.UsbDrive;
import com.drivekraft.gui.DrivekraftWorldsScreen;
import com.drivekraft.gui.IconButton;
import com.drivekraft.gui.Widgets;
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
//#if MC >= 1.19
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
//#elif MC >= 1.17
import net.fabricmc.fabric.api.client.command.v1.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v1.FabricClientCommandSource;
//#endif
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
//#if MC >= 1.16.2
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
//#endif
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Optional;

//#if MC >= 1.19
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;
//#elif MC >= 1.17
import static net.fabricmc.fabric.api.client.command.v1.ClientCommandManager.literal;
//#endif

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

        //#if MC >= 1.16.2
        // "Drivekraft Worlds" buttons in the title and world selection screens
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> addMenuButtons(screen, width, height, Screens.getButtons(screen)::add));
        //#endif

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            if (server instanceof IntegratedServer) SessionManager.onServerStarted(new McServer(server));
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            if (server instanceof IntegratedServer) SessionManager.onServerStopped(new McServer(server));
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> SessionManager.onServerTick(new McServer(server)));

        ClientTickEvents.END_CLIENT_TICK.register(this::clientTick);
        //#if MC >= 1.19
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> registerCommands(dispatcher));
        //#elif MC >= 1.17
        registerCommands(ClientCommandManager.DISPATCHER);
        //#endif
    }

    /** Adds the Drivekraft buttons to vanilla screens (through Fabric's screen API, or a mixin on old versions). */
    public static void addMenuButtons(Screen screen, int width, int height, java.util.function.Consumer<GuiWidget> add) {
        if (screen instanceof SelectWorldScreen) {
            int w = Math.min(110, width / 2 - 112);
            boolean fits = w >= 70;
            ButtonWidget button = Widgets.builder(Txt.tr("drivekraft.button.open_menu"),
                            b -> Nav.open(new DrivekraftWorldsScreen(screen)))
                    .dimensions(6, fits ? 22 : 2, fits ? w : 100, fits ? 20 : 18)
                    .tooltip(Widgets.tip(Txt.tr("drivekraft.button.open_menu.tip")))
                    .build();
            add.accept(button);
            // "→ Drivekraft": turn the selected world into a Drivekraft world (USB folder, .drivekraft file...)
            int rx = width / 2 + 104;
            int rw = Math.min(110, width - rx - 6);
            boolean rfits = rw >= 70;
            add.accept(Widgets.builder(Txt.tr("drivekraft.button.convert"), b -> {
                        String selected = null;
                        for (var child : screen.children()) {
                            if (child instanceof WorldListWidget wl) {
                                selected = java.util.Optional.ofNullable((Object) Nav.selected(wl))
                                        .filter(e -> e instanceof com.drivekraft.mixin.WorldEntryAccessor)
                                        .map(e -> ((com.drivekraft.mixin.WorldEntryAccessor) e).drivekraft$level().getName()).orElse(null);
                            }
                        }
                        DrivekraftWorldsScreen dk = new DrivekraftWorldsScreen(screen);
                        Nav.open(new ImportWorldScreen(dk, DriveScanner.scan(), selected));
                    })
                    .dimensions(rfits ? rx : width - 106, rfits ? 22 : 2, rfits ? rw : 100, rfits ? 20 : 18)
                    .tooltip(Widgets.tip(Txt.tr("drivekraft.button.convert.tip")))
                    .build());
            drivekraft$playFromUsbButton(screen);
        } else if (screen instanceof TitleScreen) {
            // first start: ask whether Singleplayer should open Drivekraft Worlds
            if ("ask".equals(DrivekraftConfig.get().singleplayer) && !askedStartChoice) {
                askedStartChoice = true;
                MinecraftClient.getInstance().execute(() -> Nav.open(new net.minecraft.client.gui.screen.ConfirmScreen(yes -> {
                    DrivekraftConfig cfg = DrivekraftConfig.get();
                    cfg.singleplayer = yes ? "drivekraft" : "vanilla";
                    cfg.save();
                    Nav.open(new TitleScreen());
                }, Txt.tr("drivekraft.start.title"), Txt.tr("drivekraft.start.question"),
                        Txt.tr("drivekraft.start.yes"), Txt.tr("drivekraft.start.no"))));
            }
            // Shortcut left of "Singleplayer" - vanilla skips the world list when there are no local worlds,
            // so this is the way in for people who keep all their worlds on USB.
            add.accept(new IconButton(width / 2 - 124, height / 4 + 48, Txt.tr("drivekraft.button.open_menu"),
                    b -> Nav.open(new DrivekraftWorldsScreen(screen))));
        }
    }

    private static boolean askedStartChoice;

    /**
     * When a USB world is selected in the vanilla list, the vanilla Play button (which only knows worlds on this
     * computer) is swapped for "Play from USB" in the same place.
     */
    private static void drivekraft$playFromUsbButton(Screen screen) {
        ButtonWidget vanillaPlay = null;
        WorldListWidget list = null;
        for (var child : screen.children()) {
            if (child instanceof ButtonWidget b && b.getMessage().getString().equals(net.minecraft.world.level.storage.LevelSummary.SELECT_WORLD_TEXT.getString())) vanillaPlay = b;
            if (child instanceof WorldListWidget wl) list = wl;
        }
        if (vanillaPlay == null || list == null) return;
        ButtonWidget play = vanillaPlay;
        WorldListWidget worlds = list;
        ButtonWidget usbPlay = Widgets.builder(Txt.tr("drivekraft.button.play_usb"), b -> {
            if (Nav.selected(worlds) instanceof com.drivekraft.gui.UsbListEntries.Row row) row.play();
        }).dimensions(play.getX(), play.getY(), play.getWidth(), play.getHeight()).build();
        usbPlay.visible = false;
        Screens.getButtons(screen).add(usbPlay);
        ScreenEvents.afterTick(screen).register(s -> {
            boolean usb = Nav.selected(worlds) instanceof com.drivekraft.gui.UsbListEntries.Row;
            usbPlay.visible = usb;
            play.visible = !usb;
            usbPlay.setPosition(play.getX(), play.getY());
        });
    }

    private void clientTick(MinecraftClient client) {
        SessionManager.clientTick(client.world != null, client.world != null ? client.world.getTime() : 0);
        tick++;
        if (tick % 100 == 0) com.drivekraft.Drivekraft.io().execute(LaunchRequest::beat);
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
            Toasts.info(Txt.tr("drivekraft.toast.request.title"),
                    Txt.tr("drivekraft.toast.request.body", request.get().getFileName().toString()));
        }
    }

    //#if MC >= 1.17
    private void registerCommands(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(literal("drivekraft")
                .executes(ctx -> status(ctx.getSource()))
                .then(literal("status").executes(ctx -> status(ctx.getSource())))
                .then(literal("drives").executes(ctx -> {
                    var drives = DriveScanner.scan();
                    if (drives.isEmpty()) ctx.getSource().sendFeedback(Txt.tr("drivekraft.status.no_drive").formatted(Formatting.YELLOW));
                    for (UsbDrive d : drives) {
                        ctx.getSource().sendFeedback(Txt.lit("• " + d.summary() + "  [" + d.root() + "]").formatted(Formatting.AQUA));
                    }
                    return drives.size();
                }))
                .then(literal("sync").executes(ctx -> {
                    MinecraftClient client = ctx.getSource().getClient();
                    IntegratedServer server = client.getServer();
                    SessionRecord r = SessionManager.current();
                    if (server == null || r == null) {
                        ctx.getSource().sendError(Txt.tr("drivekraft.cmd.not_drivekraft"));
                        return 0;
                    }
                    if (r.target == SessionRecord.Target.DIRECT) {
                        ctx.getSource().sendFeedback(Txt.tr("drivekraft.cmd.direct"));
                        return 1;
                    }
                    if (r.target == SessionRecord.Target.SERVER) {
                        ctx.getSource().sendFeedback(Txt.tr("drivekraft.cmd.server_on_exit"));
                        return 1;
                    }
                    server.execute(() -> SessionManager.autoSync(new McServer(server), r));
                    ctx.getSource().sendFeedback(Txt.tr("drivekraft.cmd.syncing"));
                    return 1;
                }))
                .then(literal("menu").executes(ctx -> {
                    MinecraftClient client = ctx.getSource().getClient();
                    if (client.world != null) {
                        ctx.getSource().sendError(Txt.tr("drivekraft.cmd.leave_first"));
                        return 0;
                    }
                    client.send(() -> Nav.open(new DrivekraftWorldsScreen(client.currentScreen)));
                    return 1;
                })));
    }

    private int status(FabricClientCommandSource src) {
        SessionRecord r = SessionManager.current();
        if (r == null) {
            src.sendFeedback(Txt.tr("drivekraft.cmd.no_session"));
        } else {
            src.sendFeedback(Txt.lit("Drivekraft: ").formatted(Formatting.GOLD).append(Txt.lit(r.manifest.name).formatted(Formatting.WHITE)));
            String how = switch (r.target) {
                case DIRECT -> "Playing straight from the USB drive";
                case USB_FOLDER, NEW_ON_USB -> "Playing a copy, saved back to the USB drive";
                case ARCHIVE -> "Playing an unpacked .drivekraft file, packed again when you leave";
                case SERVER -> "Server world, uploaded when you leave";
            };
            src.sendFeedback(Txt.lit(" " + how).formatted(Formatting.GRAY));
            if (r.targetPath != null) src.sendFeedback(Txt.lit(" Saves to: " + r.targetPath).formatted(Formatting.GRAY));
            src.sendFeedback(Txt.lit(" World size: " + FileUtil.humanSize(FileUtil.size(r.worldDir()))).formatted(Formatting.GRAY));
            UsbDrive d = SessionManager.currentDrive();
            if (d != null) src.sendFeedback(Txt.lit(" Drive: " + (d.present() ? d.summary() : d.label() + " - NOT CONNECTED")).formatted(d.present() ? Formatting.GRAY : Formatting.RED));
        }
        String sync = SyncQueue.status();
        if (!sync.isEmpty()) src.sendFeedback(Txt.lit(" Server: " + sync).formatted(Formatting.LIGHT_PURPLE));
        return 1;
    }
    //#endif
}
