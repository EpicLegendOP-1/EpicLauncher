package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lowers or hides the fire overlay. */
@Mixin(ScreenEffectRenderer.class)
public class ScreenEffectMixin {
	@Unique
	private static boolean epic$moved;

	@Inject(method = {"renderFire", "submitFire"}, at = @At("HEAD"), cancellable = true)
	private static void epic$fire(CallbackInfo ci, @Local(argsOnly = true) PoseStack pose) {
		epic$moved = false;
		if (!Modules.LOW_FIRE.enabled()) return;
		if (Modules.LOW_FIRE.hide.on()) {
			ci.cancel();
			return;
		}
		pose.pushPose();
		pose.translate(0, -0.45f * Modules.LOW_FIRE.height.f() / 100, 0);
		epic$moved = true;
	}

	@Inject(method = {"renderFire", "submitFire"}, at = @At("RETURN"))
	private static void epic$fireEnd(CallbackInfo ci, @Local(argsOnly = true) PoseStack pose) {
		if (epic$moved) pose.popPose();
		epic$moved = false;
	}
}
