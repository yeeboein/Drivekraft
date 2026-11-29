package com.drivekraft.gui;

import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.List;
import java.util.function.Function;

/** Widget construction that differs between Minecraft versions. */
public final class Widgets {
    private Widgets() {}

    public static <T> CycleButton<T> cycle(Function<T, Text> label, T initial, List<T> values) {
        return new CycleButton<>(label, initial, values);
    }

    /** A tooltip from a text ({@code Tooltip} since 1.19.3; older versions keep the text). */
    public static GuiTip tip(Text text) {
        //#if MC >= 1.19.3
        return net.minecraft.client.gui.tooltip.Tooltip.of(text);
        //#else
        return text;
        //#endif
    }

    public static void setTooltip(ButtonWidget button, GuiTip tip) {
        //#if MC >= 1.19.3
        button.setTooltip(tip);
        //#endif
    }

    public static void setTooltip(net.minecraft.client.gui.widget.TextFieldWidget field, GuiTip tip) {
        //#if MC >= 1.19.3
        field.setTooltip(tip);
        //#endif
    }

    public static void clearTooltip(ButtonWidget button) {
        //#if MC >= 1.19.3
        button.setTooltip(null);
        //#endif
    }

    /** Widget position (getX()/getY() since 1.19.3, public fields before). */
    public static int x(GuiWidget w) {
        //#if MC >= 1.19.3
        return w.getX();
        //#else
        return w.x;
        //#endif
    }

    public static int y(GuiWidget w) {
        //#if MC >= 1.19.3
        return w.getY();
        //#else
        return w.y;
        //#endif
    }

    public static void placeholder(net.minecraft.client.gui.widget.TextFieldWidget field, Text text) {
        //#if MC >= 1.19.3
        field.setPlaceholder(text);
        //#endif
    }

    public static Builder builder(Text message, ButtonWidget.PressAction onPress) {
        return new Builder(message, onPress);
    }

    /** Same shape as vanilla's ButtonWidget.builder (1.19.3+), on every version. */
    public static final class Builder {
        private final Text message;
        private final ButtonWidget.PressAction onPress;
        private int x, y, w = 150, h = 20;
        private GuiTip tip;

        Builder(Text message, ButtonWidget.PressAction onPress) {
            this.message = message;
            this.onPress = onPress;
        }

        public Builder dimensions(int x, int y, int w, int h) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            return this;
        }

        public Builder tooltip(GuiTip tip) {
            this.tip = tip;
            return this;
        }

        public ButtonWidget build() {
            //#if MC >= 1.19.3
            ButtonWidget.Builder b = ButtonWidget.builder(message, onPress).dimensions(x, y, w, h);
            if (tip != null) b.tooltip(tip);
            return b.build();
            //#else
            return new ButtonWidget(x, y, w, h, message, onPress);
            //#endif
        }
    }
}
