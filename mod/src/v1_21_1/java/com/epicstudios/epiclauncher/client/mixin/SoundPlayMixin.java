package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.rewind.SoundTrack;
import com.epicstudios.epiclauncher.platform.GameSounds;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** See SoundEngineMixin. These two look different in newer versions. */
@Mixin(SoundEngine.class)
public class SoundPlayMixin {
	@Inject(method = "play(Lnet/minecraft/client/resources/sounds/SoundInstance;)V", at = @At("HEAD"), cancellable = true)
	private void epic$play(SoundInstance s, CallbackInfo ci) {
		if (GameSounds.take(s)) ci.cancel();
	}

	@Inject(method = "stop(Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/sounds/SoundSource;)V", at = @At("HEAD"))
	private void epic$stop(ResourceLocation event, SoundSource category, CallbackInfo ci) {
		if (SoundTrack.now() != null) SoundTrack.now().stop(event == null ? null : event.toString(), category == null ? null : category.getName());
	}
}
