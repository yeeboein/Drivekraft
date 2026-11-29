package com.drivekraft.gui;

import com.drivekraft.mc.Compat;
import com.drivekraft.tools.Downloads;
import com.drivekraft.world.FileUtil;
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

import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DateFormat;
import java.util.Date;

/**
 * "Downloads": files Drivekraft saved for you. "Show in Folder" opens your file manager with the file selected,
 * ready to drag into Brave, Chrome, Discord, an email...
 */
public class DownloadsScreen extends Screen {
    private static final DateFormat DATE = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT);
    private final Screen parent;
    private final Path highlight;
    private FileList list;
    private Button reveal;
    private Button forget;

    /** @param highlight a file that was just saved (selected and announced), or null */
    public DownloadsScreen(Screen parent, Path highlight) {
        super(Component.translatable("drivekraft.downloads.title"));
        this.parent = parent;
        this.highlight = highlight;
    }

    @Override
    protected void init() {
        list = addRenderableWidget(new FileList(minecraft, width, height - 96, 32));
        for (Downloads.Entry d : Downloads.list()) {
            list.add(d.file());
            if (d.file().equals(highlight)) list.setSelected(list.children().get(list.children().size() - 1));
        }
        int l = width / 2 - 154;
        reveal = addRenderableWidget(Button.builder(Component.translatable("drivekraft.downloads.reveal"), b -> revealSelected()).bounds(l, height - 52, 150, 20).build());
        forget = addRenderableWidget(Button.builder(Component.translatable("drivekraft.downloads.forget"), b -> forgetSelected()).bounds(l + 158, height - 52, 150, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("drivekraft.downloads.open_folder"), b -> {
            Compat.openPath(Downloads.folder());
        }).bounds(l, height - 28, 150, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, b -> onClose()).bounds(l + 158, height - 28, 150, 20).build());
        updateButtons();
    }

    private void updateButtons() {
        boolean sel = list.getSelected() != null;
        reveal.active = sel;
        forget.active = sel;
    }

    private void revealSelected() {
        FileList.Entry e = list.getSelected();
        if (e != null) Downloads.reveal(e.file);
    }

    private void forgetSelected() {
        FileList.Entry e = list.getSelected();
        if (e == null) return;
        Downloads.forget(e.file);
        Compat.setScreen(new DownloadsScreen(parent, null));
    }

    @Override
    public void onClose() {
        Compat.setScreen(parent);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        super.extractRenderState(context, mouseX, mouseY, delta);
        context.centeredText(font, title, width / 2, 8, 0xFFFFFFFF);
        context.centeredText(font, Component.translatable("drivekraft.downloads.hint"), width / 2, 19, 0xFF808080);
        if (list.children().isEmpty()) {
            context.centeredText(font, Component.translatable("drivekraft.downloads.none"), width / 2, height / 2 - 20, 0xFFA0A0A0);
        }
    }

    class FileList extends ObjectSelectionList<FileList.Entry> {
        FileList(Minecraft client, int width, int height, int y) {
            super(client, width, height, y, 24);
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
                return Component.literal(file.getFileName().toString());
            }

            @Override
            public void extractContent(GuiGraphicsExtractor context, int mouseX, int mouseY, boolean hovered, float tickDelta) {
                int x = getContentX();
                int y = getContentY();
                context.text(font, file.getFileName().toString(), x + 4, y + 2, 0xFFFFFFFF, false);
                context.text(font, date + "  •  " + size + "  •  " + file.getParent(), x + 4, y + 12, 0xFF808080, false);
            }

            @Override
            public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
                FileList.this.setSelected(this);
                if (doubleClick) Downloads.reveal(file);
                return true;
            }
        }
    }
}
