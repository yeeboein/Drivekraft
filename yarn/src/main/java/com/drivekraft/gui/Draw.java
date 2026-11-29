package com.drivekraft.gui;
//#if MC >= 1.20

import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
//#if MC >= 1.21.6
import net.minecraft.client.gl.RenderPipelines;
//#elif MC >= 1.21.2
import net.minecraft.client.render.RenderLayer;
//#endif

/** Texture drawing, which changed in almost every Minecraft version. */
public final class Draw {
    private Draw() {}

    /** Draws a whole square texture (world icons, the Drivekraft icon). */
    public static void texture(DrawContext ctx, Identifier id, int x, int y, int size) {
        //#if MC >= 1.21.6
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, id, x, y, 0.0F, 0.0F, size, size, size, size);
        //#elif MC >= 1.21.2
        ctx.drawTexture(RenderLayer::getGuiTextured, id, x, y, 0.0F, 0.0F, size, size, size, size);
        //#else
        ctx.drawTexture(id, x, y, 0.0F, 0.0F, size, size, size, size);
        //#endif
    }

    /** Draws a GUI sprite such as the vanilla "join world" arrow. */
    public static void sprite(DrawContext ctx, Identifier id, int x, int y, int w, int h) {
        //#if MC >= 1.21.6
        ctx.drawGuiTexture(RenderPipelines.GUI_TEXTURED, id, x, y, w, h);
        //#elif MC >= 1.21.2
        ctx.drawGuiTexture(RenderLayer::getGuiTextured, id, x, y, w, h);
        //#elif MC >= 1.20.2
        ctx.drawGuiTexture(id, x, y, w, h);
        //#else
        // GUI sprites only exist since 1.20.2; the hover highlight alone is shown on older versions
        //#endif
    }
}
//#endif
