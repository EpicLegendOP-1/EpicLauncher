package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.Speed;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Waiting that every frame would do for nothing. */
@Mixin(MinecraftClient.class)
public class SpeedMixin {
	@Inject(method = "runGameLoop", at = @At("HEAD"))
	private void epic$frame(CallbackInfo ci) { Speed.frame(); }

	/** Asking for errors makes the graphics driver finish its work first. */
	@Inject(method = "setGlErrorMessage", at = @At("HEAD"), cancellable = true)
	private void epic$noErrorCheck(CallbackInfo ci) {
		if (Speed.on()) ci.cancel();
	}

	@Redirect(method = "runGameLoop", at = @At(value = "INVOKE", target = "Ljava/lang/Thread;yield()V", remap = false))
	private void epic$noPause() {
		if (!Speed.on()) Thread.yield();
	}
}
