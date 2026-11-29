package com.drivekraft.gui;

import com.drivekraft.tools.Downloads;
import com.drivekraft.world.FileUtil;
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

/**
 * "Downloads": files Drivekraft saved for you. "Show in Folder" opens your file manager with the file selected,
 * ready to drag into Brave, Chrome, Discord, an email...
 */
public class DownloadsScreen extends DkScreen {
    private static final DateFormat DATE = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT);
    private final Screen parent;
    private final Path highlight;
    private FileList list;
    private ButtonWidget reveal;
    private ButtonWidget forget;

    /** @param highlight a file that was just saved (selected and announced), or null */
    public DownloadsScreen(Screen parent, Path highlight) {
        super(Txt.tr("drivekraft.downloads.title"));
        this.parent = parent;
        this.highlight = highlight;
    }

    @Override
    protected void init() {
        list = add(new FileList(client, width, height - 96, 32));
        for (Downloads.Entry d : Downloads.list()) {
            list.add(d.file());
            if (d.file().equals(highlight)) list.setSelected(list.children().get(list.children().size() - 1));
        }
        int l = width / 2 - 154;
        reveal = add(Widgets.builder(Txt.tr("drivekraft.downloads.reveal"), b -> revealSelected()).dimensions(l, height - 52, 150, 20).build());
        forget = add(Widgets.builder(Txt.tr("drivekraft.downloads.forget"), b -> forgetSelected()).dimensions(l + 158, height - 52, 150, 20).build());
        add(Widgets.builder(Txt.tr("drivekraft.downloads.open_folder"), b -> {
            Ids.openPath(Downloads.folder());
        }).dimensions(l, height - 28, 150, 20).build());
        add(Widgets.builder(Txt.tr("gui.back"), b -> close()).dimensions(l + 158, height - 28, 150, 20).build());
        updateButtons();
    }

    private void updateButtons() {
        boolean sel = Nav.selected(list) != null;
        reveal.active = sel;
        forget.active = sel;
    }

    private void revealSelected() {
        FileList.Entry e = Nav.selected(list);
        if (e != null) Downloads.reveal(e.file);
    }

    private void forgetSelected() {
        FileList.Entry e = Nav.selected(list);
        if (e == null) return;
        Downloads.forget(e.file);
        Nav.open(new DownloadsScreen(parent, null));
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
        new Gfx(context).drawCenteredTextWithShadow(textRenderer, title, width / 2, 8, 0xFFFFFF);
        new Gfx(context).drawCenteredTextWithShadow(textRenderer, Txt.tr("drivekraft.downloads.hint"), width / 2, 19, 0x808080);
        if (list.children().isEmpty()) {
            new Gfx(context).drawCenteredTextWithShadow(textRenderer, Txt.tr("drivekraft.downloads.none"), width / 2, height / 2 - 20, 0xA0A0A0);
        }
    }

    class FileList extends AlwaysSelectedEntryListWidget<FileList.Entry> {
        FileList(MinecraftClient client, int width, int height, int y) {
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
            if (reveal != null) updateButtons();
        }

        @Override
        public int getRowWidth() {
            return 340;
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
                return Txt.lit(file.getFileName().toString());
            }

            @Override
            //#if MC >= 1.21.9
            public void render(GuiCtx context, int mouseX, int mouseY, boolean hovered, float tickDelta) {
                int x = getContentX();
                int y = getContentY();
            //#else
            public void render(GuiCtx context, int index, int y, int x, int entryWidth, int entryHeight, int mouseX, int mouseY, boolean hovered, float tickDelta) {
            //#endif
                new Gfx(context).drawText(textRenderer, file.getFileName().toString(), x + 4, y + 2, 0xFFFFFF, false);
                new Gfx(context).drawText(textRenderer, date + "  •  " + size + "  •  " + file.getParent(), x + 4, y + 12, 0x808080, false);
            }

            @Override
            //#if MC >= 1.21.9
            public boolean mouseClicked(net.minecraft.client.gui.Click click, boolean doubleClick) {
            //#else
            public boolean mouseClicked(double mouseX, double mouseY, int button) {
            //#endif
                FileList.this.setSelected(this);
                return true;
            }
        }
    }
}
