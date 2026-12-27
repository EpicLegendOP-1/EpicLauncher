package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.legacy.Logo;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Epic Logo: in the player list. */
@Mixin(PlayerListHud.class)
public class ListNameMixin {
	@ModifyReturnValue(method = "getPlayerName", at = @At("RETURN"))
	private String epic$logo(String name, PlayerListEntry p) {
		return Modules.LOGO.listed(p.getProfile().getId()) ? Logo.before(name, p.getProfile().getId(), p.getProfile().getName()) : name;
	}
}
