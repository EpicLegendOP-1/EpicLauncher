package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.BossBarHud;
import net.minecraft.client.util.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Moves, resizes or hides the boss bars. */
@Mixin(BossBarHud.class)
public class BossBarMixin {
	@Unique private boolean epic$boss;

	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void epic$bossBar(CallbackInfo ci) {
		epic$boss = Modules.BOSS_BAR.enabled();
		if (!epic$boss) return;
		if (Modules.BOSS_BAR.hide.on()) {
			ci.cancel();
			return;
		}
		float s = Modules.BOSS_BAR.size.f();
		GlStateManager.pushMatrix();
		GlStateManager.translate(new Window(MinecraftClient.getInstance()).getWidth() * (1 - s) / 2, Modules.BOSS_BAR.offset.f(), 0);
		GlStateManager.scale(s, s, 1);
	}

	@Inject(method = "render", at = @At("RETURN"))
	private void epic$bossBarEnd(CallbackInfo ci) {
		if (epic$boss) GlStateManager.popMatrix();
	}
}
