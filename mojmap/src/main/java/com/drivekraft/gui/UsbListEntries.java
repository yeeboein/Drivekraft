package com.drivekraft.gui;

import com.drivekraft.world.DrivekraftArchive;
import com.drivekraft.world.FileUtil;
import com.drivekraft.world.WorldRef;
import com.drivekraft.mc.Compat;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.nio.file.Files;
import java.text.DateFormat;
import java.util.Date;

/** Rows for USB worlds inside the vanilla Singleplayer world list. */
public final class UsbListEntries {
    private static final DateFormat DATE = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT);
    private static final Identifier JOIN = Identifier.withDefaultNamespace("world_list/join");
    private static final Identifier JOIN_HIGHLIGHTED = Identifier.withDefaultNamespace("world_list/join_highlighted");
    private static final WorldIcons ICONS = new WorldIcons();

    private UsbListEntries() {}

    /** Marker for entries Drivekraft added to a vanilla list. */
    public interface DrivekraftRow {}

    public static final class Header extends WorldSelectionList.Entry implements DrivekraftRow {
        private final int count;

        public Header(int count) {
            this.count = count;
        }

        @Override
        public Component getNarration() {
            return Component.translatable("drivekraft.list.section");
        }

        @Override
        public void extractContent(GuiGraphicsExtractor g, int mouseX, int mouseY, boolean hovered, float a) {
            var font = Minecraft.getInstance().font;
            Component t = Component.translatable("drivekraft.list.section").withStyle(ChatFormatting.GOLD)
                    .append(Component.literal("  (" + count + ")").withStyle(ChatFormatting.GRAY));
            g.centeredText(font, t, getContentXMiddle(), getContentYMiddle() - 4, 0xFFFFFFFF);
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            return false;
        }
    }

    public static final class Row extends WorldSelectionList.Entry implements DrivekraftRow {
        public final WorldRef world;
        private final WorldSelectionList list;

        public Row(WorldSelectionList list, WorldRef world) {
            this.list = list;
            this.world = world;
        }

        @Override
        public Component getNarration() {
            return Component.translatable("narrator.select", world.name);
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
        public void extractContent(GuiGraphicsExtractor g, int mouseX, int mouseY, boolean hovered, float a) {
            var font = Minecraft.getInstance().font;
            int x = getContentX(), y = getContentY();
            g.text(font, Component.literal(world.name), x + 35, y + 1, 0xFFFFFFFF, false);
            String where = (world.drive != null ? world.drive.label() : "USB") + (world.kind == WorldRef.Kind.ARCHIVE ? " • .drivekraft" : "");
            g.text(font, Component.literal(where).withStyle(ChatFormatting.AQUA), x + 35, y + 12, 0xFF808080, false);
            String info = (world.lastPlayed > 0 ? DATE.format(new Date(world.lastPlayed)) : "-") + (world.sizeBytes >= 0 ? " • " + FileUtil.humanSize(world.sizeBytes) : "");
            g.text(font, Component.literal(info).withStyle(ChatFormatting.GRAY), x + 35, y + 23, 0xFF808080, false);
            g.blit(RenderPipelines.GUI_TEXTURED, icon(), x, y, 0.0F, 0.0F, 32, 32, 32, 32);
            if (hovered) {
                g.fill(x, y, x + 32, y + 32, 0xA0909090);
                g.blitSprite(RenderPipelines.GUI_TEXTURED, mouseX - x < 32 ? JOIN_HIGHLIGHTED : JOIN, x, y, 32, 32);
            }
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            list.setSelected(this);
            if (event.x() - getContentX() <= 32 || doubleClick) play();
            return true;
        }

        public void play() {
            WorldLauncher.play(Compat.screen(), world);
        }
    }
}
