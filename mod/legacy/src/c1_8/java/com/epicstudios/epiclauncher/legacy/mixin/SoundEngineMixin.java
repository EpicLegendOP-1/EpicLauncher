package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.rewind.SoundTrack;
import com.epicstudios.epiclauncher.legacy.LegacySounds;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** While a video is exported, its SoundTrack stands in for the sound engine. */
@Mixin(SoundSystem.class)
public class SoundEngineMixin {
	@Inject(method = "play(Lnet/minecraft/client/sound/SoundInstance;)V", at = @At("HEAD"), cancellable = true)
	private void epic$play(SoundInstance s, CallbackInfo ci) {
		if (LegacySounds.take(s)) ci.cancel();
	}

	@Inject(method = "tick()V", at = @At("HEAD"))
	private void epic$tick(CallbackInfo ci) {
		if (SoundTrack.now() != null) SoundTrack.now().tick();
	}

	@Inject(method = "stop(Lnet/minecraft/client/sound/SoundInstance;)V", at = @At("HEAD"))
	private void epic$stop(SoundInstance s, CallbackInfo ci) {
		if (SoundTrack.now() != null) SoundTrack.now().stop(s);
	}

	@Inject(method = "stopAll()V", at = @At("HEAD"))
	private void epic$stopAll(CallbackInfo ci) {
		if (SoundTrack.now() != null) SoundTrack.now().stop(null, null);
	}

	@Inject(method = "isPlaying(Lnet/minecraft/client/sound/SoundInstance;)Z", at = @At("HEAD"), cancellable = true)
	private void epic$playing(SoundInstance s, CallbackInfoReturnable<Boolean> cir) {
		if (SoundTrack.now() != null && SoundTrack.now().playing(s)) cir.setReturnValue(true);
	}
}
