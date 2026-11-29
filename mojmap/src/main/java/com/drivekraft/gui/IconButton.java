package com.drivekraft.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** A square button showing the Drivekraft icon (title screen shortcut). */
public class IconButton extends Button {
    private static final Identifier ICON = Identifier.fromNamespaceAndPath("drivekraft", "icon.png");

    public IconButton(int x, int y, Component narration, OnPress onPress) {
        super(x, y, 20, 20, Component.empty(), onPress, s -> narration.copy());
        setTooltip(Tooltip.create(narration));
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        extractDefaultSprite(graphics);
        graphics.blit(RenderPipelines.GUI_TEXTURED, ICON, getX() + 2, getY() + 2, 0.0F, 0.0F, 16, 16, 16, 16);
    }
}
