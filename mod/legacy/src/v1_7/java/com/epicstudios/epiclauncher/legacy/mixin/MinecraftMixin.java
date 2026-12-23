package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.EpicClient;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.rewind.Exporter;
import com.epicstudios.epiclauncher.client.rewind.Playback;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.epicstudios.epiclauncher.legacy.LegacyReplay;
import com.epicstudios.epiclauncher.legacy.PageScreen;
import java.util.Queue;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftClient.class)
public class MinecraftMixin {
	@Shadow public Screen currentScreen;
	@Shadow @Final private Queue<?> tasks;

	@Shadow
	private void runGameLoop() {}

	/** A replay that fails is closed, the game goes on. */
	@Redirect(method = "run", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MinecraftClient;runGameLoop()V"))
	private void epic$survive(MinecraftClient mc) {
		try {
			runGameLoop();
		} catch (Throwable e) {
			if (!Playback.survive(e)) throw e;
		}
	}

	@Inject(method = "runGameLoop", at = @At("HEAD"))
	private void epic$export(CallbackInfo ci) {
		// newer versions do this every frame; here waiting work would stay undone while a replay is paused
		synchronized (tasks) {
			while (!tasks.isEmpty()) ((Runnable) tasks.poll()).run();
		}
		// clicks and keys are read by game ticks, and a paused replay has none
		if (Rewind.playing() && currentScreen != null) currentScreen.handleInput();
		Exporter e = Exporter.running();
		if (e != null) e.work();
	}

	/** Replayed packets would bring up the "Downloading terrain" screen. */
	@Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
	private void epic$noScreens(Screen screen, CallbackInfo ci) {
		LegacyReplay r = LegacyReplay.active();
		if (r != null && r.blocksScreen(screen instanceof PageScreen ? ((PageScreen) screen).page : screen)) {
			r.offer(screen);
			ci.cancel();
		}
	}

	/** Cleaning the memory takes long, and a replay changes worlds often. */
	@Redirect(method = "connect(Lnet/minecraft/client/world/ClientWorld;Ljava/lang/String;)V", at = @At(value = "INVOKE", target = "Ljava/lang/System;gc()V", remap = false))
	private void epic$noCleaning() {
		if (!Rewind.playing()) System.gc();
	}

	@Inject(method = "tick", at = @At("HEAD"))
	private void epic$replay(CallbackInfo ci) {
		LegacyReplay r = LegacyReplay.active();
		if (r != null) r.beginTick();
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void epic$tick(CallbackInfo ci) {
		LegacyReplay r = LegacyReplay.active();
		if (r != null) r.endTick();
		EpicClient.tick();
	}

	/** Scrolling while zoomed changes the zoom, not the held item. */
	@Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lorg/lwjgl/input/Mouse;getEventDWheel()I", remap = false))
	private int epic$scroll() {
		int d = Mouse.getEventDWheel();
		return d != 0 && currentScreen == null && Modules.ZOOM.scrolled(d) ? 0 : d;
	}

	@Inject(method = "getMaxFramerate", at = @At("RETURN"), cancellable = true)
	private void epic$limit(CallbackInfoReturnable<Integer> cir) {
		cir.setReturnValue(Exporter.running() != null ? 260 : Modules.fpsLimit(cir.getReturnValue()));
	}
}
