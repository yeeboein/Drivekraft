package com.drivekraft.mixin;

import net.minecraft.client.gui.screen.world.WorldListWidget;
import net.minecraft.world.level.storage.LevelSummary;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets the "→ Drivekraft" button read which world is selected in the vanilla world list. */
//#if MC >= 1.19
@Mixin(WorldListWidget.WorldEntry.class)
//#else
@Mixin(WorldListWidget.Entry.class)
//#endif
public interface WorldEntryAccessor {
    @Accessor("level")
    LevelSummary drivekraft$level();
}
