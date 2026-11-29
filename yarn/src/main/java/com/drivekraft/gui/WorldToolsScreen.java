package com.drivekraft.gui;

import com.drivekraft.config.DrivekraftConfig;
import com.drivekraft.drive.UsbDrive;
import com.drivekraft.session.SessionManager;
import com.drivekraft.tools.BackupTool;
import com.drivekraft.mc.Toasts;
import com.drivekraft.tools.WorldTools;
import com.drivekraft.world.FileUtil;
import com.drivekraft.world.WorldRef;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.NoticeScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Everything you can do with one Drivekraft world. */
public class WorldToolsScreen extends DkScreen {
    private final DrivekraftWorldsScreen parent;
    private final WorldRef world;
    private final List<UsbDrive> drives;

    private volatile String driveLine;

    private record Action(String key, Runnable run, boolean enabled) {}

    public WorldToolsScreen(DrivekraftWorldsScreen parent, WorldRef world, List<UsbDrive> drives) {
        super(Txt.tr("drivekraft.tools.title", world.name));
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
                a.add(new Action("backups", () -> Nav.open(new BackupsScreen(this, world)), true));
                a.add(new Action("verify", this::verify, true));
                a.add(new Action(folder ? "to_archive" : "to_folder", this::convert, world.drive != null));
                a.add(new Action("copy_local", this::copyLocal, true));
                a.add(new Action("export", this::export, true));
                a.add(new Action("upload", this::upload, server));
                a.add(new Action("rename", this::rename, true));
                a.add(new Action(folder ? "open_folder" : "show_file", () -> Ids.openPath(folder ? world.path : world.path.getParent()), true));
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
                a.add(new Action("open_folder", () -> Ids.openPath(world.path), true));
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
                    driveLine = d.summary() + "  •  Drivekraft uses " + FileUtil.humanSize(d.usedByDrivekraft()), com.drivekraft.Drivekraft.io());
        }
        List<Action> actions = actions();
        int top = 76;
        for (int i = 0; i < actions.size(); i++) {
            Action act = actions.get(i);
            int x = width / 2 - 154 + (i % 2) * 158;
            int y = top + (i / 2) * 24;
            ButtonWidget b = add(Widgets.builder(Txt.tr("drivekraft.tool." + act.key()), btn -> act.run().run())
                    .dimensions(x, y, 150, 20)
                    .tooltip(Widgets.tip(Txt.tr("drivekraft.tool." + act.key() + ".tip")))
                    .build());
            b.active = act.enabled();
        }
        add(Widgets.builder(Txt.tr("gui.done"), b -> close()).dimensions(width / 2 - 100, height - 28, 200, 20).build());
    }

    //#if MC < 1.18
    @Override
    public void onClose() {
        close();
    }
    //#endif

    //#if MC >= 1.18
    @Override
    //#endif
    public void close() {
        Nav.open(parent);
        parent.refresh();
    }

    // ------------------------------------------------------------------------------------- actions

    private void done(Text message) {
        Toasts.info(Txt.tr("drivekraft.title"), message);
        Nav.open(parent);
        parent.refresh();
    }

    private void notice(Text message) {
        Nav.open(new NoticeScreen(() -> Nav.open(this), title, message));
    }

    private void backup() {
        TaskScreen.run(this, Txt.tr("drivekraft.tool.backup"), p -> BackupTool.backup(world, p),
                out -> notice(Txt.tr("drivekraft.msg.backup_done", out.getFileName().toString())));
    }

    private void verify() {
        TaskScreen.run(this, Txt.tr("drivekraft.tool.verify"), p -> WorldTools.verify(world, p),
                report -> notice(Txt.tr("drivekraft.msg.verify_ok", report)));
    }

    private void convert() {
        boolean folder = world.kind == WorldRef.Kind.USB_FOLDER;
        TaskScreen.run(this, Txt.tr("drivekraft.tool." + (folder ? "to_archive" : "to_folder")),
                p -> folder ? WorldTools.folderToArchive(world, p) : WorldTools.archiveToFolder(world, p),
                out -> done(Txt.tr("drivekraft.msg.converted", out.getFileName().toString())));
    }

    private void copyLocal() {
        TaskScreen.run(this, Txt.tr("drivekraft.tool.copy_local"), p -> WorldTools.copyToComputer(world, p),
                out -> notice(Txt.tr("drivekraft.msg.copied_local", out.getFileName().toString())));
    }

    private void export() {
        Path out = FileDialogs.saveWorldFile(Txt.tr("drivekraft.tool.export").getString(), FileUtil.safeName(world.name) + ".drivekraft");
        if (out == null) return;
        TaskScreen.run(this, Txt.tr("drivekraft.tool.export"), p -> {
            WorldTools.exportArchive(world, out, p);
            return out;
        }, o -> {
            com.drivekraft.tools.Downloads.add(o);
            Nav.open(new DownloadsScreen(this, o));
        });
    }

    private void upload() {
        TaskScreen.run(this, Txt.tr("drivekraft.tool.upload"), p -> {
            WorldTools.uploadToServer(world, p);
            return null;
        }, o -> done(Txt.tr("drivekraft.msg.upload_queued")));
    }

    private void download() {
        if (drives.size() == 1) {
            downloadTo(drives.get(0));
        } else {
            Nav.open(new ChoiceScreen(this, Txt.tr("drivekraft.pick_drive.title"), Txt.tr("drivekraft.pick_drive.download"),
                    drives.stream().map(d -> (Text) Txt.lit(d.summary())).toList(), i -> downloadTo(drives.get(i))));
        }
    }

    private void downloadTo(UsbDrive drive) {
        TaskScreen.run(this, Txt.tr("drivekraft.tool.download"), p -> WorldTools.downloadToDrive(world, drive, p),
                out -> {
                    com.drivekraft.tools.Downloads.add(out);
                    done(Txt.tr("drivekraft.msg.downloaded", drive.label()));
                });
    }

    private void rename() {
        Nav.open(new RenameScreen(this, world.name, name -> TaskScreen.run(this, Txt.tr("drivekraft.tool.rename"), p -> {
            WorldTools.rename(world, name);
            return name;
        }, n -> done(Txt.tr("drivekraft.msg.renamed", n)))));
    }

    private void keepLocal() {
        TaskScreen.run(this, Txt.tr("drivekraft.tool.keep_local"), p -> SessionManager.keepLocally(world.record, p),
                out -> done(Txt.tr("drivekraft.msg.copied_local", out.getFileName().toString())));
    }

    private void delete() {
        Text question = Txt.tr(world.kind == WorldRef.Kind.UNSYNCED ? "drivekraft.confirm.discard" : "drivekraft.confirm.delete", world.name);
        Nav.open(new ConfirmScreen(yes -> {
            if (!yes) {
                Nav.open(this);
                return;
            }
            TaskScreen.run(this, Txt.tr("drivekraft.tool.delete"), p -> {
                WorldTools.delete(world);
                return null;
            }, o -> done(Txt.tr("drivekraft.msg.deleted", world.name)));
        }, Txt.tr("drivekraft.confirm.title"), question.copy().append("\n").append(Txt.tr("drivekraft.confirm.forever").formatted(Formatting.RED)),
                Txt.tr("selectWorld.deleteButton"), Txt.tr("gui.cancel")));
    }

    @Override
    public void render(GuiCtx context, int mouseX, int mouseY, float delta) {
        //#if MC < 1.20.2
        renderBackground(context);
        //#endif
        super.render(context, mouseX, mouseY, delta);
        new Gfx(context).drawCenteredTextWithShadow(textRenderer, title, width / 2, 10, 0xFFFFFF);
        String where = switch (world.kind) {
            case USB_FOLDER, ARCHIVE -> world.path.toString();
            case SERVER -> DrivekraftConfig.get().serverUrl;
            case UNSYNCED -> world.record.targetPath == null ? "" : "-> " + world.record.targetPath;
        };
        if (textRenderer.getWidth(where) > width - 20) {
            where = "..." + textRenderer.trimToWidth(new StringBuilder(where).reverse().toString(), width - 40);
            where = "..." + new StringBuilder(where.substring(3)).reverse();
        }
        new Gfx(context).drawCenteredTextWithShadow(textRenderer, Txt.lit(where).formatted(Formatting.GRAY), width / 2, 26, 0xFFFFFF);
        String size = world.sizeBytes >= 0 ? FileUtil.humanSize(world.sizeBytes) : "?";
        Text info = Txt.lit(size + "  •  ").append(world.onUsb() ? Txt.tr(world.mode().translationKey()) : Txt.lit(world.kind.name()))
                .append("  •  id " + world.id.substring(0, Math.min(8, world.id.length())));
        new Gfx(context).drawCenteredTextWithShadow(textRenderer, info.copy().formatted(Formatting.GRAY), width / 2, 38, 0xFFFFFF);
        if (driveLine != null) {
            new Gfx(context).drawCenteredTextWithShadow(textRenderer, Txt.lit(driveLine).formatted(Formatting.DARK_GRAY), width / 2, 50, 0xFFFFFF);
        }
    }
}
