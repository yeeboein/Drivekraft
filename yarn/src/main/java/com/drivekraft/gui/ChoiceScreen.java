package com.drivekraft.gui;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.List;
import java.util.function.IntConsumer;

/** A simple "pick one" screen (used to choose a drive). */
public class ChoiceScreen extends DkScreen {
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
            add(Widgets.builder(options.get(i), b -> onPick.accept(index))
                    .dimensions(width / 2 - 125, y + i * 24, 250, 20).build());
        }
        add(Widgets.builder(Txt.tr("gui.cancel"), b -> close())
                .dimensions(width / 2 - 75, y + options.size() * 24 + 8, 150, 20).build());
    }

    //#if MC < 1.18
    @Override
    public void onClose() {
        close();
    }
    //#endif

    //#if MC >= 1.18
    @Override
    //#endif
    public void close() {
        Nav.open(parent);
    }

    @Override
    public void render(GuiCtx context, int mouseX, int mouseY, float delta) {
        //#if MC < 1.20.2
        renderBackground(context);
        //#endif
        super.render(context, mouseX, mouseY, delta);
        int y = Math.max(50, height / 2 - options.size() * 12 - 10);
        new Gfx(context).drawCenteredTextWithShadow(textRenderer, title, width / 2, y - 34, 0xFFFFFF);
        new Gfx(context).drawCenteredTextWithShadow(textRenderer, message, width / 2, y - 20, 0xA0A0A0);
    }
}
