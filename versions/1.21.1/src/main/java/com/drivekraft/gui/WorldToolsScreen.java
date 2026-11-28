package com.drivekraft.gui;

import com.drivekraft.config.DrivekraftConfig;
import com.drivekraft.drive.UsbDrive;
import com.drivekraft.session.SessionManager;
import com.drivekraft.tools.BackupTool;
import com.drivekraft.mc.Toasts;
import com.drivekraft.tools.WorldTools;
import com.drivekraft.world.FileUtil;
import com.drivekraft.world.WorldRef;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.NoticeScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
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
        super(Text.translatable("drivekraft.tools.title", world.name));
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
                a.add(new Action("backups", () -> client.setScreen(new BackupsScreen(this, world)), true));
                a.add(new Action("verify", this::verify, true));
                a.add(new Action(folder ? "to_archive" : "to_folder", this::convert, world.drive != null));
                a.add(new Action("copy_local", this::copyLocal, true));
                a.add(new Action("export", this::export, true));
                a.add(new Action("upload", this::upload, server));
                a.add(new Action("rename", this::rename, true));
                a.add(new Action(folder ? "open_folder" : "show_file", () -> Util.getOperatingSystem().open(folder ? world.path : world.path.getParent()), true));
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
                a.add(new Action("open_folder", () -> Util.getOperatingSystem().open(world.path), true));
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
                    driveLine = d.summary() + "  •  Drivekraft uses " + FileUtil.humanSize(d.usedByDrivekraft()), Util.getIoWorkerExecutor());
        }
        List<Action> actions = actions();
        int top = 76;
        for (int i = 0; i < actions.size(); i++) {
            Action act = actions.get(i);
            int x = width / 2 - 154 + (i % 2) * 158;
            int y = top + (i / 2) * 24;
            ButtonWidget b = addDrawableChild(ButtonWidget.builder(Text.translatable("drivekraft.tool." + act.key()), btn -> act.run().run())
                    .dimensions(x, y, 150, 20)
                    .tooltip(Tooltip.of(Text.translatable("drivekraft.tool." + act.key() + ".tip")))
                    .build());
            b.active = act.enabled();
        }
        addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, b -> close()).dimensions(width / 2 - 100, height - 28, 200, 20).build());
    }

    @Override
    public void close() {
        client.setScreen(parent);
        parent.refresh();
    }

    // ------------------------------------------------------------------------------------- actions

    private void done(Text message) {
        Toasts.info(Text.translatable("drivekraft.title"), message);
        client.setScreen(parent);
        parent.refresh();
    }

    private void notice(Text message) {
        client.setScreen(new NoticeScreen(() -> client.setScreen(this), title, message));
    }

    private void backup() {
        TaskScreen.run(this, Text.translatable("drivekraft.tool.backup"), p -> BackupTool.backup(world, p),
                out -> notice(Text.translatable("drivekraft.msg.backup_done", out.getFileName().toString())));
    }

    private void verify() {
        TaskScreen.run(this, Text.translatable("drivekraft.tool.verify"), p -> WorldTools.verify(world, p),
                report -> notice(Text.translatable("drivekraft.msg.verify_ok", report)));
    }

    private void convert() {
        boolean folder = world.kind == WorldRef.Kind.USB_FOLDER;
        TaskScreen.run(this, Text.translatable("drivekraft.tool." + (folder ? "to_archive" : "to_folder")),
                p -> folder ? WorldTools.folderToArchive(world, p) : WorldTools.archiveToFolder(world, p),
                out -> done(Text.translatable("drivekraft.msg.converted", out.getFileName().toString())));
    }

    private void copyLocal() {
        TaskScreen.run(this, Text.translatable("drivekraft.tool.copy_local"), p -> WorldTools.copyToComputer(world, p),
                out -> notice(Text.translatable("drivekraft.msg.copied_local", out.getFileName().toString())));
    }

    private void export() {
        Path out = FileDialogs.saveWorldFile(Text.translatable("drivekraft.tool.export").getString(), FileUtil.safeName(world.name) + ".drivekraft");
        if (out == null) return;
        TaskScreen.run(this, Text.translatable("drivekraft.tool.export"), p -> {
            WorldTools.exportArchive(world, out, p);
            return out;
        }, o -> notice(Text.translatable("drivekraft.msg.exported", o.toString())));
    }

    private void upload() {
        TaskScreen.run(this, Text.translatable("drivekraft.tool.upload"), p -> {
            WorldTools.uploadToServer(world, p);
            return null;
        }, o -> done(Text.translatable("drivekraft.msg.upload_queued")));
    }

    private void download() {
        if (drives.size() == 1) {
            downloadTo(drives.get(0));
        } else {
            client.setScreen(new ChoiceScreen(this, Text.translatable("drivekraft.pick_drive.title"), Text.translatable("drivekraft.pick_drive.download"),
                    drives.stream().map(d -> (Text) Text.literal(d.summary())).toList(), i -> downloadTo(drives.get(i))));
        }
    }

    private void downloadTo(UsbDrive drive) {
        TaskScreen.run(this, Text.translatable("drivekraft.tool.download"), p -> WorldTools.downloadToDrive(world, drive, p),
                out -> done(Text.translatable("drivekraft.msg.downloaded", drive.label())));
    }

    private void rename() {
        client.setScreen(new RenameScreen(this, world.name, name -> TaskScreen.run(this, Text.translatable("drivekraft.tool.rename"), p -> {
            WorldTools.rename(world, name);
            return name;
        }, n -> done(Text.translatable("drivekraft.msg.renamed", n)))));
    }

    private void keepLocal() {
        TaskScreen.run(this, Text.translatable("drivekraft.tool.keep_local"), p -> SessionManager.keepLocally(world.record, p),
                out -> done(Text.translatable("drivekraft.msg.copied_local", out.getFileName().toString())));
    }

    private void delete() {
        Text question = Text.translatable(world.kind == WorldRef.Kind.UNSYNCED ? "drivekraft.confirm.discard" : "drivekraft.confirm.delete", world.name);
        client.setScreen(new ConfirmScreen(yes -> {
            if (!yes) {
                client.setScreen(this);
                return;
            }
            TaskScreen.run(this, Text.translatable("drivekraft.tool.delete"), p -> {
                WorldTools.delete(world);
                return null;
            }, o -> done(Text.translatable("drivekraft.msg.deleted", world.name)));
        }, Text.translatable("drivekraft.confirm.title"), question.copy().append("\n").append(Text.translatable("drivekraft.confirm.forever").formatted(Formatting.RED)),
                Text.translatable("selectWorld.deleteButton"), ScreenTexts.CANCEL));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 10, 0xFFFFFF);
        String where = switch (world.kind) {
            case USB_FOLDER, ARCHIVE -> world.path.toString();
            case SERVER -> DrivekraftConfig.get().serverUrl;
            case UNSYNCED -> world.record.targetPath == null ? "" : "-> " + world.record.targetPath;
        };
        if (textRenderer.getWidth(where) > width - 20) {
            where = "..." + textRenderer.trimToWidth(new StringBuilder(where).reverse().toString(), width - 40);
            where = "..." + new StringBuilder(where.substring(3)).reverse();
        }
        context.drawCenteredTextWithShadow(textRenderer, Text.literal(where).formatted(Formatting.GRAY), width / 2, 26, 0xFFFFFF);
        String size = world.sizeBytes >= 0 ? FileUtil.humanSize(world.sizeBytes) : "?";
        Text info = Text.literal(size + "  •  ").append(world.onUsb() ? Text.translatable(world.mode().translationKey()) : Text.literal(world.kind.name()))
                .append("  •  id " + world.id.substring(0, Math.min(8, world.id.length())));
        context.drawCenteredTextWithShadow(textRenderer, info.copy().formatted(Formatting.GRAY), width / 2, 38, 0xFFFFFF);
        if (driveLine != null) {
            context.drawCenteredTextWithShadow(textRenderer, Text.literal(driveLine).formatted(Formatting.DARK_GRAY), width / 2, 50, 0xFFFFFF);
        }
    }
}
