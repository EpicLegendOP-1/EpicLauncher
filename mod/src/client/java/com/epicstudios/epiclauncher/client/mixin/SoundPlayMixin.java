package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.rewind.SoundTrack;
import com.epicstudios.epiclauncher.platform.GameSounds;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** See SoundEngineMixin. These two look different in 1.21.1. */
@Mixin(SoundEngine.class)
public class SoundPlayMixin {
	@Inject(method = "play(Lnet/minecraft/client/resources/sounds/SoundInstance;)Lnet/minecraft/client/sounds/SoundEngine$PlayResult;", at = @At("HEAD"), cancellable = true)
	private void epic$play(SoundInstance s, CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
		if (GameSounds.take(s)) cir.setReturnValue(SoundEngine.PlayResult.STARTED);
	}

	@Inject(method = "stop(Lnet/minecraft/resources/Identifier;Lnet/minecraft/sounds/SoundSource;)V", at = @At("HEAD"))
	private void epic$stop(Identifier event, SoundSource category, CallbackInfo ci) {
		if (SoundTrack.now() != null) SoundTrack.now().stop(event == null ? null : event.toString(), category == null ? null : category.getName());
	}
}
