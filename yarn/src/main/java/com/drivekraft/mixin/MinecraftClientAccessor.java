package com.drivekraft.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.world.level.storage.LevelStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Used on Minecraft versions before 1.19 to open a world from a USB folder. */
@Mixin(MinecraftClient.class)
public interface MinecraftClientAccessor {
    @Mutable
    @Accessor("levelStorage")
    void drivekraft$setLevelStorage(LevelStorage storage);
}
