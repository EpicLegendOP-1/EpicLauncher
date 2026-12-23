package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.platform.LogoText;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Epic Logo: the font with the logo. */
@Mixin(Font.class)
public class LogoFontMixin {
	@Inject(method = "getFontSet", at = @At("HEAD"), cancellable = true)
	private void epic$font(ResourceLocation id, CallbackInfoReturnable<FontSet> ci) {
		if (LogoText.FONT.equals(id)) ci.setReturnValue(LogoText.font());
	}
}
