package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.rewind.Exporter;
import com.epicstudios.epiclauncher.client.rewind.Replay;
import com.epicstudios.epiclauncher.platform.PageScreen;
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

	/** Replayed packets would bring up the "Loading terrain" screen. */
	@Inject(method = "setScreenAndShow", at = @At("HEAD"), cancellable = true)
	private void epic$noScreens(Screen screen, CallbackInfo ci) {
		Replay r = Replay.active();
		if (r != null && r.blocksScreen(screen instanceof PageScreen p ? p.page : screen)) ci.cancel();
	}
}
