package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Stats;
import com.epicstudios.epiclauncher.platform.Fights;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
public class AttackMixin {
	@Inject(method = "attack", at = @At("HEAD"))
	private void epic$hit(Player player, Entity target, CallbackInfo ci) {
		Stats.hit();
		Fights.attacked(target.getId());
		Minecraft mc = Minecraft.getInstance();
		if (mc.hitResult == null) return;
		Stats.lastReach = mc.hitResult.getLocation().distanceTo(player.getEyePosition(1));
		Stats.lastReachMs = System.currentTimeMillis();
	}
}
