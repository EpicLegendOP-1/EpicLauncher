package com.epicstudios.epiclauncher.client.mixin.fam;

import com.epicstudios.epiclauncher.client.Modules;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.BossHealthOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BossHealthOverlay.class)
public class BossBarMixin {
	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void epic$start(GuiGraphics g, CallbackInfo ci) {
		if (Modules.BOSS_BAR.enabled() && Modules.BOSS_BAR.hide.on()) {
			ci.cancel();
			return;
		}
		g.pose().pushPose();
		if (!Modules.BOSS_BAR.enabled()) return;
		float s = Modules.BOSS_BAR.size.f();
		g.pose().translate(g.guiWidth() * (1 - s) / 2, Modules.BOSS_BAR.offset.f(), 0);
		g.pose().scale(s, s, 1);
	}

	@Inject(method = "render", at = @At("RETURN"))
	private void epic$end(GuiGraphics g, CallbackInfo ci) {
		if (Modules.BOSS_BAR.enabled() && Modules.BOSS_BAR.hide.on()) return;
		g.pose().popPose();
	}
}
