package com.drivekraft.gui;

import com.drivekraft.mc.Compat;
import com.drivekraft.config.DrivekraftConfig;
import com.drivekraft.drive.UsbDrive;
import com.drivekraft.session.SessionManager;
import com.drivekraft.tools.BackupTool;
import com.drivekraft.mc.Toasts;
import com.drivekraft.tools.WorldTools;
import com.drivekraft.world.FileUtil;
import com.drivekraft.world.WorldRef;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.util.Util;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Everything you can do with one Drivekraft world. */
public class WorldToolsScreen extends Screen {
    private final DrivekraftWorldsScreen parent;
    private final WorldRef world;
    private final List<UsbDrive> drives;

    private volatile String driveLine;

    private record Action(String key, Runnable run, boolean enabled) {}

    public WorldToolsScreen(DrivekraftWorldsScreen parent, WorldRef world, List<UsbDrive> drives) {
        super(Component.translatable("drivekraft.tools.title", world.name));
        this.parent = parent;
        this.world = world;
        this.drives = drives;
    }

    private List<Action> actions() {
        boolean server = DrivekraftConfig.get().serverEnabled();
        List<Action> a = new ArrayList<>();
        switch (world.kind) {
            case USB_FOLDER, ARCHIVE -> {
                boolean folder = world.kind == WorldRef.Kind.USB_FOLDER;
                a.add(new Action("backup", this::backup, true));
                a.add(new Action("backups", () -> Compat.setScreen(new BackupsScreen(this, world)), true));
                a.add(new Action("verify", this::verify, true));
                a.add(new Action(folder ? "to_archive" : "to_folder", this::convert, world.drive != null));
                a.add(new Action("copy_local", this::copyLocal, true));
                a.add(new Action("export", this::export, true));
                a.add(new Action("upload", this::upload, server));
                a.add(new Action("rename", this::rename, true));
                a.add(new Action(folder ? "open_folder" : "show_file", () -> Compat.openPath(folder ? world.path : world.path.getParent()), true));
                a.add(new Action("delete", this::delete, true));
            }
            case SERVER -> {
                a.add(new Action("download", this::download, !drives.isEmpty()));
                a.add(new Action("copy_local", this::copyLocal, true));
                a.add(new Action("export", this::export, true));
                a.add(new Action("delete_server", this::delete, true));
            }
            case UNSYNCED -> {
                a.add(new Action("retry_save", () -> WorldLauncher.play(parent, world), true));
                a.add(new Action("keep_local", this::keepLocal, true));
                a.add(new Action("verify", this::verify, true));
                a.add(new Action("open_folder", () -> Compat.openPath(world.path), true));
                a.add(new Action("discard", this::delete, true));
            }
        }
        return a;
    }

    @Override
    protected void init() {
        if (world.drive != null && driveLine == null) {
            driveLine = world.drive.summary();
            UsbDrive d = world.drive;
            java.util.concurrent.CompletableFuture.runAsync(() ->
                    driveLine = d.summary() + "  •  Drivekraft uses " + FileUtil.humanSize(d.usedByDrivekraft()), Util.ioPool());
        }
        List<Action> actions = actions();
        int top = 76;
        for (int i = 0; i < actions.size(); i++) {
            Action act = actions.get(i);
            int x = width / 2 - 154 + (i % 2) * 158;
            int y = top + (i / 2) * 24;
            Button b = addRenderableWidget(Button.builder(Component.translatable("drivekraft.tool." + act.key()), btn -> act.run().run())
                    .bounds(x, y, 150, 20)
                    .tooltip(Tooltip.create(Component.translatable("drivekraft.tool." + act.key() + ".tip")))
                    .build());
            b.active = act.enabled();
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(width / 2 - 100, height - 28, 200, 20).build());
    }

    @Override
    public void onClose() {
        Compat.setScreen(parent);
        parent.refresh();
    }

    // ------------------------------------------------------------------------------------- actions

    private void done(Component message) {
        Toasts.info(Component.translatable("drivekraft.title"), message);
        Compat.setScreen(parent);
        parent.refresh();
    }

    private void notice(Component message) {
        Compat.setScreen(new AlertScreen(() -> Compat.setScreen(this), title, message));
    }

    private void backup() {
        TaskScreen.run(this, Component.translatable("drivekraft.tool.backup"), p -> BackupTool.backup(world, p),
                out -> notice(Component.translatable("drivekraft.msg.backup_done", out.getFileName().toString())));
    }

    private void verify() {
        TaskScreen.run(this, Component.translatable("drivekraft.tool.verify"), p -> WorldTools.verify(world, p),
                report -> notice(Component.translatable("drivekraft.msg.verify_ok", report)));
    }

    private void convert() {
        boolean folder = world.kind == WorldRef.Kind.USB_FOLDER;
        TaskScreen.run(this, Component.translatable("drivekraft.tool." + (folder ? "to_archive" : "to_folder")),
                p -> folder ? WorldTools.folderToArchive(world, p) : WorldTools.archiveToFolder(world, p),
                out -> done(Component.translatable("drivekraft.msg.converted", out.getFileName().toString())));
    }

    private void copyLocal() {
        TaskScreen.run(this, Component.translatable("drivekraft.tool.copy_local"), p -> WorldTools.copyToComputer(world, p),
                out -> notice(Component.translatable("drivekraft.msg.copied_local", out.getFileName().toString())));
    }

    private void export() {
        Path out = FileDialogs.saveWorldFile(Component.translatable("drivekraft.tool.export").getString(), FileUtil.safeName(world.name) + ".drivekraft");
        if (out == null) return;
        TaskScreen.run(this, Component.translatable("drivekraft.tool.export"), p -> {
            WorldTools.exportArchive(world, out, p);
            return out;
        }, o -> {
            com.drivekraft.tools.Downloads.add(o);
            Compat.setScreen(new DownloadsScreen(this, o));
        });
    }

    private void upload() {
        TaskScreen.run(this, Component.translatable("drivekraft.tool.upload"), p -> {
            WorldTools.uploadToServer(world, p);
            return null;
        }, o -> done(Component.translatable("drivekraft.msg.upload_queued")));
    }

    private void download() {
        if (drives.size() == 1) {
            downloadTo(drives.get(0));
        } else {
            Compat.setScreen(new ChoiceScreen(this, Component.translatable("drivekraft.pick_drive.title"), Component.translatable("drivekraft.pick_drive.download"),
                    drives.stream().map(d -> (Component) Component.literal(d.summary())).toList(), i -> downloadTo(drives.get(i))));
        }
    }

    private void downloadTo(UsbDrive drive) {
        TaskScreen.run(this, Component.translatable("drivekraft.tool.download"), p -> WorldTools.downloadToDrive(world, drive, p),
                out -> {
                    com.drivekraft.tools.Downloads.add(out);
                    done(Component.translatable("drivekraft.msg.downloaded", drive.label()));
                });
    }

    private void rename() {
        Compat.setScreen(new RenameScreen(this, world.name, name -> TaskScreen.run(this, Component.translatable("drivekraft.tool.rename"), p -> {
            WorldTools.rename(world, name);
            return name;
        }, n -> done(Component.translatable("drivekraft.msg.renamed", n)))));
    }

    private void keepLocal() {
        TaskScreen.run(this, Component.translatable("drivekraft.tool.keep_local"), p -> SessionManager.keepLocally(world.record, p),
                out -> done(Component.translatable("drivekraft.msg.copied_local", out.getFileName().toString())));
    }

    private void delete() {
        Component question = Component.translatable(world.kind == WorldRef.Kind.UNSYNCED ? "drivekraft.confirm.discard" : "drivekraft.confirm.delete", world.name);
        Compat.setScreen(new ConfirmScreen(yes -> {
            if (!yes) {
                Compat.setScreen(this);
                return;
            }
            TaskScreen.run(this, Component.translatable("drivekraft.tool.delete"), p -> {
                WorldTools.delete(world);
                return null;
            }, o -> done(Component.translatable("drivekraft.msg.deleted", world.name)));
        }, Component.translatable("drivekraft.confirm.title"), question.copy().append("\n").append(Component.translatable("drivekraft.confirm.forever").withStyle(ChatFormatting.RED)),
                Component.translatable("selectWorld.deleteButton"), CommonComponents.GUI_CANCEL));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        super.extractRenderState(context, mouseX, mouseY, delta);
        context.centeredText(font, title, width / 2, 10, 0xFFFFFFFF);
        String where = switch (world.kind) {
            case USB_FOLDER, ARCHIVE -> world.path.toString();
            case SERVER -> DrivekraftConfig.get().serverUrl;
            case UNSYNCED -> world.record.targetPath == null ? "" : "-> " + world.record.targetPath;
        };
        if (font.width(where) > width - 20) {
            where = "..." + font.plainSubstrByWidth(new StringBuilder(where).reverse().toString(), width - 40);
            where = "..." + new StringBuilder(where.substring(3)).reverse();
        }
        context.centeredText(font, Component.literal(where).withStyle(ChatFormatting.GRAY), width / 2, 26, 0xFFFFFFFF);
        String size = world.sizeBytes >= 0 ? FileUtil.humanSize(world.sizeBytes) : "?";
        Component info = Component.literal(size + "  •  ").append(world.onUsb() ? Component.translatable(world.mode().translationKey()) : Component.literal(world.kind.name()))
                .append("  •  id " + world.id.substring(0, Math.min(8, world.id.length())));
        context.centeredText(font, info.copy().withStyle(ChatFormatting.GRAY), width / 2, 38, 0xFFFFFFFF);
        if (driveLine != null) {
            context.centeredText(font, Component.literal(driveLine).withStyle(ChatFormatting.DARK_GRAY), width / 2, 50, 0xFFFFFFFF);
        }
    }
}
