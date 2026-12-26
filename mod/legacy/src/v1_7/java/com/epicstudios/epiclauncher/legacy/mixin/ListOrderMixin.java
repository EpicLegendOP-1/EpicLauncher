package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.class_482;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

/** Epic Logo: players who use Epic Client come first in the player list. Like the logo there, only players nearby. */
@Mixin(InGameHud.class)
public class ListOrderMixin {
	// The first use, before "playerList", only counts the players. An ordinal above 0 for a field can't work in the finished jar.
	@ModifyExpressionValue(method = "render(FZII)V", at = @At(value = "FIELD", target = "Lnet/minecraft/client/network/ClientPlayNetworkHandler;field_7911:Ljava/util/List;"),
			slice = @Slice(from = @At(value = "CONSTANT", args = "stringValue=playerList")))
	private List<class_482> epic$first(List<class_482> players) {
		Map<String, UUID> near = new HashMap<String, UUID>();
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.world != null) for (Object o : mc.world.playerEntities) near.put(((PlayerEntity) o).getTranslationKey(), ((PlayerEntity) o).getUuid());
		return Modules.LOGO.first(players, p -> near.get(p.field_1679));
	}
}
