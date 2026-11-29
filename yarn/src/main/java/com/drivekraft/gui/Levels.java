package com.drivekraft.gui;

import net.minecraft.world.level.storage.LevelStorage;
import net.minecraft.world.level.storage.LevelSummary;

import java.util.List;

/** Reading the world list of a saves folder (async since 1.19). */
public final class Levels {
    private Levels() {}

    public static List<LevelSummary> summaries(LevelStorage storage) throws Exception {
        //#if MC >= 1.19
        return storage.loadSummaries(storage.getLevelList()).join();
        //#else
        return storage.getLevelList();
        //#endif
    }
}
