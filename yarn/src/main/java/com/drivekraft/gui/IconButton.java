package com.drivekraft.gui;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.util.Identifier;

/** A square button showing the Drivekraft icon (title screen shortcut). */
public class IconButton extends ButtonWidget {
    private static final Identifier ICON = Ids.of("drivekraft", "icon.png");

    public IconButton(int x, int y, net.minecraft.text.Text narration, PressAction onPress) {
        super(x, y, 20, 20, net.minecraft.text.Text.empty(), onPress, s -> narration.copy());
        setTooltip(Tooltip.of(narration));
    }

    //#if MC >= 1.21.11
    @Override
    protected void drawIcon(DrawContext context, int mouseX, int mouseY, float delta) {
        drawButton(context);
        Draw.texture(context, ICON, getX() + 2, getY() + 2, 16);
    }
    //#elif MC >= 1.20.3
    @Override
    protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
        super.renderWidget(context, mouseX, mouseY, delta);
        Draw.texture(context, ICON, getX() + 2, getY() + 2, 16);
    }
    //#else
    @Override
    public void renderButton(DrawContext context, int mouseX, int mouseY, float delta) {
        super.renderButton(context, mouseX, mouseY, delta);
        Draw.texture(context, ICON, getX() + 2, getY() + 2, 16);
    }
    //#endif
}
