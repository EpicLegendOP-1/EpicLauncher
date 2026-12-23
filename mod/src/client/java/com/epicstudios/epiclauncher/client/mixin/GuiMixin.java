package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.rewind.Replay;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public class GuiMixin {
	/** Since 26.2; older versions open screens in MinecraftMixin. */
	@Inject(method = "setScreen", at = @At("HEAD"), cancellable = true, require = 0)
	private void epic$noScreens(Screen screen, CallbackInfo ci) {
		if (Replay.takesScreen(screen)) ci.cancel();
	}
}
