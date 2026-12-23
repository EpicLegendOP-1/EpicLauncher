package com.epicstudios.epiclauncher.client.mixin.overlay;

import com.epicstudios.epiclauncher.client.Modules;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Repaints the "got hit" half of the entity overlay texture when the Hit Color changes. */
@Mixin(OverlayTexture.class)
public class OverlayTextureMixin {
	@Shadow
	@Final
	private DynamicTexture texture;
	@Unique
	private int epic$colour = 0xB2FF0000;

	@Inject(method = "setupOverlayColor", at = @At("HEAD"))
	private void epic$repaint(CallbackInfo ci) {
		int c = Modules.HIT_COLOR.overlay();
		if (c == epic$colour) return;
		epic$colour = c;
		NativeImage px = texture.getPixels();
		if (px == null) return;
		for (int y = 0; y < 8; y++) for (int x = 0; x < 16; x++) px.setPixelRGBA(x, y, c & 0xFF00FF00 | c >> 16 & 255 | (c & 255) << 16);
		texture.upload();
	}
}
