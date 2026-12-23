package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.rewind.Rewind;
import net.minecraft.client.render.LoadingScreenRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Jumping back in a replay loads its world again, which should not flash a loading screen. */
@Mixin(LoadingScreenRenderer.class)
public class LoadingMixin {
	@Inject(method = "setProgressPercentage", at = @At("HEAD"), cancellable = true)
	private void epic$quiet(CallbackInfo ci) {
		if (Rewind.playing()) ci.cancel();
	}
}
