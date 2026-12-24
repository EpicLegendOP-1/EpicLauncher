package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.Regions;
import com.epicstudios.epiclauncher.legacy.Speed;
import com.mojang.blaze3d.platform.GLX;
import com.mojang.blaze3d.platform.GlStateManager;
import java.util.List;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.world.AbstractChunkRenderManager;
import net.minecraft.client.render.world.VboChunkRenderManager;
import net.minecraft.client.world.BuiltChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VboChunkRenderManager.class)
public abstract class ChunkDrawMixin extends AbstractChunkRenderManager {
	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void epic$together(RenderLayer layer, CallbackInfo ci) {
		if (!Speed.regions || !field_10667) return;
		List<BuiltChunk> chunks = helpers;
		if (Regions.again) chunks.clear();
		boolean ordered = layer == RenderLayer.TRANSLUCENT;
		for (int i = 0, n = chunks.size(); i < n; i++) Regions.add((Regions.Owner) chunks.get(i).method_10165(layer.ordinal()), ordered);
		if (ordered) Regions.flush();
		else Regions.keep(layer.ordinal());
		GLX.gl15BindBuffer(GLX.arrayBuffer, 0);
		GlStateManager.clearColor();
		chunks.clear();
		ci.cancel();
	}
}
