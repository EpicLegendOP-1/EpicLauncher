package com.epicstudios.epiclauncher.client.mixin.hand;

import com.epicstudios.epiclauncher.client.Modules;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Shield Control and Hand View. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public class HandMixin {
	@Inject(method = {"submitArmWithItem"}, at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", ordinal = 0, shift = At.Shift.AFTER))
	private void epic$place(CallbackInfo ci, @Local(argsOnly = true) PoseStack pose, @Local(argsOnly = true) ItemStack item, @Local(argsOnly = true) InteractionHand hand) {
		if (item.getItem() instanceof ShieldItem && Modules.LOW_SHIELD.enabled()) {
			float s = Modules.LOW_SHIELD.size.f() / 100;
			pose.translate(0, -0.6f * Modules.LOW_SHIELD.height.f() / 100, 0);
			pose.scale(s, s, s);
		}
		if (Modules.HAND_VIEW.enabled()) {
			float side = hand == InteractionHand.MAIN_HAND ? 1 : -1, s = Modules.HAND_VIEW.size.f() / 100;
			pose.translate(side * Modules.HAND_VIEW.x.f() / 100, Modules.HAND_VIEW.y.f() / 100, Modules.HAND_VIEW.z.f() / 100);
			pose.scale(s, s, s);
		}
	}
}
