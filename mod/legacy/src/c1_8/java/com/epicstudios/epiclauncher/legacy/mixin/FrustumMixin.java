package com.epicstudios.epiclauncher.legacy.mixin;

import net.minecraft.client.render.BaseFrustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Is a box on the screen? The game tries all 8 corners against each side; the innermost corner is enough. */
@Mixin(BaseFrustum.class)
public class FrustumMixin {
	@Shadow public float[][] homogeneousCoordinates;

	@Inject(method = "isInFrustum", at = @At("HEAD"), cancellable = true)
	private void epic$corner(double x0, double y0, double z0, double x1, double y1, double z1, CallbackInfoReturnable<Boolean> cir) {
		for (int i = 0; i < 6; i++) {
			float[] p = homogeneousCoordinates[i];
			if (p[0] * (p[0] > 0 ? x1 : x0) + p[1] * (p[1] > 0 ? y1 : y0) + p[2] * (p[2] > 0 ? z1 : z0) + p[3] <= 0) {
				cir.setReturnValue(false);
				return;
			}
		}
		cir.setReturnValue(true);
	}
}
