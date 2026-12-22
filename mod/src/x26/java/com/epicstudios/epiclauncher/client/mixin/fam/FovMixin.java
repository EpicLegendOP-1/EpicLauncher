package com.epicstudios.epiclauncher.client.mixin.fam;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.rewind.Replay;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Camera.class)
public class FovMixin {
	@ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
	private float epic$zoom(float fov) {
		return Replay.fov(Modules.ZOOM.fov(fov));
	}
}
