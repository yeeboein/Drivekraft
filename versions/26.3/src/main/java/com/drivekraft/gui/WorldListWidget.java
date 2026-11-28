package com.drivekraft.gui;

import com.drivekraft.world.DrivekraftArchive;
import com.drivekraft.world.FileUtil;
import com.drivekraft.world.WorldRef;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import com.mojang.blaze3d.Blaze3D;

import java.nio.file.Files;
import java.text.DateFormat;
import java.util.Date;
import java.util.List;

/** The Minecraft style list of Drivekraft worlds. */
public class WorldListWidget extends ObjectSelectionList<WorldListWidget.Entry> {
    private static final DateFormat DATE = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT);
    private static final Identifier JOIN = Identifier.withDefaultNamespace("world_list/join");
    private static final Identifier JOIN_HIGHLIGHTED = Identifier.withDefaultNamespace("world_list/join_highlighted");
    private static final Identifier WARNING = Identifier.withDefaultNamespace("world_list/warning");

    private final DrivekraftWorldsScreen screen;
    private final WorldIcons icons;

    public WorldListWidget(DrivekraftWorldsScreen screen, Minecraft client, int width, int height, int y, WorldIcons icons) {
        super(client, width, height, y, 36);
        this.screen = screen;
        this.icons = icons;
    }

    public void setWorlds(List<WorldRef> worlds, String selectedId) {
        clearEntries();
        for (WorldRef w : worlds) {
            Entry e = new Entry(w);
            addEntry(e);
            if (w.id.equals(selectedId)) setSelected(e);
        }
    }

    @Override
    public void setSelected(Entry entry) {
        super.setSelected(entry);
        screen.onSelectionChanged();
    }

    @Override
    public int getRowWidth() {
        return 270;
    }

    public class Entry extends ObjectSelectionList.Entry<Entry> {
        public final WorldRef world;

        Entry(WorldRef world) {
            this.world = world;
        }

        @Override
        public Component getNarration() {
            return Component.translatable("narrator.select", world.name);
        }

        private Identifier icon() {
            Identifier id = switch (world.kind) {
                case USB_FOLDER, UNSYNCED -> icons.get(world.kind + world.id, () -> {
                    try {
                        var f = world.path.resolve("icon.png");
                        return Files.isRegularFile(f) ? Files.readAllBytes(f) : null;
                    } catch (Exception e) {
                        return null;
                    }
                });
                case ARCHIVE -> icons.get("A" + world.path, () -> DrivekraftArchive.readIcon(world.path));
                case SERVER -> null;
            };
            return id != null ? id : WorldIcons.UNKNOWN;
        }

        @Override
        public void extractContent(GuiGraphicsExtractor context, int mouseX, int mouseY, boolean hovered, float tickDelta) {
            int x = getContentX();
            int y = getContentY();
            var tr = Minecraft.getInstance().font;
            MutableComponent title = Component.literal(world.name);
            if (world.summary != null && world.summary.hardcore()) title.append(Component.literal(" ❤").withStyle(ChatFormatting.RED));
            context.text(tr, title, x + 35, y + 1, 0xFFFFFFFF, false);

            MutableComponent where = switch (world.kind) {
                case USB_FOLDER -> Component.literal(world.drive.label()).withStyle(ChatFormatting.AQUA)
                        .append(Component.literal(" • ").withStyle(ChatFormatting.DARK_GRAY)).append(Component.translatable(world.mode().translationKey()).withStyle(ChatFormatting.GRAY));
                case ARCHIVE -> Component.literal((world.drive != null ? world.drive.label() : "File") + " • .drivekraft").withStyle(ChatFormatting.GOLD)
                        .append(Component.literal(" • ").withStyle(ChatFormatting.DARK_GRAY)).append(Component.translatable(world.mode().translationKey()).withStyle(ChatFormatting.GRAY));
                case SERVER -> Component.translatable("drivekraft.list.server").withStyle(ChatFormatting.LIGHT_PURPLE);
                case UNSYNCED -> Component.translatable("drivekraft.list.unsynced").withStyle(ChatFormatting.RED);
            };
            context.text(tr, where, x + 35, y + 12, 0xFF808080, false);

            String date = world.lastPlayed > 0 ? DATE.format(new Date(world.lastPlayed)) : "-";
            MutableComponent details = Component.literal(date);
            if (world.sizeBytes >= 0) details.append(" • " + FileUtil.humanSize(world.sizeBytes));
            if (world.summary != null) details.append(" • " + world.summary.version());
            if (world.status != null) details = Component.translatable(world.status).withStyle(ChatFormatting.YELLOW);
            context.text(tr, details, x + 35, y + 23, 0xFF808080, false);

            context.blit(RenderPipelines.GUI_TEXTURED, icon(), x, y, 0.0F, 0.0F, 32, 32, 32, 32);
            if (hovered) {
                context.fill(x, y, x + 32, y + 32, 0xA0909090);
                boolean overIcon = mouseX - x < 32;
                Identifier overlay = world.kind == WorldRef.Kind.UNSYNCED ? WARNING : (overIcon ? JOIN_HIGHLIGHTED : JOIN);
                context.blitSprite(RenderPipelines.GUI_TEXTURED, overlay, x, y, 32, 32);
            }
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            WorldListWidget.this.setSelected(this);
            if (event.x() - getContentX() <= 32 || doubleClick) {
                screen.playSelected();
            }
            return true;
        }
    }
}
