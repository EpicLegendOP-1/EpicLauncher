package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.rewind.Replay;
import com.epicstudios.epiclauncher.platform.Game16;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameRenderer.class)
public class FovMixin {
	@ModifyReturnValue(method = "getFov", at = @At("RETURN"))
	private double epic$zoom(double fov, @Local(argsOnly = true) boolean world) {
		return world ? Game16.fov = Replay.fov(Modules.ZOOM.fov((float) fov)) : fov;
	}
}
