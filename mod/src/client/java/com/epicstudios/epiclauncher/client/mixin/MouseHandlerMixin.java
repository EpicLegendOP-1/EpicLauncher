package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.platform.Platform;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Freelook, slower mouse while zoomed, and scroll to zoom. */
@Mixin(MouseHandler.class)
public class MouseHandlerMixin {
	@WrapOperation(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
	private void epic$turn(LocalPlayer player, double dx, double dy, Operation<Void> turn) {
		double k = Modules.ZOOM.mouse();
		if (Modules.FREELOOK.active()) Modules.FREELOOK.turn(dx * k, dy * k);
		else turn.call(player, dx * k, dy * k);
	}

	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void epic$scroll(long window, double dx, double dy, CallbackInfo ci) {
		if (Platform.screen() == null && Modules.ZOOM.scrolled(dy)) ci.cancel();
	}
}
