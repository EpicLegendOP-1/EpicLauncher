package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.legacy.LegacyReplay;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.player.PlayerEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Particles face the camera, also with Freelook and in replays. */
@Mixin(Camera.class)
public class CameraMixin {
	@Redirect(method = "update", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/entity/player/PlayerEntity;yaw:F"))
	private static float epic$yaw(PlayerEntity e) {
		double[] c = LegacyReplay.freeCamera();
		return c != null ? (float) c[3] : Modules.FREELOOK.active() ? Modules.FREELOOK.yaw() : e.yaw;
	}

	@Redirect(method = "update", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/entity/player/PlayerEntity;pitch:F"))
	private static float epic$pitch(PlayerEntity e) {
		double[] c = LegacyReplay.freeCamera();
		return c != null ? (float) c[4] : Modules.FREELOOK.active() ? Modules.FREELOOK.pitch() : e.pitch;
	}
}
