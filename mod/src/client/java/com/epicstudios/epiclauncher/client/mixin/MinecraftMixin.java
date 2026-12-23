package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.rewind.Exporter;
import com.epicstudios.epiclauncher.client.rewind.Replay;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public class MinecraftMixin {
	@Inject(method = "runTick", at = @At("HEAD"))
	private void epic$export(boolean advance, CallbackInfo ci) {
		Exporter e = Exporter.running();
		if (e != null) e.work();
	}

	/** Until 26.1; newer versions open screens in GuiMixin. */
	@Inject(method = "setScreen", at = @At("HEAD"), cancellable = true, require = 0)
	private void epic$noScreens(Screen screen, CallbackInfo ci) {
		if (Replay.takesScreen(screen)) ci.cancel();
	}

	@Inject(method = "setScreenAndShow", at = @At("HEAD"), cancellable = true)
	private void epic$noLoadingScreen(Screen screen, CallbackInfo ci) {
		if (Replay.takesScreen(screen)) ci.cancel();
	}
}
