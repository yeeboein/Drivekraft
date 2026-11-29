package com.drivekraft.gui;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
//#if MC < 1.20
import net.minecraft.client.gui.DrawableHelper;
import com.mojang.blaze3d.systems.RenderSystem;
//#endif

/**
 * The drawing calls Drivekraft's screens use, available with the same names on every Minecraft version
 * (DrawContext since 1.20, MatrixStack + DrawableHelper before).
 */
public final class Gfx {
    private final GuiCtx ctx;

    public Gfx(GuiCtx ctx) {
        this.ctx = ctx;
    }

    public void drawCenteredTextWithShadow(TextRenderer tr, Text text, int x, int y, int color) {
        //#if MC >= 1.20
        ctx.drawCenteredTextWithShadow(tr, text, x, y, color);
        //#else
        tr.drawWithShadow(ctx, text, x - tr.getWidth(text) / 2, y, color);
        //#endif
    }

    public void drawCenteredTextWithShadow(TextRenderer tr, String text, int x, int y, int color) {
        drawCenteredTextWithShadow(tr, Txt.lit(text), x, y, color);
    }

    public void drawTextWithShadow(TextRenderer tr, Text text, int x, int y, int color) {
        drawText(tr, text, x, y, color, true);
    }

    public void drawText(TextRenderer tr, Text text, int x, int y, int color, boolean shadow) {
        //#if MC >= 1.20
        ctx.drawText(tr, text, x, y, color, shadow);
        //#else
        if (shadow) tr.drawWithShadow(ctx, text, x, y, color);
        else tr.draw(ctx, text, x, y, color);
        //#endif
    }

    public void drawText(TextRenderer tr, String text, int x, int y, int color, boolean shadow) {
        drawText(tr, Txt.lit(text), x, y, color, shadow);
    }

    public void fill(int x0, int y0, int x1, int y1, int color) {
        //#if MC >= 1.20
        ctx.fill(x0, y0, x1, y1, color);
        //#else
        DrawableHelper.fill(ctx, x0, y0, x1, y1, color);
        //#endif
    }

    public void texture(Identifier id, int x, int y, int size) {
        //#if MC >= 1.20
        Draw.texture(ctx, id, x, y, size);
        //#else
        //#if MC >= 1.17
        RenderSystem.setShaderTexture(0, id);
        //#else
        net.minecraft.client.MinecraftClient.getInstance().getTextureManager().bindTexture(id);
        //#endif
        RenderSystem.enableBlend();
        DrawableHelper.drawTexture(ctx, x, y, 0.0F, 0.0F, size, size, size, size);
        //#endif
    }

    public void sprite(Identifier id, int x, int y, int w, int h) {
        //#if MC >= 1.20
        Draw.sprite(ctx, id, x, y, w, h);
        //#endif
    }
}
