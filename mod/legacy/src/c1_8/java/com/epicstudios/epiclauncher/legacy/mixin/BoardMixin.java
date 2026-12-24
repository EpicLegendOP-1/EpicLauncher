package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.Speed;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.util.Window;
import net.minecraft.scoreboard.ScoreboardObjective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The scoreboard sorts, measures and draws up to 15 lines; 60 times a second is enough. */
@Mixin(InGameHud.class)
public class BoardMixin {
	@Shadow
	private void renderScoreboardObjective(ScoreboardObjective objective, Window window) {}

	@Redirect(method = "render(F)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/InGameHud;renderScoreboardObjective(Lnet/minecraft/scoreboard/ScoreboardObjective;Lnet/minecraft/client/util/Window;)V"))
	private void epic$board(InGameHud hud, ScoreboardObjective objective, Window window) {
		Speed.board(() -> renderScoreboardObjective(objective, window));
	}
}
