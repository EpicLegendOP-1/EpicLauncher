package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hand View, Shield Control and Fire Control. */
@Mixin(HeldItemRenderer.class)
public class HandMixin {
	@Unique private boolean epic$hand, epic$fire, epic$shield;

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

	@Inject(method = "method_12329", at = @At("HEAD"))
	private void epic$shield(AbstractClientPlayerEntity p, float delta, float pitch, Hand hand, float swing, ItemStack stack, float equip, CallbackInfo ci) {
		epic$shield = Modules.LOW_SHIELD.enabled() && stack.getItem() == Items.SHIELD;
		if (!epic$shield) return;
		float s = Modules.LOW_SHIELD.size.f() / 100;
		GlStateManager.pushMatrix();
		GlStateManager.translate(0, -0.6f * Modules.LOW_SHIELD.height.f() / 100, 0);
		GlStateManager.scale(s, s, s);
	}

	@Inject(method = "method_12329", at = @At("RETURN"))
	private void epic$shielded(AbstractClientPlayerEntity p, float delta, float pitch, Hand hand, float swing, ItemStack stack, float equip, CallbackInfo ci) {
		if (epic$shield) GlStateManager.popMatrix();
	}

	@Inject(method = "method_14680", at = @At("HEAD"), cancellable = true)
	private void epic$fire(CallbackInfo ci) {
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

	@Inject(method = "method_14680", at = @At("RETURN"))
	private void epic$fireEnd(CallbackInfo ci) {
		if (epic$fire) GlStateManager.popMatrix();
	}
}
