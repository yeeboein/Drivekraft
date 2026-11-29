package com.drivekraft.gui;

import net.minecraft.client.gui.widget.CyclingButtonWidget;
import net.minecraft.text.Text;

import java.util.List;
import java.util.function.Function;

/** Widget construction that differs between Minecraft versions. */
public final class Widgets {
    private Widgets() {}

    public static <T> CyclingButtonWidget.Builder<T> cycle(Function<T, Text> label, T initial, List<T> values) {
        //#if MC >= 1.21.11
        return CyclingButtonWidget.builder(label, initial).values(values);
        //#else
        return CyclingButtonWidget.builder(label).values(values).initially(initial);
        //#endif
    }
}
