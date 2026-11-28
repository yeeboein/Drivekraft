package com.drivekraft.gui;

import com.drivekraft.tools.BackupTool;
import com.drivekraft.world.FileUtil;
import com.drivekraft.world.WorldRef;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import com.mojang.blaze3d.Blaze3D;

import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DateFormat;
import java.util.Date;

/** Lists the backups of a world and restores one. */
public class BackupsScreen extends Screen {
    private static final DateFormat DATE = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT);
    private final Screen parent;
    private final WorldRef world;
    private BackupList list;
    private Button restore;
    private Button delete;

    public BackupsScreen(Screen parent, WorldRef world) {
        super(Component.translatable("drivekraft.backups.title", world.name));
        this.parent = parent;
        this.world = world;
    }

    @Override
    protected void init() {
        list = addRenderableWidget(new BackupList(minecraft, width, height - 96, 32));
        for (Path p : BackupTool.list(world)) list.add(p);
        int l = width / 2 - 154;
        restore = addRenderableWidget(Button.builder(Component.translatable("drivekraft.backups.restore"), b -> restoreSelected()).bounds(l, height - 52, 150, 20).build());
        delete = addRenderableWidget(Button.builder(Component.translatable("drivekraft.backups.delete"), b -> deleteSelected()).bounds(l + 158, height - 52, 150, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("drivekraft.tool.open_folder"), b -> {
            try {
                Path dir = BackupTool.backupDir(world);
                Files.createDirectories(dir);
                Blaze3D.openPath(dir);
            } catch (Exception ignored) {
            }
        }).bounds(l, height - 28, 150, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, b -> onClose()).bounds(l + 158, height - 28, 150, 20).build());
        updateButtons();
    }

    private void updateButtons() {
        boolean sel = list.getSelected() != null;
        restore.active = sel;
        delete.active = sel;
    }

    private void restoreSelected() {
        BackupList.Entry e = list.getSelected();
        if (e == null) return;
        minecraft.gui.setScreen(new ConfirmScreen(yes -> {
            if (!yes) {
                minecraft.gui.setScreen(this);
                return;
            }
            TaskScreen.run(this, Component.translatable("drivekraft.backups.restore"), p -> {
                BackupTool.restore(world, e.file, p);
                return null;
            }, r -> minecraft.gui.setScreen(new AlertScreen(() -> minecraft.gui.setScreen(parent), title, Component.translatable("drivekraft.msg.restored"))));
        }, Component.translatable("drivekraft.backups.restore"), Component.translatable("drivekraft.confirm.restore", e.file.getFileName().toString())));
    }

    private void deleteSelected() {
        BackupList.Entry e = list.getSelected();
        if (e == null) return;
        try {
            Files.deleteIfExists(e.file);
        } catch (Exception ignored) {
        }
        minecraft.gui.setScreen(new BackupsScreen(parent, world));
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        super.extractRenderState(context, mouseX, mouseY, delta);
        context.centeredText(font, title, width / 2, 12, 0xFFFFFFFF);
        if (list.children().isEmpty()) {
            context.centeredText(font, Component.translatable("drivekraft.backups.none"), width / 2, height / 2 - 20, 0xFFA0A0A0);
        }
    }

    class BackupList extends ObjectSelectionList<BackupList.Entry> {
        BackupList(Minecraft client, int width, int height, int y) {
            super(client, width, height, y, 24);
        }

        void add(Path p) {
            addEntry(new Entry(p));
        }

        @Override
        public void setSelected(Entry entry) {
            super.setSelected(entry);
            if (restore != null) updateButtons();
        }

        @Override
        public int getRowWidth() {
            return 300;
        }

        class Entry extends ObjectSelectionList.Entry<Entry> {
            final Path file;
            final String date;
            final String size;

            Entry(Path file) {
                this.file = file;
                this.date = DATE.format(new Date(file.toFile().lastModified()));
                this.size = FileUtil.humanSize(FileUtil.size(file));
            }

            @Override
            public Component getNarration() {
                return Component.literal(date);
            }

            @Override
            public void extractContent(GuiGraphicsExtractor context, int mouseX, int mouseY, boolean hovered, float tickDelta) {
                int x = getContentX();
                int y = getContentY();
                context.text(font, date, x + 4, y + 2, 0xFFFFFFFF, false);
                context.text(font, file.getFileName().toString() + "  •  " + size, x + 4, y + 12, 0xFF808080, false);
            }

            @Override
            public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
                BackupList.this.setSelected(this);
                return true;
            }
        }
    }
}
