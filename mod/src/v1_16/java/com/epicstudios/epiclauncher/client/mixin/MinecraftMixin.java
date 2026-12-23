package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.EpicClient;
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

	/** Replayed packets would bring up the "Loading terrain" screen. */
	@Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
	private void epic$noScreens(Screen screen, CallbackInfo ci) {
		if (Replay.takesScreen(screen)) ci.cancel();
	}

	@Inject(method = "tick", at = @At("HEAD"))
	private void epic$replay(CallbackInfo ci) {
		if (Replay.active() != null) Replay.active().beginTick();
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void epic$tick(CallbackInfo ci) {
		if (Replay.active() != null) Replay.active().endTick();
		EpicClient.tick();
	}
}
