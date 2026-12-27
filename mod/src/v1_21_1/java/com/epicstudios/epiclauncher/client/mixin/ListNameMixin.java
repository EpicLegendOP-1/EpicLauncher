package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.platform.LogoText;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Epic Logo: in the player list. */
@Mixin(PlayerTabOverlay.class)
public class ListNameMixin {
	@ModifyReturnValue(method = "getNameForDisplay", at = @At("RETURN"))
	private Component epic$logo(Component name, PlayerInfo info) {
		return Modules.LOGO.listed(info.getProfile().getId()) ? LogoText.before(name, info.getProfile().getId(), info.getProfile().getName()) : name;
	}
}
