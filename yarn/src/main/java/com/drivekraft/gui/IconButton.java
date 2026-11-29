package com.drivekraft.gui;

import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.util.Identifier;

/** A square button showing the Drivekraft icon (title screen shortcut). */
public class IconButton extends ButtonWidget {
    private static final Identifier ICON = Ids.of("drivekraft", "icon.png");

    public IconButton(int x, int y, net.minecraft.text.Text narration, PressAction onPress) {
        //#if MC >= 1.19.3
        super(x, y, 20, 20, Txt.empty(), onPress, s -> narration.copy());
        //#else
        super(x, y, 20, 20, Txt.empty(), onPress);
        //#endif
        Widgets.setTooltip(this, Widgets.tip(narration));
    }

    //#if MC >= 1.21.11
    @Override
    protected void drawIcon(GuiCtx context, int mouseX, int mouseY, float delta) {
        drawButton(context);
        new Gfx(context).texture(ICON, Widgets.x(this) + 2, Widgets.y(this) + 2, 16);
    }
    //#elif MC >= 1.20.3
    @Override
    protected void renderWidget(GuiCtx context, int mouseX, int mouseY, float delta) {
        super.renderWidget(context, mouseX, mouseY, delta);
        new Gfx(context).texture(ICON, Widgets.x(this) + 2, Widgets.y(this) + 2, 16);
    }
    //#else
    @Override
    public void renderButton(GuiCtx context, int mouseX, int mouseY, float delta) {
        super.renderButton(context, mouseX, mouseY, delta);
        new Gfx(context).texture(ICON, Widgets.x(this) + 2, Widgets.y(this) + 2, 16);
    }
    //#endif
}
