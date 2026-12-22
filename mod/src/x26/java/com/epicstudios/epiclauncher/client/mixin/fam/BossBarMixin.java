package com.epicstudios.epiclauncher.client.mixin.fam;

import com.epicstudios.epiclauncher.client.Modules;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.BossHealthOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BossHealthOverlay.class)
public class BossBarMixin {
	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void epic$start(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (Modules.BOSS_BAR.enabled() && Modules.BOSS_BAR.hide.on()) {
			ci.cancel();
			return;
		}
		g.pose().pushMatrix();
		if (!Modules.BOSS_BAR.enabled()) return;
		float s = Modules.BOSS_BAR.size.f();
		g.pose().translate(g.guiWidth() * (1 - s) / 2, Modules.BOSS_BAR.offset.f());
		g.pose().scale(s, s);
	}

	@Inject(method = "extractRenderState", at = @At("RETURN"))
	private void epic$end(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (Modules.BOSS_BAR.enabled() && Modules.BOSS_BAR.hide.on()) return;
		g.pose().popMatrix();
	}
}
