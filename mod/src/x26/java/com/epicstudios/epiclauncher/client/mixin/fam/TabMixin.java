package com.epicstudios.epiclauncher.client.mixin.fam;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.mods.VisualMods;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Shows ping as a number in the player list. */
@Mixin(PlayerTabOverlay.class)
public class TabMixin {
	@Inject(method = "extractPingIcon", at = @At("HEAD"), cancellable = true)
	private void epic$ping(GuiGraphicsExtractor g, int slotWidth, int x, int y, PlayerInfo info, CallbackInfo ci) {
		if (!Modules.TAB.enabled()) return;
		ci.cancel();
		String s = info.getLatency() < 0 ? "?" : String.valueOf(Math.min(info.getLatency(), 9999));
		var font = Minecraft.getInstance().font;
		// half size, so the number fits where the bars were
		g.pose().pushMatrix();
		g.pose().translate(x + slotWidth - 1, y + 2);
		g.pose().scale(0.5f, 0.5f);
		g.text(font, s, -font.width(s), 0, VisualMods.TabEditor.colour(info.getLatency()), true);
		g.pose().popMatrix();
	}
}
