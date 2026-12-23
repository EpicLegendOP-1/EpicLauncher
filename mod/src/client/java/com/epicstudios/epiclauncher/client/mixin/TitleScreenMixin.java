package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.TitleMenu;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The light main menu is drawn instead of the moving panorama, the logo and the buttons. */
@Mixin(TitleScreen.class)
public class TitleScreenMixin {
	@Inject(method = {"render", "extractRenderState", "renderBackground", "extractBackground"}, at = @At("HEAD"), cancellable = true)
	private void epic$light(CallbackInfo ci) {
		if (TitleMenu.light()) ci.cancel();
	}
}
