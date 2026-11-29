package com.drivekraft.gui;

import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * "Label: Value" button that cycles through values when clicked. Drivekraft's own, because vanilla's
 * cycling button doesn't exist in older versions and changed its API several times.
 */
public final class CycleButton<T> {
    private final Function<T, Text> label;
    private final List<T> values;
    private T value;
    private Function<T, GuiTip> tooltip;

    public CycleButton(Function<T, Text> label, T initial, List<T> values) {
        this.label = label;
        this.values = values;
        this.value = values.contains(initial) ? initial : values.get(0);
    }

    public static CycleButton<Boolean> onOff(boolean initial) {
        return new CycleButton<>(v -> Txt.tr(v ? "options.on" : "options.off"), initial, List.of(true, false));
    }

    public CycleButton<T> tooltip(Function<T, GuiTip> tooltip) {
        this.tooltip = tooltip;
        return this;
    }

    private Text message(Text name) {
        return name.copy().append(": ").append(label.apply(value));
    }

    public ButtonWidget build(int x, int y, int w, int h, Text name, BiConsumer<ButtonWidget, T> onChange) {
        ButtonWidget[] self = new ButtonWidget[1];
        self[0] = Widgets.builder(message(name), b -> {
            value = values.get((values.indexOf(value) + 1) % values.size());
            b.setMessage(message(name));
            if (tooltip != null) Widgets.setTooltip(b, tooltip.apply(value));
            onChange.accept(b, value);
        }).dimensions(x, y, w, h).build();
        if (tooltip != null) Widgets.setTooltip(self[0], tooltip.apply(value));
        return self[0];
    }
}
