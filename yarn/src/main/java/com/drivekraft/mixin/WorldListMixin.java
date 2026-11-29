package com.drivekraft.mixin;

import com.drivekraft.config.DrivekraftConfig;
import com.drivekraft.gui.UsbListEntries;
import com.drivekraft.world.UsbWorldCache;
import com.drivekraft.world.WorldRef;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.world.WorldListWidget;
import net.minecraft.client.gui.widget.AlwaysSelectedEntryListWidget;
import net.minecraft.world.level.storage.LevelSummary;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Locale;

/** Adds a "Drivekraft Worlds (USB)" section below the worlds of this computer in the Singleplayer list. */
@Mixin(WorldListWidget.class)
public abstract class WorldListMixin extends AlwaysSelectedEntryListWidget<WorldListWidget.Entry> {
    @Shadow @Final WorldListWidget.WorldListType worldListType;
    @Shadow private String search;

    protected WorldListMixin(MinecraftClient client, int width, int height, int y, int itemHeight) {
        super(client, width, height, y, itemHeight);
    }

    @Shadow private void showSummaries(String filter, List<LevelSummary> levels) {}

    @Shadow private List<LevelSummary> levels;

    /** No worlds on this computer: vanilla would jump straight to "Create World"; show the USB worlds instead. */
    @Inject(method = "show", at = @At("HEAD"), cancellable = true)
    private void drivekraft$keepListForUsbWorlds(List<LevelSummary> levels, CallbackInfo ci) {
        if (levels != null && levels.isEmpty() && worldListType == WorldListWidget.WorldListType.SINGLEPLAYER
                && DrivekraftConfig.get().usbWorldsInSingleplayer && UsbWorldCache.anyNow()) {
            this.levels = levels; // what vanilla does too, so the list isn't rebuilt every frame
            showSummaries(search == null ? "" : search, levels);
            ci.cancel();
        }
    }

    @Inject(method = "showSummaries", at = @At("TAIL"))
    private void drivekraft$addUsbWorlds(String filter, List<LevelSummary> levels, CallbackInfo ci) {
        if (worldListType != WorldListWidget.WorldListType.SINGLEPLAYER || !DrivekraftConfig.get().usbWorldsInSingleplayer) return;
        String query = filter == null ? "" : filter.toLowerCase(Locale.ROOT);
        UsbWorldCache.get(worlds -> client.execute(() -> drivekraft$show(worlds, query)));
    }

    private void drivekraft$show(List<WorldRef> worlds, String query) {
        if (search != null && !search.toLowerCase(Locale.ROOT).equals(query)) return; // a newer search is running
        // keep a selected USB world selected when the list refreshes
        java.nio.file.Path selected = getSelectedOrNull() instanceof UsbListEntries.Row row ? row.world.path : null;
        for (WorldListWidget.Entry e : new java.util.ArrayList<>(children())) {
            if (e instanceof UsbListEntries.DrivekraftRow) removeEntry(e);
        }
        List<WorldRef> shown = worlds.stream().filter(w -> w.name.toLowerCase(Locale.ROOT).contains(query)).toList();
        if (shown.isEmpty()) return;
        addEntry(new UsbListEntries.Header(shown.size()));
        for (WorldRef w : shown) {
            UsbListEntries.Row row = new UsbListEntries.Row((WorldListWidget) (Object) this, w);
            addEntry(row);
            if (w.path.equals(selected)) setSelected(row);
        }
    }
}
