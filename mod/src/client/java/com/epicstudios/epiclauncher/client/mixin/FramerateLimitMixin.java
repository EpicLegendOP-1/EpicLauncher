package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.rewind.Exporter;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.platform.FramerateLimitTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FramerateLimitTracker.class)
public class FramerateLimitMixin {
	@ModifyReturnValue(method = "getFramerateLimit", at = @At("RETURN"))
	private int epic$background(int limit) {
		return Exporter.running() != null ? 260 : Modules.fpsLimit(limit);
	}
}
