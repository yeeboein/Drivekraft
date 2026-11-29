package com.drivekraft.gui;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.function.Consumer;

public class RenameScreen extends DkScreen {
    private final Screen parent;
    private final String initial;
    private final Consumer<String> onDone;
    private TextFieldWidget field;

    public RenameScreen(Screen parent, String initial, Consumer<String> onDone) {
        super(Txt.tr("drivekraft.rename.title"));
        this.parent = parent;
        this.initial = initial;
        this.onDone = onDone;
    }

    @Override
    protected void init() {
        field = new TextFieldWidget(textRenderer, width / 2 - 100, height / 2 - 20, 200, 20, Txt.tr("drivekraft.rename.title"));
        field.setMaxLength(64);
        field.setText(field.getText().isEmpty() ? initial : field.getText());
        add(field);
        setInitialFocus(field);
        add(Widgets.builder(Txt.tr("gui.done"), b -> done()).dimensions(width / 2 - 102, height / 2 + 10, 100, 20).build());
        add(Widgets.builder(Txt.tr("gui.cancel"), b -> close()).dimensions(width / 2 + 2, height / 2 + 10, 100, 20).build());
    }

    private void done() {
        String name = field.getText().trim();
        if (!name.isEmpty()) onDone.accept(name);
    }

    @Override
    //#if MC >= 1.21.9
    public boolean keyPressed(net.minecraft.client.input.KeyInput input) {
        if (input.isEnter()) {
            done();
            return true;
        }
        return super.keyPressed(input);
    }
    //#else
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 257 || keyCode == 335) { // enter
            done();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
    //#endif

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
        new Gfx(context).drawCenteredTextWithShadow(textRenderer, title, width / 2, height / 2 - 40, 0xFFFFFF);
    }
}
