package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.player.PlayerEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Particles face the camera, also with Freelook. */
@Mixin(Camera.class)
public class CameraMixin {
	@Redirect(method = "update", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/entity/player/PlayerEntity;yaw:F"))
	private static float epic$yaw(PlayerEntity e) { return Modules.FREELOOK.active() ? Modules.FREELOOK.yaw() : e.yaw; }

	@Redirect(method = "update", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/entity/player/PlayerEntity;pitch:F"))
	private static float epic$pitch(PlayerEntity e) { return Modules.FREELOOK.active() ? Modules.FREELOOK.pitch() : e.pitch; }
}
