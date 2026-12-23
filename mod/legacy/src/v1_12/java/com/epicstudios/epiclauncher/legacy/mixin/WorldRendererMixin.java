package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.util.math.Box;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Block outline colour and width. */
@Mixin(WorldRenderer.class)
public class WorldRendererMixin {
	@Redirect(method = "drawBlockOutline", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/WorldRenderer;drawBox(Lnet/minecraft/util/math/Box;FFFF)V"))
	private void epic$colour(Box box, float r, float g, float b, float a) {
		if (Modules.OUTLINE.enabled()) {
			int c = Modules.OUTLINE.colour.get();
			WorldRenderer.drawBox(box, (c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, (c >>> 24) / 255f);
		} else WorldRenderer.drawBox(box, r, g, b, a);
	}

	@ModifyArg(method = "drawBlockOutline", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/GlStateManager;method_12304(F)V"))
	private float epic$width(float w) { return Modules.OUTLINE.enabled() ? Modules.OUTLINE.width.f() : w; }
}
