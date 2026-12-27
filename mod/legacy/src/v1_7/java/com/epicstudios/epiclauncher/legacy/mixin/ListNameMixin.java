package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.legacy.Logo;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.class_482;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Epic Logo: in the player list. It only has names in this version, so the IDs come from the players nearby. */
@Mixin(InGameHud.class)
public class ListNameMixin {
	@ModifyExpressionValue(method = "render(FZII)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/scoreboard/Team;decorateName(Lnet/minecraft/scoreboard/AbstractTeam;Ljava/lang/String;)Ljava/lang/String;", ordinal = 0))
	private String epic$logo(String shown, @Local class_482 entry) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.world != null) for (Object o : mc.world.playerEntities) {
			PlayerEntity p = (PlayerEntity) o;
			if (p.getTranslationKey().equals(entry.field_1679)) return Modules.LOGO.listed(p.getUuid()) ? Logo.before(shown, p.getUuid(), entry.field_1679) : shown;
		}
		return shown;
	}
}
