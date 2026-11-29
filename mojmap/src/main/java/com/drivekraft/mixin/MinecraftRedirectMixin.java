package com.drivekraft.mixin;

import com.drivekraft.config.DrivekraftConfig;
import com.drivekraft.gui.DrivekraftWorldsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * "Start in Drivekraft": the Singleplayer button opens Drivekraft Worlds instead of the vanilla list.
 * (setScreen lives on Minecraft in 26.1 and on Minecraft.gui in 26.2+; whichever doesn't exist is skipped.)
 */
@Mixin(net.minecraft.client.Minecraft.class)
public abstract class MinecraftRedirectMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true, require = 0)
    private Screen drivekraft$redirect(Screen screen) {
        if (screen instanceof SelectWorldScreen && DrivekraftConfig.get().singleplayerOpensDrivekraft() && !DrivekraftWorldsScreen.consumeShowVanillaOnce()) {
            return new DrivekraftWorldsScreen(((SelectWorldScreenAccessor) screen).drivekraft$parent());
        }
        return screen;
    }
}
