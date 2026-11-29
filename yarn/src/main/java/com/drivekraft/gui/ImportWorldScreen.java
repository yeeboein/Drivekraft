package com.drivekraft.gui;

import com.drivekraft.drive.UsbDrive;
import com.drivekraft.mc.Toasts;
import com.drivekraft.tools.WorldTools;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.AlwaysSelectedEntryListWidget;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.CyclingButtonWidget;
import net.minecraft.screen.ScreenTexts;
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
public class ImportWorldScreen extends Screen {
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
        super(Text.translatable("drivekraft.import.title"));
        this.parent = parent;
        this.drives = drives;
        this.preselect = preselect;
        this.target = drives.isEmpty() ? null : drives.get(0);
    }

    @Override
    protected void init() {
        list = addDrawableChild(new LocalList(client, width, height - 112, 32));
        if (summaries == null) {
            LevelStorage storage = client.getLevelStorage();
            CompletableFuture.supplyAsync(() -> {
                try {
                    return storage.loadSummaries(storage.getLevelList()).join();
                } catch (Exception e) {
                    return List.<LevelSummary>of();
                }
            }, Util.getIoWorkerExecutor()).thenAcceptAsync(s -> {
                summaries = s.stream().filter(x -> !x.isLocked()).sorted().toList();
                list.fill(summaries);
            }, client);
        } else {
            list.fill(summaries);
        }

        int l = width / 2 - 154;
        if (!drives.isEmpty()) {
            addDrawableChild(Widgets.<UsbDrive>cycle(d -> Text.literal(d.label()), target, drives)
                    .build(l, height - 76, 150, 20, Text.translatable("drivekraft.import.to"), (b, d) -> target = d));
        }
        addDrawableChild(Widgets.<Boolean>cycle(v -> Text.translatable(v ? "drivekraft.import.as_archive" : "drivekraft.import.as_folder"), asArchive, List.of(false, true))
                .tooltip(v -> Tooltip.of(Text.translatable(v ? "drivekraft.import.as_archive.tip" : "drivekraft.import.as_folder.tip")))
                .build(l + 158, height - 76, 150, 20, Text.translatable("drivekraft.import.as"), (b, v) -> asArchive = v));

        copy = addDrawableChild(ButtonWidget.builder(Text.translatable("drivekraft.import.copy"), b -> doImport(false))
                .dimensions(l, height - 52, 150, 20).tooltip(Tooltip.of(Text.translatable("drivekraft.import.copy.tip"))).build());
        move = addDrawableChild(ButtonWidget.builder(Text.translatable("drivekraft.import.move"), b -> confirmMove())
                .dimensions(l + 158, height - 52, 150, 20).tooltip(Tooltip.of(Text.translatable("drivekraft.import.move.tip"))).build());
        saveFile = addDrawableChild(ButtonWidget.builder(Text.translatable("drivekraft.import.save_file"), b -> saveAsFile())
                .dimensions(l, height - 28, 100, 20).tooltip(Tooltip.of(Text.translatable("drivekraft.import.save_file.tip"))).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("drivekraft.import.open_file"), b -> {
            Path f = FileDialogs.openWorldFile(Text.translatable("drivekraft.import.open_file").getString());
            if (f != null) WorldLauncher.playFile(parent, f);
        }).dimensions(l + 104, height - 28, 100, 20).tooltip(Tooltip.of(Text.translatable("drivekraft.import.open_file.tip"))).build());
        addDrawableChild(ButtonWidget.builder(ScreenTexts.BACK, b -> close()).dimensions(l + 208, height - 28, 100, 20).build());
        updateButtons();
    }

    private void updateButtons() {
        boolean ok = target != null && list.getSelectedOrNull() != null;
        copy.active = ok;
        move.active = ok;
        saveFile.active = list.getSelectedOrNull() != null;
    }

    private void saveAsFile() {
        LocalList.Entry e = list.getSelectedOrNull();
        if (e == null) return;
        Path out = FileDialogs.saveWorldFile(Text.translatable("drivekraft.import.save_file").getString(),
                com.drivekraft.world.FileUtil.safeName(e.summary.getDisplayName()) + ".drivekraft");
        if (out == null) return;
        Path dir = client.getLevelStorage().getSavesDirectory().resolve(e.summary.getName());
        TaskScreen.run(this, Text.translatable("drivekraft.import.save_file"), p -> {
            WorldTools.exportLocal(dir, e.summary.getDisplayName(), out, p);
            return out;
        }, o -> client.setScreen(new net.minecraft.client.gui.screen.NoticeScreen(() -> client.setScreen(this), title,
                Text.translatable("drivekraft.msg.exported", o.toString()))));
    }

    private void confirmMove() {
        LocalList.Entry e = list.getSelectedOrNull();
        if (e == null) return;
        client.setScreen(new ConfirmScreen(yes -> {
            if (yes) doImport(true);
            else client.setScreen(this);
        }, Text.translatable("drivekraft.import.move"), Text.translatable("drivekraft.confirm.move", e.summary.getDisplayName(), target.label())));
    }

    private void doImport(boolean moveIt) {
        LocalList.Entry e = list.getSelectedOrNull();
        if (e == null || target == null) return;
        Path dir = client.getLevelStorage().getSavesDirectory().resolve(e.summary.getName());
        UsbDrive drive = target;
        boolean archive = asArchive;
        TaskScreen.run(this, Text.translatable(moveIt ? "drivekraft.import.move" : "drivekraft.import.copy"),
                p -> WorldTools.importLocal(dir, e.summary.getDisplayName(), drive, archive, moveIt, p),
                out -> {
                    Toasts.info(Text.translatable("drivekraft.title"), Text.translatable("drivekraft.msg.imported", e.summary.getDisplayName(), drive.label()));
                    close();
                });
    }

    @Override
    public void close() {
        client.setScreen(parent);
        parent.refresh();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 8, 0xFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer, Text.translatable("drivekraft.import.subtitle").formatted(Formatting.GRAY), width / 2, 19, 0xFFFFFF);
        if (drives.isEmpty()) {
            context.drawCenteredTextWithShadow(textRenderer, Text.translatable("drivekraft.status.no_drive").formatted(Formatting.YELLOW), width / 2, height - 70, 0xFFFFFF);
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

            @Override
            public Text getNarration() {
                return Text.literal(summary.getDisplayName());
            }

            @Override
            //#if MC >= 1.21.9
            public void render(DrawContext context, int mouseX, int mouseY, boolean hovered, float tickDelta) {
                int x = getContentX();
                int y = getContentY();
            //#else
            public void render(DrawContext context, int index, int y, int x, int entryWidth, int entryHeight, int mouseX, int mouseY, boolean hovered, float tickDelta) {
            //#endif
                context.drawText(textRenderer, summary.getDisplayName(), x + 4, y + 2, 0xFFFFFF, false);
                String info = summary.getName() + "  •  " + DATE.format(new Date(summary.getLastPlayed()));
                context.drawText(textRenderer, Text.literal(info).append("  •  ").append(summary.getVersion()), x + 4, y + 13, 0x808080, false);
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
