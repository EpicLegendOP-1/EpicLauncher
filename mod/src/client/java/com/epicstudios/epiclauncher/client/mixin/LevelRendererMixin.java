package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.rewind.Exporter;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.platform.Api;
import com.epicstudios.epiclauncher.platform.Capes;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LightLayer;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Block outline colour and width, and the pets (see Pets). */
@Mixin(LevelRenderer.class)
public class LevelRendererMixin {
	@ModifyVariable(method = {"renderHitOutline", "submitHitOutline"}, at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private int epic$colour(int colour) {
		return Modules.OUTLINE.enabled() ? Modules.OUTLINE.colour.get() : colour;
	}

	@ModifyVariable(method = {"renderHitOutline", "submitHitOutline"}, at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float epic$width(float width) {
		return Modules.OUTLINE.enabled() ? Modules.OUTLINE.width.f() : width;
	}

	@Inject(method = "submitEntities", at = @At("TAIL"))
	private void epic$pets(PoseStack pose, @Coerce Object state, SubmitNodeCollector out, CallbackInfo ci) {
		double[] eye = Game.I.camera();
		Modules.PETS.draw(eye[0], eye[1], eye[2], Api.timer().getGameTimeDeltaPartialTick(true), (texture, v, glow, end, x, y, z) -> {
			var level = Minecraft.getInstance().level;
			BlockPos at = BlockPos.containing(x, y + 0.4, z);
			int light = level.getBrightness(LightLayer.BLOCK, at) << 4 | level.getBrightness(LightLayer.SKY, at) << 20;
			out.submitCustomGeometry(pose, RenderTypes.entityCutout(Capes.id(texture)), (p, c) -> {
				for (int i = 0; i < end; i += 8)
					c.addVertex(p, v[i], v[i + 1], v[i + 2]).setColor(-1).setUv(v[i + 3], v[i + 4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(i < glow ? light : 0xF000F0).setNormal(p, v[i + 5], v[i + 6], v[i + 7]);
			});
		});
	}

	/** See Exporter: a video export changes size back and forth for its progress window. */
	@Inject(method = "resize", at = @At("HEAD"), cancellable = true)
	private void epic$keepSize(int width, int height, CallbackInfo ci) {
		if (Exporter.keepsLevelSize()) ci.cancel();
	}
}
