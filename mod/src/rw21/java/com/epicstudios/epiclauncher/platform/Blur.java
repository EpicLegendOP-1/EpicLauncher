package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.mods.MotionBlur;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.OptionalInt;
import net.minecraft.resources.Identifier;

/** Draws the Motion Blur mod, right after the world and before the HUD. */
public final class Blur {
	private static final RenderPipeline[] PIPELINES = new RenderPipeline[MotionBlur.STEPS + 1];
	private static GpuTexture kept;
	private static GpuTextureView view;

	/** Where the HUD starts to be drawn. Older versions have renamed code, so a mixin needs the parameters too. */
	public static final String HUD = "Lnet/minecraft/client/gui/render/GuiRenderer;render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V";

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
			try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Epic Client motion blur", target.getColorTextureView(), OptionalInt.empty())) {
				pass.setPipeline(pipeline(steps));
				pass.bindTexture("InSampler", view, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
				pass.draw(0, 3);
			}
		}
		if (!m.keep()) return;
		if (kept == null || kept.getWidth(0) != w || kept.getHeight(0) != h) {
			free();
			kept = RenderSystem.getDevice().createTexture("Epic Client motion blur", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, TextureFormat.RGBA8, w, h, 1, 1);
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
			.withVertexShader("core/screenquad")
			.withFragmentShader(Identifier.fromNamespaceAndPath("epiclauncher", "core/blur"))
			.withShaderDefine("ALPHA", steps / (float) MotionBlur.STEPS)
			.withSampler("InSampler")
			.withBlend(BlendFunction.ENTITY_OUTLINE_BLIT)
			.withDepthWrite(false)
			.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
			.withColorWrite(true, false)
			.withVertexFormat(DefaultVertexFormat.EMPTY, VertexFormat.Mode.TRIANGLES)
			.build();
		return PIPELINES[steps];
	}
}
