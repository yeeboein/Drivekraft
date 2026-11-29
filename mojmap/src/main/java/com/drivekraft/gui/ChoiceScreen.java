package com.drivekraft.gui;

import com.drivekraft.mc.Compat;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.IntConsumer;

/** A simple "pick one" screen (used to choose a drive). */
public class ChoiceScreen extends Screen {
    private final Screen parent;
    private final Component message;
    private final List<Component> options;
    private final IntConsumer onPick;

    public ChoiceScreen(Screen parent, Component title, Component message, List<Component> options, IntConsumer onPick) {
        super(title);
        this.parent = parent;
        this.message = message;
        this.options = options;
        this.onPick = onPick;
    }

    @Override
    protected void init() {
        int y = Math.max(50, height / 2 - options.size() * 12 - 10);
        for (int i = 0; i < options.size(); i++) {
            int index = i;
            addRenderableWidget(Button.builder(options.get(i), b -> onPick.accept(index))
                    .bounds(width / 2 - 125, y + i * 24, 250, 20).build());
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose())
                .bounds(width / 2 - 75, y + options.size() * 24 + 8, 150, 20).build());
    }

    @Override
    public void onClose() {
        Compat.setScreen(parent);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        super.extractRenderState(context, mouseX, mouseY, delta);
        int y = Math.max(50, height / 2 - options.size() * 12 - 10);
        context.centeredText(font, title, width / 2, y - 34, 0xFFFFFFFF);
        context.centeredText(font, message, width / 2, y - 20, 0xFFA0A0A0);
    }
}
