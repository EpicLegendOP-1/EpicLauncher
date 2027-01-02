package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.legacy.LegacyReplay;
import com.epicstudios.epiclauncher.legacy.PetPainter;
import net.minecraft.client.render.CameraView;
import net.minecraft.entity.LivingEntity;
import net.minecraft.client.render.WorldRenderer;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Block outline colour and width, and the pets. */
@Mixin(WorldRenderer.class)
public class WorldRendererMixin {
	/** The free camera of a replay aims at nothing. */
	@Inject(method = "drawBlockOutline", at = @At("HEAD"), cancellable = true)
	private void epic$noOutline(CallbackInfo ci) {
		if (LegacyReplay.freeCamera() != null) ci.cancel();
	}

	@Redirect(method = "drawBlockOutline", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glColor4f(FFFF)V", remap = false))
	private void epic$colour(float r, float g, float b, float a) {
		if (Modules.OUTLINE.enabled()) {
			int c = Modules.OUTLINE.colour.get();
			GL11.glColor4f((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, (c >>> 24) / 255f);
		} else GL11.glColor4f(r, g, b, a);
	}

	@Redirect(method = "drawBlockOutline", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glLineWidth(F)V", remap = false))
	private void epic$width(float w) {
		GL11.glLineWidth(Modules.OUTLINE.enabled() ? Modules.OUTLINE.width.f() : w);
	}

	@Inject(method = "method_6887", at = @At(value = "INVOKE_STRING", target = "Lnet/minecraft/util/profiler/Profiler;swap(Ljava/lang/String;)V", args = "ldc=blockentities"))
	private void epic$pets(LivingEntity camera, CameraView view, float t, CallbackInfo ci) { PetPainter.draw(camera, t); }
}
