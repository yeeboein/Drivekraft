package com.drivekraft.gui;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;

import java.util.List;
import java.util.function.IntConsumer;

/** A simple "pick one" screen (used to choose a drive). */
public class ChoiceScreen extends Screen {
    private final Screen parent;
    private final Text message;
    private final List<Text> options;
    private final IntConsumer onPick;

    public ChoiceScreen(Screen parent, Text title, Text message, List<Text> options, IntConsumer onPick) {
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
            addDrawableChild(ButtonWidget.builder(options.get(i), b -> onPick.accept(index))
                    .dimensions(width / 2 - 125, y + i * 24, 250, 20).build());
        }
        addDrawableChild(ButtonWidget.builder(ScreenTexts.CANCEL, b -> close())
                .dimensions(width / 2 - 75, y + options.size() * 24 + 8, 150, 20).build());
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        int y = Math.max(50, height / 2 - options.size() * 12 - 10);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, y - 34, 0xFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer, message, width / 2, y - 20, 0xA0A0A0);
    }
}
