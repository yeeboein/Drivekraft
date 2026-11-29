package com.drivekraft.gui;

import com.drivekraft.tools.BackupTool;
import com.drivekraft.world.FileUtil;
import com.drivekraft.world.WorldRef;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.NoticeScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.AlwaysSelectedEntryListWidget;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DateFormat;
import java.util.Date;

/** Lists the backups of a world and restores one. */
public class BackupsScreen extends DkScreen {
    private static final DateFormat DATE = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT);
    private final Screen parent;
    private final WorldRef world;
    private BackupList list;
    private ButtonWidget restore;
    private ButtonWidget delete;

    public BackupsScreen(Screen parent, WorldRef world) {
        super(Txt.tr("drivekraft.backups.title", world.name));
        this.parent = parent;
        this.world = world;
    }

    @Override
    protected void init() {
        list = add(new BackupList(client, width, height - 96, 32));
        for (Path p : BackupTool.list(world)) list.add(p);
        int l = width / 2 - 154;
        restore = add(Widgets.builder(Txt.tr("drivekraft.backups.restore"), b -> restoreSelected()).dimensions(l, height - 52, 150, 20).build());
        delete = add(Widgets.builder(Txt.tr("drivekraft.backups.delete"), b -> deleteSelected()).dimensions(l + 158, height - 52, 150, 20).build());
        add(Widgets.builder(Txt.tr("drivekraft.tool.open_folder"), b -> {
            try {
                Path dir = BackupTool.backupDir(world);
                Files.createDirectories(dir);
                Ids.openPath(dir);
            } catch (Exception ignored) {
            }
        }).dimensions(l, height - 28, 150, 20).build());
        add(Widgets.builder(Txt.tr("gui.back"), b -> close()).dimensions(l + 158, height - 28, 150, 20).build());
        updateButtons();
    }

    private void updateButtons() {
        boolean sel = Nav.selected(list) != null;
        restore.active = sel;
        delete.active = sel;
    }

    private void restoreSelected() {
        BackupList.Entry e = Nav.selected(list);
        if (e == null) return;
        Nav.open(new ConfirmScreen(yes -> {
            if (!yes) {
                Nav.open(this);
                return;
            }
            TaskScreen.run(this, Txt.tr("drivekraft.backups.restore"), p -> {
                BackupTool.restore(world, e.file, p);
                return null;
            }, r -> Nav.open(new NoticeScreen(() -> Nav.open(parent), title, Txt.tr("drivekraft.msg.restored"))));
        }, Txt.tr("drivekraft.backups.restore"), Txt.tr("drivekraft.confirm.restore", e.file.getFileName().toString())));
    }

    private void deleteSelected() {
        BackupList.Entry e = Nav.selected(list);
        if (e == null) return;
        try {
            Files.deleteIfExists(e.file);
        } catch (Exception ignored) {
        }
        Nav.open(new BackupsScreen(parent, world));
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
    }

    @Override
    public void render(GuiCtx context, int mouseX, int mouseY, float delta) {
        //#if MC < 1.20.2
        renderBackground(context);
        //#endif
        super.render(context, mouseX, mouseY, delta);
        new Gfx(context).drawCenteredTextWithShadow(textRenderer, title, width / 2, 12, 0xFFFFFF);
        if (list.children().isEmpty()) {
            new Gfx(context).drawCenteredTextWithShadow(textRenderer, Txt.tr("drivekraft.backups.none"), width / 2, height / 2 - 20, 0xA0A0A0);
        }
    }

    class BackupList extends AlwaysSelectedEntryListWidget<BackupList.Entry> {
        BackupList(MinecraftClient client, int width, int height, int y) {
            //#if MC >= 1.20.3
        super(client, width, height, y, 24);
        //#else
        super(client, width, y + height, y, y + height, 24);
        //#endif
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

        class Entry extends AlwaysSelectedEntryListWidget.Entry<Entry> {
            final Path file;
            final String date;
            final String size;

            Entry(Path file) {
                this.file = file;
                this.date = DATE.format(new Date(file.toFile().lastModified()));
                this.size = FileUtil.humanSize(FileUtil.size(file));
            }

            //#if MC >= 1.17
            @Override
            //#endif
            public Text getNarration() {
                return Txt.lit(date);
            }

            @Override
            //#if MC >= 1.21.9
            public void render(GuiCtx context, int mouseX, int mouseY, boolean hovered, float tickDelta) {
                int x = getContentX();
                int y = getContentY();
            //#else
            public void render(GuiCtx context, int index, int y, int x, int entryWidth, int entryHeight, int mouseX, int mouseY, boolean hovered, float tickDelta) {
            //#endif
                new Gfx(context).drawText(textRenderer, date, x + 4, y + 2, 0xFFFFFF, false);
                new Gfx(context).drawText(textRenderer, file.getFileName().toString() + "  •  " + size, x + 4, y + 12, 0x808080, false);
            }

            @Override
            //#if MC >= 1.21.9
            public boolean mouseClicked(net.minecraft.client.gui.Click click, boolean doubleClick) {
            //#else
            public boolean mouseClicked(double mouseX, double mouseY, int button) {
            //#endif
                BackupList.this.setSelected(this);
                return true;
            }
        }
    }
}
