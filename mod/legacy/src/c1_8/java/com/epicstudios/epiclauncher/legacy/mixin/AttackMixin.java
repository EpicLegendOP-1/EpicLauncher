package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Stats;
import com.epicstudios.epiclauncher.legacy.Fights;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayerInteractionManager.class)
public class AttackMixin {
	@Inject(method = "attackEntity", at = @At("HEAD"))
	private void epic$hit(PlayerEntity player, Entity target, CallbackInfo ci) {
		Stats.hit();
		Fights.attacked(target.getEntityId());
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.result == null || mc.result.pos == null) return;
		Vec3d eye = player.getCameraPosVec(1), at = mc.result.pos;
		double x = at.x - eye.x, y = at.y - eye.y, z = at.z - eye.z;
		Stats.lastReach = Math.sqrt(x * x + y * y + z * z);
		Stats.lastReachMs = System.currentTimeMillis();
	}
}
