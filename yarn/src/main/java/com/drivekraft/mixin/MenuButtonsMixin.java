package com.drivekraft.mixin;

import com.drivekraft.DrivekraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds the Drivekraft buttons on Minecraft versions whose Fabric API has no screen events (before 1.16.2). */
@Mixin({TitleScreen.class, SelectWorldScreen.class})
public abstract class MenuButtonsMixin extends Screen {
    protected MenuButtonsMixin(Text title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void drivekraft$addButtons(CallbackInfo ci) {
        //#if MC < 1.16.2
        DrivekraftClient.addMenuButtons(this, width, height, this::addButton);
        //#endif
    }
}
