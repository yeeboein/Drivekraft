package com.drivekraft.gui;

import com.drivekraft.world.DrivekraftArchive;
import com.drivekraft.world.FileUtil;
import com.drivekraft.world.WorldRef;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.world.WorldListWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.nio.file.Files;
import java.text.DateFormat;
import java.util.Date;

/** Rows for USB worlds inside the vanilla Singleplayer world list. */
public final class UsbListEntries {
    private static final DateFormat DATE = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT);
    private static final Identifier JOIN = Ids.vanilla("world_list/join");
    private static final Identifier JOIN_HIGHLIGHTED = Ids.vanilla("world_list/join_highlighted");
    private static final WorldIcons ICONS = new WorldIcons();

    private UsbListEntries() {}

    /** Marker for entries Drivekraft added to a vanilla list. */
    public interface DrivekraftRow {}

    /** "Drivekraft Worlds (USB)" heading. */
    public static final class Header extends WorldListWidget.Entry implements DrivekraftRow {
        private final int count;

        public Header(int count) {
            this.count = count;
        }

        @Override
        public Text getNarration() {
            return Txt.tr("drivekraft.list.section");
        }

        @Override
        public void render(GuiCtx context, int mouseX, int mouseY, boolean hovered, float delta) {
            var tr = MinecraftClient.getInstance().textRenderer;
            Text t = Txt.tr("drivekraft.list.section").formatted(Formatting.GOLD)
                    .append(Txt.lit("  (" + count + ")").formatted(Formatting.GRAY));
            new Gfx(context).drawCenteredTextWithShadow(tr, t, getContentX() + getContentWidth() / 2, getContentY() + getContentHeight() / 2 - 4, 0xFFFFFF);
        }

        @Override
        public boolean mouseClicked(net.minecraft.client.gui.Click click, boolean doubleClick) {
            return false;
        }
    }

    /** One USB world. Selecting it turns the screen's Play button into "Play from USB". */
    public static final class Row extends WorldListWidget.Entry implements DrivekraftRow {
        public final WorldRef world;
        private final WorldListWidget list;

        public Row(WorldListWidget list, WorldRef world) {
            this.list = list;
            this.world = world;
        }

        @Override
        public Text getNarration() {
            return Txt.tr("narrator.select", world.name);
        }

        private Identifier icon() {
            Identifier id = world.kind == WorldRef.Kind.ARCHIVE
                    ? ICONS.get("A" + world.path, () -> DrivekraftArchive.readIcon(world.path))
                    : ICONS.get("F" + world.path, () -> {
                        try {
                            var f = world.path.resolve("icon.png");
                            return Files.isRegularFile(f) ? Files.readAllBytes(f) : null;
                        } catch (Exception e) {
                            return null;
                        }
                    });
            return id != null ? id : WorldIcons.UNKNOWN;
        }

        @Override
        public void render(GuiCtx context, int mouseX, int mouseY, boolean hovered, float delta) {
            var tr = MinecraftClient.getInstance().textRenderer;
            int x = getContentX(), y = getContentY();
            Gfx g = new Gfx(context);
            g.drawText(tr, Txt.lit(world.name), x + 35, y + 1, 0xFFFFFF, false);
            String where = (world.drive != null ? world.drive.label() : "USB") + (world.kind == WorldRef.Kind.ARCHIVE ? " • .drivekraft" : "");
            g.drawText(tr, Txt.lit(where).formatted(Formatting.AQUA), x + 35, y + 12, 0x808080, false);
            String info = (world.lastPlayed > 0 ? DATE.format(new Date(world.lastPlayed)) : "-") + (world.sizeBytes >= 0 ? " • " + FileUtil.humanSize(world.sizeBytes) : "");
            g.drawText(tr, Txt.lit(info).formatted(Formatting.GRAY), x + 35, y + 23, 0x808080, false);
            g.texture(icon(), x, y, 32);
            if (hovered) {
                g.fill(x, y, x + 32, y + 32, 0xA0909090);
                g.sprite(mouseX - x < 32 ? JOIN_HIGHLIGHTED : JOIN, x, y, 32, 32);
            }
        }

        @Override
        public boolean mouseClicked(net.minecraft.client.gui.Click click, boolean doubleClick) {
            list.setSelected(this);
            if (click.x() - getContentX() <= 32 || doubleClick) play();
            return true;
        }

        public void play() {
            WorldLauncher.play(MinecraftClient.getInstance().currentScreen, world);
        }
    }
}
