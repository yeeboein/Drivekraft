package com.drivekraft.gui;

import com.drivekraft.mc.Compat;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

public class RenameScreen extends Screen {
    private final Screen parent;
    private final String initial;
    private final Consumer<String> onDone;
    private EditBox field;

    public RenameScreen(Screen parent, String initial, Consumer<String> onDone) {
        super(Component.translatable("drivekraft.rename.title"));
        this.parent = parent;
        this.initial = initial;
        this.onDone = onDone;
    }

    @Override
    protected void init() {
        field = new EditBox(font, width / 2 - 100, height / 2 - 20, 200, 20, Component.translatable("drivekraft.rename.title"));
        field.setMaxLength(64);
        field.setValue(field.getValue().isEmpty() ? initial : field.getValue());
        addRenderableWidget(field);
        setInitialFocus(field);
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> done()).bounds(width / 2 - 102, height / 2 + 10, 100, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose()).bounds(width / 2 + 2, height / 2 + 10, 100, 20).build());
    }

    private void done() {
        String name = field.getValue().trim();
        if (!name.isEmpty()) onDone.accept(name);
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (event.isConfirmation()) {
            done();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        Compat.setScreen(parent);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        super.extractRenderState(context, mouseX, mouseY, delta);
        context.centeredText(font, title, width / 2, height / 2 - 40, 0xFFFFFFFF);
    }
}
