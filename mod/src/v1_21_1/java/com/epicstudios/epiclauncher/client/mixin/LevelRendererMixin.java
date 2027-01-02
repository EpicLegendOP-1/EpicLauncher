package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.LineWidth;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.rewind.Exporter;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.platform.Api;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.LightLayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Block outline colour and width, and the pets (see Pets). */
@Mixin(LevelRenderer.class)
public class LevelRendererMixin {
	@Shadow @Final private RenderBuffers renderBuffers;

	@WrapOperation(method = "renderHitOutline", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;renderShape(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/world/phys/shapes/VoxelShape;DDDFFFF)V"))
	private void epic$outline(PoseStack pose, VertexConsumer out, VoxelShape shape, double x, double y, double z, float r, float g, float b, float a, Operation<Void> draw) {
		if (!Modules.OUTLINE.enabled()) {
			draw.call(pose, out, shape, x, y, z, r, g, b, a);
			return;
		}
		int c = Modules.OUTLINE.colour.get();
		MultiBufferSource.BufferSource lines = renderBuffers.bufferSource();
		lines.endBatch(RenderType.lines());
		draw.call(pose, lines.getBuffer(RenderType.lines()), shape, x, y, z, (c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, (c >>> 24) / 255f);
		// drawn at once, so that only the outline gets the width (see LineWidthMixin)
		LineWidth.now = Modules.OUTLINE.width.f();
		lines.endBatch(RenderType.lines());
		LineWidth.now = 0;
	}

	/** After the entities. */
	@Inject(method = "renderLevel", at = @At(value = "INVOKE_STRING", target = "Lnet/minecraft/util/profiling/ProfilerFiller;popPush(Ljava/lang/String;)V", args = "ldc=blockentities"))
	private void epic$pets(CallbackInfo ci) {
		double[] eye = Game.I.camera();
		Modules.PETS.draw(eye[0], eye[1], eye[2], Api.timer().getGameTimeDeltaPartialTick(true), (texture, v, glow, x, y, z) -> {
			BlockPos at = BlockPos.containing(x, y + 0.4, z);
			int light = Minecraft.getInstance().level.getBrightness(LightLayer.BLOCK, at) << 4 | Minecraft.getInstance().level.getBrightness(LightLayer.SKY, at) << 20;
			RenderType type = RenderType.entityCutoutNoCull((ResourceLocation) texture);
			VertexConsumer c = renderBuffers.bufferSource().getBuffer(type);
			for (int i = 0; i < v.length; i += 8)
				c.addVertex(v[i], v[i + 1], v[i + 2]).setColor(-1).setUv(v[i + 3], v[i + 4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(i < glow ? light : 0xF000F0).setNormal(v[i + 5], v[i + 6], v[i + 7]);
			renderBuffers.bufferSource().endBatch(type);
		});
	}

	/** See Exporter: a video export changes size back and forth for its progress window. */
	@Inject(method = "resize", at = @At("HEAD"), cancellable = true)
	private void epic$keepSize(int width, int height, CallbackInfo ci) {
		if (Exporter.keepsLevelSize()) ci.cancel();
	}
}
