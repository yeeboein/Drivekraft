package com.drivekraft.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.EntryListWidget;

/** Screen switching and list selection, renamed across Minecraft versions. */
public final class Nav {
    private Nav() {}

    public static void open(Screen screen) {
        //#if MC >= 1.17
        MinecraftClient.getInstance().setScreen(screen);
        //#else
        MinecraftClient.getInstance().openScreen(screen);
        //#endif
    }

    @SuppressWarnings("unchecked")
    public static <E> E selected(EntryListWidget<?> list) {
        //#if MC >= 1.17
        return (E) list.getSelectedOrNull();
        //#else
        return (E) list.getSelected();
        //#endif
    }
}
