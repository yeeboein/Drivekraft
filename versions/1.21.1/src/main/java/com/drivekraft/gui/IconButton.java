package com.drivekraft.gui;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** A square button showing the Drivekraft icon (title screen shortcut). */
public class IconButton extends ButtonWidget {
    private static final Identifier ICON = Identifier.of("drivekraft", "icon.png");

    public IconButton(int x, int y, Text narration, PressAction onPress) {
        super(x, y, 20, 20, Text.empty(), onPress, s -> narration.copy());
        setTooltip(Tooltip.of(narration));
    }

    @Override
    protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
        super.renderWidget(context, mouseX, mouseY, delta);
        context.drawTexture(ICON, getX() + 2, getY() + 2, 0.0F, 0.0F, 16, 16, 16, 16);
    }
}
