package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.BossHealthOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BossHealthOverlay.class)
public class BossBarMixin {
	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void epic$start(PoseStack pose, CallbackInfo ci) {
		if (Modules.BOSS_BAR.enabled() && Modules.BOSS_BAR.hide.on()) {
			ci.cancel();
			return;
		}
		pose.pushPose();
		if (!Modules.BOSS_BAR.enabled()) return;
		float s = Modules.BOSS_BAR.size.f();
		pose.translate(Minecraft.getInstance().getWindow().getGuiScaledWidth() * (1 - s) / 2, Modules.BOSS_BAR.offset.f(), 0);
		pose.scale(s, s, 1);
	}

	@Inject(method = "render", at = @At("RETURN"))
	private void epic$end(PoseStack pose, CallbackInfo ci) {
		if (Modules.BOSS_BAR.enabled() && Modules.BOSS_BAR.hide.on()) return;
		pose.popPose();
	}
}
