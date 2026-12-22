package com.epicstudios.epiclauncher.client.mixin.overlay;

import com.epicstudios.epiclauncher.client.Modules;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Repaints the "got hit" half of the entity overlay texture when the Hit Color changes. */
@Mixin(OverlayTexture.class)
public class OverlayTextureMixin {
	@Shadow
	@Final
	private GpuTextureView textureView;
	@Unique
	private int epic$colour = 0xB2FF0000;

	@Inject(method = "getTextureView", at = @At("HEAD"))
	private void epic$repaint(CallbackInfoReturnable<?> cir) {
		int c = Modules.HIT_COLOR.overlay();
		if (c == epic$colour) return;
		epic$colour = c;
		try (NativeImage px = new NativeImage(16, 16, false)) {
			for (int y = 0; y < 16; y++) {
				for (int x = 0; x < 16; x++) {
					// the lower half is vanilla's white flash (creepers, TNT)
					int white = (int) ((1 - x / 15f * 0.75f) * 255) << 24 | 0xFFFFFF;
					px.setPixel(x, y, y < 8 ? c : white);
				}
			}
			px.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), textureView.texture());
		}
	}
}
