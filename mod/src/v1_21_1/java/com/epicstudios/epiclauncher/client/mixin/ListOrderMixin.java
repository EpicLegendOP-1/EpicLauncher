package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import java.util.Comparator;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Epic Logo: players who use Epic Client come first in the player list, before it is cut to 80 names. */
@Mixin(PlayerTabOverlay.class)
public class ListOrderMixin {
	@ModifyArg(method = "getPlayerInfos", at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;sorted(Ljava/util/Comparator;)Ljava/util/stream/Stream;"))
	private Comparator<PlayerInfo> epic$first(Comparator<PlayerInfo> order) {
		return Modules.LOGO.first(order, p -> p.getProfile().getId());
	}
}
