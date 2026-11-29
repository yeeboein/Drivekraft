package com.drivekraft.gui;

import com.drivekraft.world.DrivekraftArchive;
import com.drivekraft.world.FileUtil;
import com.drivekraft.world.WorldRef;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.AlwaysSelectedEntryListWidget;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

import java.nio.file.Files;
import java.text.DateFormat;
import java.util.Date;
import java.util.List;

/** The Minecraft style list of Drivekraft worlds. */
public class WorldListWidget extends AlwaysSelectedEntryListWidget<WorldListWidget.Entry> {
    private static final DateFormat DATE = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT);
    private static final Identifier JOIN = Ids.vanilla("world_list/join");
    private static final Identifier JOIN_HIGHLIGHTED = Ids.vanilla("world_list/join_highlighted");
    private static final Identifier WARNING = Ids.vanilla("world_list/warning");

    private final DrivekraftWorldsScreen screen;
    private final WorldIcons icons;

    public WorldListWidget(DrivekraftWorldsScreen screen, MinecraftClient client, int width, int height, int y, WorldIcons icons) {
        //#if MC >= 1.20.3
        super(client, width, height, y, 36);
        //#else
        super(client, width, y + height, y, y + height, 36);
        //#endif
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

    public class Entry extends AlwaysSelectedEntryListWidget.Entry<Entry> {
        public final WorldRef world;
        private long lastClick;

        Entry(WorldRef world) {
            this.world = world;
        }

        @Override
        public Text getNarration() {
            return Text.translatable("narrator.select", world.name);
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
        //#if MC >= 1.21.9
        public void render(DrawContext context, int mouseX, int mouseY, boolean hovered, float tickDelta) {
            int x = getContentX();
            int y = getContentY();
        //#else
        public void render(DrawContext context, int index, int y, int x, int entryWidth, int entryHeight, int mouseX, int mouseY, boolean hovered, float tickDelta) {
        //#endif
            var tr = MinecraftClient.getInstance().textRenderer;
            MutableText title = Text.literal(world.name);
            if (world.summary != null && world.summary.hardcore()) title.append(Text.literal(" ❤").formatted(Formatting.RED));
            context.drawText(tr, title, x + 35, y + 1, 0xFFFFFF, false);

            MutableText where = switch (world.kind) {
                case USB_FOLDER -> Text.literal(world.drive.label()).formatted(Formatting.AQUA)
                        .append(Text.literal(" • ").formatted(Formatting.DARK_GRAY)).append(Text.translatable(world.mode().translationKey()).formatted(Formatting.GRAY));
                case ARCHIVE -> Text.literal((world.drive != null ? world.drive.label() : "File") + " • .drivekraft").formatted(Formatting.GOLD)
                        .append(Text.literal(" • ").formatted(Formatting.DARK_GRAY)).append(Text.translatable(world.mode().translationKey()).formatted(Formatting.GRAY));
                case SERVER -> Text.translatable("drivekraft.list.server").formatted(Formatting.LIGHT_PURPLE);
                case UNSYNCED -> Text.translatable("drivekraft.list.unsynced").formatted(Formatting.RED);
            };
            context.drawText(tr, where, x + 35, y + 12, 0x808080, false);

            String date = world.lastPlayed > 0 ? DATE.format(new Date(world.lastPlayed)) : "-";
            MutableText details = Text.literal(date);
            if (world.sizeBytes >= 0) details.append(" • " + FileUtil.humanSize(world.sizeBytes));
            if (world.summary != null) details.append(" • " + world.summary.version());
            if (world.status != null) details = Text.translatable(world.status).formatted(Formatting.YELLOW);
            context.drawText(tr, details, x + 35, y + 23, 0x808080, false);

            Draw.texture(context, icon(), x, y, 32);
            if (MinecraftClient.getInstance().options.getTouchscreen().getValue() || hovered) {
                context.fill(x, y, x + 32, y + 32, 0xA0909090);
                boolean overIcon = mouseX - x < 32;
                Identifier overlay = world.kind == WorldRef.Kind.UNSYNCED ? WARNING : (overIcon ? JOIN_HIGHLIGHTED : JOIN);
                Draw.sprite(context, overlay, x, y, 32, 32);
            }
        }

        @Override
        //#if MC >= 1.21.9
        public boolean mouseClicked(net.minecraft.client.gui.Click click, boolean doubleClick) {
            double mouseX = click.x();
        //#else
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
        //#endif
            WorldListWidget.this.setSelected(this);
            if (mouseX - getRowLeft() <= 32 || Util.getMeasuringTimeMs() - lastClick < 250) {
                screen.playSelected();
                return true;
            }
            lastClick = Util.getMeasuringTimeMs();
            return true;
        }
    }
}
