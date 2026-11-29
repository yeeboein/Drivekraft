package com.drivekraft.mixin;

import com.drivekraft.config.DrivekraftConfig;
import com.drivekraft.gui.UsbListEntries;
import com.drivekraft.world.UsbWorldCache;
import com.drivekraft.world.WorldRef;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList;
import net.minecraft.world.level.storage.LevelSummary;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Adds a "Drivekraft Worlds (USB)" section below the worlds of this computer in the Singleplayer list. */
@Mixin(WorldSelectionList.class)
public abstract class WorldListMixin extends ObjectSelectionList<WorldSelectionList.Entry> {
    @Shadow @Final private WorldSelectionList.EntryType entryType;
    private String drivekraft$query = "";

    protected WorldListMixin(Minecraft minecraft, int width, int height, int y, int itemHeight) {
        super(minecraft, width, height, y, itemHeight);
    }

    @Shadow private String filter;

    @Shadow private List<LevelSummary> currentlyDisplayedLevels;

    @Shadow private void fillLevels(String filter, List<LevelSummary> levels) {}

    /** No worlds on this computer: vanilla would jump straight to "Create World"; show the USB worlds instead. */
    @Inject(method = "handleNewLevels", at = @At("HEAD"), cancellable = true)
    private void drivekraft$keepListForUsbWorlds(List<LevelSummary> levels, CallbackInfo ci) {
        if (levels != null && levels.isEmpty() && entryType == WorldSelectionList.EntryType.SINGLEPLAYER
                && DrivekraftConfig.get().usbWorldsInSingleplayer && UsbWorldCache.anyNow()) {
            fillLevels(filter == null ? "" : filter, levels);
            this.currentlyDisplayedLevels = levels; // what vanilla does too, so the list isn't rebuilt every frame
            ci.cancel();
        }
    }

    @Inject(method = "fillLevels", at = @At("TAIL"))
    private void drivekraft$addUsbWorlds(String filter, List<LevelSummary> levels, CallbackInfo ci) {
        if (entryType != WorldSelectionList.EntryType.SINGLEPLAYER || !DrivekraftConfig.get().usbWorldsInSingleplayer) return;
        String query = filter == null ? "" : filter.toLowerCase(Locale.ROOT);
        drivekraft$query = query;
        UsbWorldCache.get(worlds -> minecraft.execute(() -> drivekraft$show(worlds, query)));
    }

    private void drivekraft$show(List<WorldRef> worlds, String query) {
        if (!query.equals(drivekraft$query)) return; // a newer search is running
        // keep a selected USB world selected when the list refreshes
        java.nio.file.Path selected = getSelected() instanceof UsbListEntries.Row row ? row.world.path : null;
        List<WorldSelectionList.Entry> old = new ArrayList<>();
        for (WorldSelectionList.Entry e : children()) if (e instanceof UsbListEntries.DrivekraftRow) old.add(e);
        removeEntries(old);
        List<WorldRef> shown = worlds.stream().filter(w -> w.name.toLowerCase(Locale.ROOT).contains(query)).toList();
        if (shown.isEmpty()) return;
        addEntry(new UsbListEntries.Header(shown.size()));
        for (WorldRef w : shown) {
            UsbListEntries.Row row = new UsbListEntries.Row((WorldSelectionList) (Object) this, w);
            addEntry(row);
            if (w.path.equals(selected)) setSelected(row);
        }
    }
}
