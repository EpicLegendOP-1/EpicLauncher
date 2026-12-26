package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.List;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Epic Logo: players who use Epic Client come first in the player list, before it is cut to 80 names. */
@Mixin(PlayerTabOverlay.class)
public class ListOrderMixin {
	@ModifyExpressionValue(method = "render", at = @At(value = "INVOKE", target = "Lcom/google/common/collect/Ordering;sortedCopy(Ljava/lang/Iterable;)Ljava/util/List;", remap = false))
	private List<PlayerInfo> epic$first(List<PlayerInfo> players) {
		return Modules.LOGO.first(players, p -> p.getProfile().getId());
	}
}
