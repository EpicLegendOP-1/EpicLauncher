package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.EpicClient;
import com.epicstudios.epiclauncher.client.rewind.Exporter;
import com.epicstudios.epiclauncher.client.rewind.Playback;
import com.epicstudios.epiclauncher.client.rewind.Replay;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.epicstudios.epiclauncher.client.rewind.Session;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public class MinecraftMixin {
	/** A replay that fails is closed, the game goes on. */
	@WrapOperation(method = "run", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;runTick(Z)V"))
	private void epic$survive(Minecraft mc, boolean advance, Operation<Void> run) {
		try {
			run.call(mc, advance);
		} catch (Throwable e) {
			if (!Playback.survive(e)) throw e;
		}
	}

	/** See Session.clicking. */
	@Inject(method = "handleKeybinds", at = @At("HEAD"))
	private void epic$clicks(CallbackInfo ci) {
		Session.clicking(true);
	}

	@Inject(method = "handleKeybinds", at = @At("RETURN"))
	private void epic$clicksDone(CallbackInfo ci) {
		Session.clicking(false);
	}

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
