package com.drivekraft.gui;

import net.minecraft.client.gui.Drawable;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
//#if MC >= 1.17
import net.minecraft.client.gui.Selectable;
//#else
import net.minecraft.client.MinecraftClient;
import java.util.ArrayList;
import java.util.List;
//#endif

/**
 * Base for Drivekraft's screens: adds widgets the right way for each Minecraft version
 * (before 1.17, lists and other non-button widgets had to be drawn by the screen itself).
 */
public abstract class DkScreen extends Screen {
    //#if MC < 1.17
    private final List<Drawable> extraDrawables = new ArrayList<>();
    //#endif

    protected DkScreen(Text title) {
        super(title);
    }

    //#if MC >= 1.17
    protected <T extends Element & Drawable & Selectable> T add(T widget) {
        return addDrawableChild(widget);
    }

    protected <T extends Element & Selectable> T addInput(T widget) {
        return addSelectableChild(widget);
    }
    //#else
    protected <T extends Element & Drawable> T add(T widget) {
        if (widget instanceof GuiWidget) {
            addButton((GuiWidget) widget);
        } else {
            addChild(widget);
            extraDrawables.add(widget);
        }
        return widget;
    }

    protected <T extends Element> T addInput(T widget) {
        return addChild(widget);
    }

    @Override
    public void init(MinecraftClient client, int width, int height) {
        extraDrawables.clear();
        super.init(client, width, height);
    }

    @Override
    public void render(GuiCtx context, int mouseX, int mouseY, float delta) {
        for (Drawable d : extraDrawables) d.render(context, mouseX, mouseY, delta);
        super.render(context, mouseX, mouseY, delta);
    }
    //#endif
}
