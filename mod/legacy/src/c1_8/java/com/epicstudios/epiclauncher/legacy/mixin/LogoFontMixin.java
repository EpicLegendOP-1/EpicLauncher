package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.mods.EpicLogo;
import com.epicstudios.epiclauncher.legacy.Letters;
import com.epicstudios.epiclauncher.legacy.Logo;
import net.minecraft.client.font.TextRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Epic Logo: makes the logo a letter that names can start with, and has letters that change the color for ranks. */
@Mixin(TextRenderer.class)
public class LogoFontMixin {
	@Shadow private float x, y, red, green, blue, alpha;
	@Unique private boolean epic$shadow;

	@Inject(method = "draw(Ljava/lang/String;Z)V", at = @At("HEAD"))
	private void epic$pass(String s, boolean shadow, CallbackInfo ci) { epic$shadow = shadow; }

	@Inject(method = "drawLayer(CZ)F", at = @At("HEAD"), cancellable = true)
	private void epic$draw(char c, boolean italic, CallbackInfoReturnable<Float> ci) {
		if (Logo.isColor(c)) {
			Logo.color(c, epic$shadow, alpha);
			ci.setReturnValue(0f);
			return;
		}
		if (c != EpicLogo.SIGN) return;
		if (!epic$shadow) {
			Letters.flush();
			Logo.draw(x, y, alpha, red, green, blue);
			Letters.forget();
		}
		ci.setReturnValue((float) EpicLogo.ADVANCE);
	}

	@Inject(method = "getCharWidth", at = @At("HEAD"), cancellable = true)
	private void epic$width(char c, CallbackInfoReturnable<Integer> ci) {
		if (c == EpicLogo.SIGN) ci.setReturnValue(EpicLogo.ADVANCE);
		else if (Logo.isColor(c)) ci.setReturnValue(0);
	}
}
