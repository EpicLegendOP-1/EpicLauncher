package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.render.item.HeldItemRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hand View and Fire Control. */
@Mixin(HeldItemRenderer.class)
public class HandMixin {
	@Unique private boolean epic$hand, epic$fire;

	@Inject(method = "renderArmHoldingItem", at = @At("HEAD"))
	private void epic$place(float delta, CallbackInfo ci) {
		epic$hand = Modules.HAND_VIEW.enabled();
		if (!epic$hand) return;
		float s = Modules.HAND_VIEW.size.f() / 100;
		GlStateManager.pushMatrix();
		GlStateManager.translate(Modules.HAND_VIEW.x.f() / 100, Modules.HAND_VIEW.y.f() / 100, Modules.HAND_VIEW.z.f() / 100);
		GlStateManager.scale(s, s, s);
	}

	@Inject(method = "renderArmHoldingItem", at = @At("RETURN"))
	private void epic$placed(float delta, CallbackInfo ci) {
		if (epic$hand) GlStateManager.popMatrix();
	}

	@Inject(method = "renderFireOverlay", at = @At("HEAD"), cancellable = true)
	private void epic$fire(float delta, CallbackInfo ci) {
		epic$fire = false;
		if (!Modules.LOW_FIRE.enabled()) return;
		if (Modules.LOW_FIRE.hide.on()) {
			ci.cancel();
			return;
		}
		GlStateManager.pushMatrix();
		GlStateManager.translate(0, -0.45f * Modules.LOW_FIRE.height.f() / 100, 0);
		epic$fire = true;
	}

	@Inject(method = "renderFireOverlay", at = @At("RETURN"))
	private void epic$fireEnd(float delta, CallbackInfo ci) {
		if (epic$fire) GlStateManager.popMatrix();
	}
}
