package com.drivekraft.gui;

import com.drivekraft.drive.UsbDrive;
import com.drivekraft.mc.Toasts;
import com.drivekraft.tools.WorldTools;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.util.Util;
import com.mojang.blaze3d.Blaze3D;
import net.minecraft.world.level.storage.LevelStorageSource;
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
    private Button copy;
    private Button move;
    private Button saveFile;
    private List<LevelSummary> summaries;
    private String preselect;

    public ImportWorldScreen(DrivekraftWorldsScreen parent, List<UsbDrive> drives) {
        this(parent, drives, null);
    }

    /** @param preselect folder name of the local world to select (from the vanilla world list) */
    public ImportWorldScreen(DrivekraftWorldsScreen parent, List<UsbDrive> drives, String preselect) {
        super(Component.translatable("drivekraft.import.title"));
        this.parent = parent;
        this.drives = drives;
        this.preselect = preselect;
        this.target = drives.isEmpty() ? null : drives.get(0);
    }

    @Override
    protected void init() {
        list = addRenderableWidget(new LocalList(minecraft, width, height - 112, 32));
        if (summaries == null) {
            LevelStorageSource storage = minecraft.getLevelSource();
            CompletableFuture.supplyAsync(() -> {
                try {
                    return storage.loadLevelSummaries(storage.findLevelCandidates()).join();
                } catch (Exception e) {
                    return List.<LevelSummary>of();
                }
            }, Util.ioPool()).thenAcceptAsync(s -> {
                summaries = s.stream().filter(x -> !x.isLocked()).sorted().toList();
                list.fill(summaries);
            }, minecraft);
        } else {
            list.fill(summaries);
        }

        int l = width / 2 - 154;
        if (!drives.isEmpty()) {
            addRenderableWidget(CycleButton.<UsbDrive>builder(d -> Component.literal(d.label()), target)
                .withValues(drives)
                    .create(l, height - 76, 150, 20, Component.translatable("drivekraft.import.to"), (b, d) -> target = d));
        }
        addRenderableWidget(CycleButton.<Boolean>builder(v -> Component.translatable(v ? "drivekraft.import.as_archive" : "drivekraft.import.as_folder"), asArchive)
                .withValues(List.of(false, true))
                .withTooltip(v -> Tooltip.create(Component.translatable(v ? "drivekraft.import.as_archive.tip" : "drivekraft.import.as_folder.tip")))
                .create(l + 158, height - 76, 150, 20, Component.translatable("drivekraft.import.as"), (b, v) -> asArchive = v));

        copy = addRenderableWidget(Button.builder(Component.translatable("drivekraft.import.copy"), b -> doImport(false))
                .bounds(l, height - 52, 150, 20).tooltip(Tooltip.create(Component.translatable("drivekraft.import.copy.tip"))).build());
        move = addRenderableWidget(Button.builder(Component.translatable("drivekraft.import.move"), b -> confirmMove())
                .bounds(l + 158, height - 52, 150, 20).tooltip(Tooltip.create(Component.translatable("drivekraft.import.move.tip"))).build());
        saveFile = addRenderableWidget(Button.builder(Component.translatable("drivekraft.import.save_file"), b -> saveAsFile())
                .bounds(l, height - 28, 100, 20).tooltip(Tooltip.create(Component.translatable("drivekraft.import.save_file.tip"))).build());
        addRenderableWidget(Button.builder(Component.translatable("drivekraft.import.open_file"), b -> {
            Path f = FileDialogs.openWorldFile(Component.translatable("drivekraft.import.open_file").getString());
            if (f != null) WorldLauncher.playFile(parent, f);
            else minecraft.gui.setScreen(new net.minecraft.client.gui.screens.AlertScreen(() -> minecraft.gui.setScreen(this),
                    Component.translatable("drivekraft.import.open_file"), Component.translatable("drivekraft.import.drop_hint")));
        }).bounds(l + 104, height - 28, 100, 20).tooltip(Tooltip.create(Component.translatable("drivekraft.import.open_file.tip"))).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, b -> onClose()).bounds(l + 208, height - 28, 100, 20).build());
        updateButtons();
    }

    private void updateButtons() {
        boolean ok = target != null && list.getSelected() != null;
        copy.active = ok;
        move.active = ok;
        saveFile.active = list.getSelected() != null;
    }

    private void saveAsFile() {
        LocalList.Entry e = list.getSelected();
        if (e == null) return;
        Path out = FileDialogs.saveWorldFile(Component.translatable("drivekraft.import.save_file").getString(),
                com.drivekraft.world.FileUtil.safeName(e.summary.getLevelName()) + ".drivekraft");
        if (out == null) return;
        Path dir = minecraft.getLevelSource().getBaseDir().resolve(e.summary.getLevelId());
        TaskScreen.run(this, Component.translatable("drivekraft.import.save_file"), p -> {
            WorldTools.exportLocal(dir, e.summary.getLevelName(), out, p);
            return out;
        }, o -> minecraft.gui.setScreen(new net.minecraft.client.gui.screens.AlertScreen(() -> minecraft.gui.setScreen(this), title,
                Component.translatable("drivekraft.msg.exported", o.toString()))));
    }

    private void confirmMove() {
        LocalList.Entry e = list.getSelected();
        if (e == null) return;
        minecraft.gui.setScreen(new ConfirmScreen(yes -> {
            if (yes) doImport(true);
            else minecraft.gui.setScreen(this);
        }, Component.translatable("drivekraft.import.move"), Component.translatable("drivekraft.confirm.move", e.summary.getLevelName(), target.label())));
    }

    private void doImport(boolean moveIt) {
        LocalList.Entry e = list.getSelected();
        if (e == null || target == null) return;
        Path dir = minecraft.getLevelSource().getBaseDir().resolve(e.summary.getLevelId());
        UsbDrive drive = target;
        boolean archive = asArchive;
        TaskScreen.run(this, Component.translatable(moveIt ? "drivekraft.import.move" : "drivekraft.import.copy"),
                p -> WorldTools.importLocal(dir, e.summary.getLevelName(), drive, archive, moveIt, p),
                out -> {
                    Toasts.info(Component.translatable("drivekraft.title"), Component.translatable("drivekraft.msg.imported", e.summary.getLevelName(), drive.label()));
                    onClose();
                });
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
        parent.refresh();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        super.extractRenderState(context, mouseX, mouseY, delta);
        context.centeredText(font, title, width / 2, 8, 0xFFFFFFFF);
        context.centeredText(font, Component.translatable("drivekraft.import.subtitle").withStyle(ChatFormatting.GRAY), width / 2, 19, 0xFFFFFFFF);
        if (drives.isEmpty()) {
            context.centeredText(font, Component.translatable("drivekraft.status.no_drive").withStyle(ChatFormatting.YELLOW), width / 2, height - 70, 0xFFFFFFFF);
        }
    }

    class LocalList extends ObjectSelectionList<LocalList.Entry> {
        LocalList(Minecraft client, int width, int height, int y) {
            super(client, width, height, y, 26);
        }

        void fill(List<LevelSummary> worlds) {
            clearEntries();
            for (LevelSummary s : worlds) {
                Entry e = new Entry(s);
                addEntry(e);
                if (s.getLevelId().equals(preselect)) {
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

        class Entry extends ObjectSelectionList.Entry<Entry> {
            final LevelSummary summary;

            Entry(LevelSummary summary) {
                this.summary = summary;
            }

            @Override
            public Component getNarration() {
                return Component.literal(summary.getLevelName());
            }

            @Override
            public void extractContent(GuiGraphicsExtractor context, int mouseX, int mouseY, boolean hovered, float tickDelta) {
                int x = getContentX();
                int y = getContentY();
                context.text(font, summary.getLevelName(), x + 4, y + 2, 0xFFFFFFFF, false);
                String info = summary.getLevelId() + "  •  " + DATE.format(new Date(summary.getLastPlayed()));
                context.text(font, Component.literal(info).append("  •  ").append(summary.getWorldVersionName()), x + 4, y + 13, 0xFF808080, false);
            }

            @Override
            public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
                LocalList.this.setSelected(this);
                return true;
            }
        }
    }
}
