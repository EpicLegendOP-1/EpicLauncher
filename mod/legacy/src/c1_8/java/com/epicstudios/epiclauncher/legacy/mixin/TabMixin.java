package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.mods.VisualMods;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Shows ping as a number in the player list. */
@Mixin(PlayerListHud.class)
public class TabMixin {
	@Inject(method = "renderLatencyIcon", at = @At("HEAD"), cancellable = true)
	private void epic$ping(int width, int x, int y, PlayerListEntry player, CallbackInfo ci) {
		if (!Modules.TAB.enabled()) return;
		ci.cancel();
		int ms = player.getLatency();
		String s = ms < 0 ? "?" : String.valueOf(Math.min(ms, 9999));
		TextRenderer font = MinecraftClient.getInstance().textRenderer;
		// half size, so the number fits where the bars were
		GlStateManager.pushMatrix();
		GlStateManager.translate(x + width - 1f, y + 2f, 0);
		GlStateManager.scale(0.5f, 0.5f, 1);
		font.draw(s, (float) -font.getStringWidth(s), 0, VisualMods.TabEditor.colour(ms), true);
		GlStateManager.popMatrix();
	}
}
