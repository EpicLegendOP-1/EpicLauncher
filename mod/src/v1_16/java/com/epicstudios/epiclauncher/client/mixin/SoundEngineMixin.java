package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.rewind.SoundTrack;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** While a video is exported, its SoundTrack stands in for the sound engine. SoundPlayMixin hands it the sounds. */
@Mixin(SoundEngine.class)
public class SoundEngineMixin {
	@Inject(method = "tick(Z)V", at = @At("HEAD"))
	private void epic$tick(boolean paused, CallbackInfo ci) {
		if (SoundTrack.now() != null) SoundTrack.now().tick();
	}

	@Inject(method = "stop(Lnet/minecraft/client/resources/sounds/SoundInstance;)V", at = @At("HEAD"))
	private void epic$stop(SoundInstance s, CallbackInfo ci) {
		if (SoundTrack.now() != null) SoundTrack.now().stop(s);
	}

	@Inject(method = "stopAll()V", at = @At("HEAD"))
	private void epic$stopAll(CallbackInfo ci) {
		if (SoundTrack.now() != null) SoundTrack.now().stop(null, null);
	}

	@Inject(method = "isActive(Lnet/minecraft/client/resources/sounds/SoundInstance;)Z", at = @At("HEAD"), cancellable = true)
	private void epic$active(SoundInstance s, CallbackInfoReturnable<Boolean> cir) {
		if (SoundTrack.now() != null && SoundTrack.now().playing(s)) cir.setReturnValue(true);
	}
}
