package com.drivekraft.mixin;

import com.drivekraft.config.DrivekraftConfig;
import com.drivekraft.gui.DrivekraftWorldsScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** "Start in Drivekraft": the Singleplayer button opens Drivekraft Worlds instead of the vanilla list. */
@Mixin(MinecraftClient.class)
public abstract class SingleplayerRedirectMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen drivekraft$redirect(Screen screen) {
        if (screen instanceof SelectWorldScreen && DrivekraftConfig.get().singleplayerOpensDrivekraft() && !DrivekraftWorldsScreen.consumeShowVanillaOnce()) {
            return new DrivekraftWorldsScreen(((SelectWorldScreenAccessor) screen).drivekraft$parent());
        }
        return screen;
    }
}
