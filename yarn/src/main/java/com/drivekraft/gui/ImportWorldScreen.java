package com.drivekraft.gui;

import com.drivekraft.drive.UsbDrive;
import com.drivekraft.mc.Toasts;
import com.drivekraft.tools.WorldTools;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.AlwaysSelectedEntryListWidget;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Util;
import net.minecraft.world.level.storage.LevelStorage;
import net.minecraft.world.level.storage.LevelSummary;

import java.nio.file.Path;
import java.text.DateFormat;
import java.util.Date;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** "Add World": put a world from this computer on a USB drive, or open a .drivekraft file. */
public class ImportWorldScreen extends DkScreen {
    private static final DateFormat DATE = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT);
    private final DrivekraftWorldsScreen parent;
    private final List<UsbDrive> drives;
    private LocalList list;
    private UsbDrive target;
    private boolean asArchive;
    private ButtonWidget copy;
    private ButtonWidget move;
    private ButtonWidget saveFile;
    private List<LevelSummary> summaries;
    private String preselect;

    public ImportWorldScreen(DrivekraftWorldsScreen parent, List<UsbDrive> drives) {
        this(parent, drives, null);
    }

    /** @param preselect folder name of the local world to select (from the vanilla world list) */
    public ImportWorldScreen(DrivekraftWorldsScreen parent, List<UsbDrive> drives, String preselect) {
        super(Txt.tr("drivekraft.import.title"));
        this.parent = parent;
        this.drives = drives;
        this.preselect = preselect;
        this.target = drives.isEmpty() ? null : drives.get(0);
    }

    @Override
    protected void init() {
        list = add(new LocalList(client, width, height - 112, 32));
        if (summaries == null) {
            LevelStorage storage = client.getLevelStorage();
            CompletableFuture.supplyAsync(() -> {
                try {
                    return Levels.summaries(storage);
                } catch (Exception e) {
                    return List.<LevelSummary>of();
                }
            }, com.drivekraft.Drivekraft.io()).thenAcceptAsync(s -> {
                summaries = s.stream().filter(x -> !x.isLocked()).sorted().toList();
                list.fill(summaries);
            }, client);
        } else {
            list.fill(summaries);
        }

        int l = width / 2 - 154;
        if (!drives.isEmpty()) {
            add(Widgets.<UsbDrive>cycle(d -> Txt.lit(d.label()), target, drives)
                    .build(l, height - 76, 150, 20, Txt.tr("drivekraft.import.to"), (b, d) -> target = d));
        }
        add(Widgets.<Boolean>cycle(v -> Txt.tr(v ? "drivekraft.import.as_archive" : "drivekraft.import.as_folder"), asArchive, List.of(false, true))
                .tooltip(v -> Widgets.tip(Txt.tr(v ? "drivekraft.import.as_archive.tip" : "drivekraft.import.as_folder.tip")))
                .build(l + 158, height - 76, 150, 20, Txt.tr("drivekraft.import.as"), (b, v) -> asArchive = v));

        copy = add(Widgets.builder(Txt.tr("drivekraft.import.copy"), b -> doImport(false))
                .dimensions(l, height - 52, 150, 20).tooltip(Widgets.tip(Txt.tr("drivekraft.import.copy.tip"))).build());
        move = add(Widgets.builder(Txt.tr("drivekraft.import.move"), b -> confirmMove())
                .dimensions(l + 158, height - 52, 150, 20).tooltip(Widgets.tip(Txt.tr("drivekraft.import.move.tip"))).build());
        saveFile = add(Widgets.builder(Txt.tr("drivekraft.import.save_file"), b -> saveAsFile())
                .dimensions(l, height - 28, 100, 20).tooltip(Widgets.tip(Txt.tr("drivekraft.import.save_file.tip"))).build());
        add(Widgets.builder(Txt.tr("drivekraft.import.open_file"), b -> {
            Path f = FileDialogs.openWorldFile(Txt.tr("drivekraft.import.open_file").getString());
            if (f != null) WorldLauncher.playFile(parent, f);
        }).dimensions(l + 104, height - 28, 100, 20).tooltip(Widgets.tip(Txt.tr("drivekraft.import.open_file.tip"))).build());
        add(Widgets.builder(Txt.tr("gui.back"), b -> close()).dimensions(l + 208, height - 28, 100, 20).build());
        updateButtons();
    }

    private void updateButtons() {
        boolean ok = target != null && Nav.selected(list) != null;
        copy.active = ok;
        move.active = ok;
        saveFile.active = Nav.selected(list) != null;
    }

    private void saveAsFile() {
        LocalList.Entry e = Nav.selected(list);
        if (e == null) return;
        Path out = FileDialogs.saveWorldFile(Txt.tr("drivekraft.import.save_file").getString(),
                com.drivekraft.world.FileUtil.safeName(e.summary.getDisplayName()) + ".drivekraft");
        if (out == null) return;
        Path dir = client.getLevelStorage().getSavesDirectory().resolve(e.summary.getName());
        TaskScreen.run(this, Txt.tr("drivekraft.import.save_file"), p -> {
            WorldTools.exportLocal(dir, e.summary.getDisplayName(), out, p);
            return out;
        }, o -> {
            com.drivekraft.tools.Downloads.add(o);
            Nav.open(new DownloadsScreen(this, o));
        });
    }

    private void confirmMove() {
        LocalList.Entry e = Nav.selected(list);
        if (e == null) return;
        Nav.open(new ConfirmScreen(yes -> {
            if (yes) doImport(true);
            else Nav.open(this);
        }, Txt.tr("drivekraft.import.move"), Txt.tr("drivekraft.confirm.move", e.summary.getDisplayName(), target.label())));
    }

    private void doImport(boolean moveIt) {
        LocalList.Entry e = Nav.selected(list);
        if (e == null || target == null) return;
        Path dir = client.getLevelStorage().getSavesDirectory().resolve(e.summary.getName());
        UsbDrive drive = target;
        boolean archive = asArchive;
        TaskScreen.run(this, Txt.tr(moveIt ? "drivekraft.import.move" : "drivekraft.import.copy"),
                p -> WorldTools.importLocal(dir, e.summary.getDisplayName(), drive, archive, moveIt, p),
                out -> {
                    Toasts.info(Txt.tr("drivekraft.title"), Txt.tr("drivekraft.msg.imported", e.summary.getDisplayName(), drive.label()));
                    close();
                });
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

    @Override
    public void render(GuiCtx context, int mouseX, int mouseY, float delta) {
        //#if MC < 1.20.2
        renderBackground(context);
        //#endif
        super.render(context, mouseX, mouseY, delta);
        new Gfx(context).drawCenteredTextWithShadow(textRenderer, title, width / 2, 8, 0xFFFFFF);
        new Gfx(context).drawCenteredTextWithShadow(textRenderer, Txt.tr("drivekraft.import.subtitle").formatted(Formatting.GRAY), width / 2, 19, 0xFFFFFF);
        if (drives.isEmpty()) {
            new Gfx(context).drawCenteredTextWithShadow(textRenderer, Txt.tr("drivekraft.status.no_drive").formatted(Formatting.YELLOW), width / 2, height - 70, 0xFFFFFF);
        }
    }

    class LocalList extends AlwaysSelectedEntryListWidget<LocalList.Entry> {
        LocalList(MinecraftClient client, int width, int height, int y) {
            //#if MC >= 1.20.3
        super(client, width, height, y, 26);
        //#else
        super(client, width, y + height, y, y + height, 26);
        //#endif
        }

        void fill(List<LevelSummary> worlds) {
            clearEntries();
            for (LevelSummary s : worlds) {
                Entry e = new Entry(s);
                addEntry(e);
                if (s.getName().equals(preselect)) {
                    setSelected(e);
                    centerScrollOn(e);
                }
            }
        }

        @Override
        public void setSelected(Entry entry) {
            super.setSelected(entry);
            if (copy != null) updateButtons();
        }

        @Override
        public int getRowWidth() {
            return 270;
        }

        class Entry extends AlwaysSelectedEntryListWidget.Entry<Entry> {
            final LevelSummary summary;

            Entry(LevelSummary summary) {
                this.summary = summary;
            }

            //#if MC >= 1.17
            @Override
            //#endif
            public Text getNarration() {
                return Txt.lit(summary.getDisplayName());
            }

            @Override
            //#if MC >= 1.21.9
            public void render(GuiCtx context, int mouseX, int mouseY, boolean hovered, float tickDelta) {
                int x = getContentX();
                int y = getContentY();
            //#else
            public void render(GuiCtx context, int index, int y, int x, int entryWidth, int entryHeight, int mouseX, int mouseY, boolean hovered, float tickDelta) {
            //#endif
                new Gfx(context).drawText(textRenderer, summary.getDisplayName(), x + 4, y + 2, 0xFFFFFF, false);
                String info = summary.getName() + "  •  " + DATE.format(new Date(summary.getLastPlayed()));
                new Gfx(context).drawText(textRenderer, Txt.lit(info).append("  •  ").append(summary.getVersion()), x + 4, y + 13, 0x808080, false);
            }

            @Override
            //#if MC >= 1.21.9
            public boolean mouseClicked(net.minecraft.client.gui.Click click, boolean doubleClick) {
            //#else
            public boolean mouseClicked(double mouseX, double mouseY, int button) {
            //#endif
                LocalList.this.setSelected(this);
                return true;
            }
        }
    }
}
