package com.epicstudios.epiclauncher.lite.mc.mixin;

import com.epicstudios.epiclauncher.lite.mc.Textures;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the theme textures in place after the game (re)loads its own (checked a few times a second). */
@Mixin(Minecraft.class)
public class RefreshMixin {
	private static int epic$tick;

	@Inject(method = "runTick", at = @At("HEAD"))
	private void epic$refresh(boolean render, CallbackInfo ci) {
		if (++epic$tick % 15 == 0) Textures.refresh();
	}
}
