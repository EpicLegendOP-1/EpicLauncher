package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.List;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Epic Logo: players who use Epic Client come first in the player list, before it is cut to 80 names. */
@Mixin(PlayerListHud.class)
public class ListOrderMixin {
	@ModifyExpressionValue(method = "render", at = @At(value = "INVOKE", target = "Lcom/google/common/collect/Ordering;sortedCopy(Ljava/lang/Iterable;)Ljava/util/List;", remap = false))
	private List<PlayerListEntry> epic$first(List<PlayerListEntry> players) {
		return Modules.LOGO.first(players, p -> p.getProfile().getId());
	}
}
