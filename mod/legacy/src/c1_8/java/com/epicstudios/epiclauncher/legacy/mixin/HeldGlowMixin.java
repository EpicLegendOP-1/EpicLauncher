package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.Shine;
import net.minecraft.client.render.item.ItemRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemRenderer.class)
public class HeldGlowMixin {
	@Inject(method = "renderGlint", at = @At("HEAD"), cancellable = true)
	private void epic$far(CallbackInfo ci) {
		if (Shine.far) ci.cancel();
	}
}
