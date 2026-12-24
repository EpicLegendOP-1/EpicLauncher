package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.mods.MotionBlur;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.Optional;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.resources.Identifier;

/** Draws the Motion Blur mod, right after the world and before the HUD. */
public final class Blur {
	private static final RenderPipeline[] PIPELINES = new RenderPipeline[MotionBlur.STEPS + 1];
	private static GpuTexture kept;
	private static GpuTextureView view;

	/** Where the HUD starts to be drawn. Older versions have renamed code, so a mixin needs the parameters too. */
	public static final String HUD = "Lnet/minecraft/client/gui/render/GuiRenderer;render()V";

	private Blur() {}

	public static void draw() {
		MotionBlur m = Modules.MOTION_BLUR;
		if (!m.wanted()) {
			free();
			return;
		}
		RenderTarget target = RewindPlatform.target();
		int w = target.width, h = target.height, steps = m.frame(w, h);
		if (steps > 0 && kept != null) {
			try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Epic Client motion blur", RenderPassLayouts.COLOR_ONLY, target.getColorTextureView(), Optional.empty())) {
				pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline(steps), pass.activeSubpass()));
				pass.setUniform("InSampler", view, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
				pass.draw(3, 1, 0, 0);
			}
		}
		if (!m.keep()) return;
		if (kept == null || kept.getWidth(0) != w || kept.getHeight(0) != h) {
			free();
			kept = RenderSystem.getDevice().createTexture("Epic Client motion blur", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA8_UNORM, w, h, 1, 1);
			view = RenderSystem.getDevice().createTextureView(kept);
		}
		RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(target.getColorTexture(), kept, 0, 0, 0, 0, 0, w, h);
	}

	private static void free() {
		if (kept == null) return;
		view.close();
		kept.close();
		kept = null;
	}

	private static RenderPipeline pipeline(int steps) {
		if (PIPELINES[steps] == null) PIPELINES[steps] = RenderPipeline.builder()
			.withLocation(Identifier.fromNamespaceAndPath("epiclauncher", "pipeline/blur_" + steps))
			.withVertexShader("core/screentriangle")
			.withFragmentShader(Identifier.fromNamespaceAndPath("epiclauncher", "core/blur"))
			.withShaderDefine("ALPHA", steps / (float) MotionBlur.STEPS)
			.withBindGroupLayout(BindGroupLayouts.IN_SAMPLER)
			.withColorTargetState(new ColorTargetState(Optional.of(BlendFunction.ENTITY_OUTLINE_BLIT), ColorTargetState.WRITE_COLOR))
			.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
			.build();
		return PIPELINES[steps];
	}
}
