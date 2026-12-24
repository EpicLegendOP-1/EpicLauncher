package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.mixin.upscale.MainTargetAccessor;
import com.epicstudios.epiclauncher.client.mods.FpsUpscaler;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;

/** Draws the world of the FPS Upscaler mod into a smaller picture and enlarges it before the hand and the HUD are drawn. */
public final class Upscale {
	/** One for each sharpness, by the shader that can have it. */
	private static final Map<String, RenderPipeline[]> PIPELINES = new HashMap<>();
	/** The game's own picture while the small one stands in for it, else null. */
	private static RenderTarget full;
	private static RenderTarget small;
	/** FSR 1 works in two steps: enlarge into this one, then sharpen. */
	private static RenderTarget between;
	/** How much sharper block textures are picked, as wanted now and while their sampler is created. */
	private static float bias, creating;
	/** Whether this frame is drawn smaller, and whether by the Epic Flow method. */
	private static boolean wanted, flowing;
	private static final Flow FLOW = new Flow();
	private static final RenderPassLayout FLOW_LAYOUT = RenderPassLayout.simple("Epic Client flow", GpuFormat.RGBA16_FLOAT);
	/** The frames before this one added up, and room for the next sum. */
	private static RenderTarget sum, next;
	private static GpuBuffer flowData;
	private static RenderPipeline flowPipeline;

	private Upscale() {}

	/** Before the level is drawn: decides about this frame. Epic Flow also needs its projection a little different. */
	public static Matrix4f project(Matrix4f projection) {
		FpsUpscaler m = Modules.UPSCALER;
		GameRenderer game = Minecraft.getInstance().gameRenderer;
		RenderTarget target = game.mainRenderTarget();
		wanted = flowing = false;
		// effects like the creeper view read the depth of the world later, at full resolution
		if (!m.wanted() || !Minecraft.getInstance().gameRenderer.getAppliedPostEffects().isEmpty()) {
			bias(0);
			free();
			return projection;
		}
		wanted = m.helps(target.width, target.height);
		if (!wanted) { // the small picture stays, for the next check
			bias(0);
			FLOW.forget();
			return projection;
		}
		flowing = m.method() == FpsUpscaler.FLOW;
		if (flowing) return FLOW.project(projection, game.gameRenderState().levelRenderState.cameraRenderState, m.size(target.width), m.size(target.height), target.height);
		FLOW.forget();
		return projection;
	}

	public static void begin() {
		if (!wanted) return;
		wanted = false;
		FpsUpscaler m = Modules.UPSCALER;
		m.safely(() -> {
			GameRenderer game = Minecraft.getInstance().gameRenderer;
			RenderTarget target = game.mainRenderTarget();
			int w = m.size(target.width), h = m.size(target.height);
			if (small == null) small = new TextureTarget("Epic Client small world", w, h, GpuFormat.RGBA8_UNORM, GpuFormat.D32_FLOAT);
			else if (small.width != w || small.height != h) small.resize(w, h);
			((MainTargetAccessor) game).epic$target(small);
			full = target;
			bias(m.textureBias());
		});
	}

	public static void end() {
		if (full == null) return;
		RenderTarget target = full;
		full = null;
		((MainTargetAccessor) Minecraft.getInstance().gameRenderer).epic$target(target);
		FpsUpscaler m = Modules.UPSCALER;
		m.safely(() -> {
			if (flowing) {
				freeBetween();
				flow(m, target);
				return;
			}
			freeFlow();
			if (m.method() != FpsUpscaler.FSR1) {
				freeBetween();
				if (m.method() == FpsUpscaler.LEAP) draw("upscale_leap", m.sharp(), small, target);
				else draw("upscale_simple", 0, small, target);
				return;
			}
			if (between == null) between = new TextureTarget("Epic Client enlarged world", target.width, target.height, GpuFormat.RGBA8_UNORM, null);
			else if (between.width != target.width || between.height != target.height) between.resize(target.width, target.height);
			draw("fsr1_easu", 0, small, between);
			draw("fsr1_rcas", m.sharp(), between, target);
		});
	}

	private static void draw(String shader, int steps, RenderTarget from, RenderTarget to) {
		try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Epic Client FPS Upscaler", RenderPassLayouts.COLOR_ONLY, to.getColorTextureView(), Optional.empty())) {
			pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline(shader, steps), pass.activeSubpass()));
			pass.setUniform("InSampler", from.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
			pass.draw(3, 1, 0, 0);
		}
	}

	private static void flow(FpsUpscaler m, RenderTarget target) {
		if (sum == null || sum.width != target.width || sum.height != target.height) {
			freeFlow();
			sum = new TextureTarget("Epic Client earlier frames", target.width, target.height, GpuFormat.RGBA16_FLOAT, null);
			next = new TextureTarget("Epic Client newer frames", target.width, target.height, GpuFormat.RGBA16_FLOAT, null);
			FLOW.forget();
		}
		if (flowData == null) flowData = RenderSystem.getDevice().createBuffer(() -> "Epic Client flow", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, Flow.SIZE);
		try (MemoryStack stack = MemoryStack.stackPush()) {
			RenderSystem.getDevice().createCommandEncoder().writeToBuffer(flowData.slice(), FLOW.block(stack, m.steady(), RenderSystem.getDevice().getDeviceInfo().isZZeroToOne()));
		}
		try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Epic Client FPS Upscaler", FLOW_LAYOUT, next.getColorTextureView(), Optional.empty())) {
			pass.setPipeline(RenderSystem.getCompiledPipeline(flowPipeline(), pass.activeSubpass()));
			pass.setUniform("InSampler", small.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
			pass.setUniform("InDepth", small.getDepthTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
			pass.setUniform("History", sum.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
			pass.setUniform("Flow", flowData);
			pass.draw(3, 1, 0, 0);
		}
		RenderTarget old = sum;
		sum = next;
		next = old;
		if (m.sharp() == 0) draw("upscale_simple", 0, sum, target);
		else draw("fsr1_rcas", m.sharp(), sum, target);
	}

	public static int fullWidth(int w) {
		return full == null ? w : full.width;
	}

	public static int fullHeight(int h) {
		return full == null ? h : full.height;
	}

	/** The game makes a new sampler for blocks with the next frame. */
	private static void bias(float b) {
		if (b == bias) return;
		bias = b;
		Minecraft.getInstance().levelExtractor.resetSampler();
	}

	public static void blockSampler(boolean on) {
		creating = on ? bias : 0;
	}

	public static float textureBias() {
		return creating;
	}

	private static void freeBetween() {
		if (between == null) return;
		between.destroyBuffers();
		between = null;
	}

	private static void freeFlow() {
		if (sum == null) return;
		sum.destroyBuffers();
		next.destroyBuffers();
		sum = next = null;
		FLOW.forget();
	}

	private static void free() {
		freeBetween();
		freeFlow();
		if (small == null) return;
		small.destroyBuffers();
		small = null;
	}

	private static RenderPipeline flowPipeline() {
		if (flowPipeline == null) flowPipeline = RenderPipeline.builder()
			.withLocation(Identifier.fromNamespaceAndPath("epiclauncher", "pipeline/upscale_flow"))
			.withVertexShader("core/screentriangle")
			.withFragmentShader(Identifier.fromNamespaceAndPath("epiclauncher", "core/upscale_flow"))
			.withShaderDefine("LOCATIONS")
			.withBindGroupLayout(BindGroupLayout.builder().withUniform("InSampler", UniformType.COMBINED_IMAGE_SAMPLER).withUniform("InDepth", UniformType.COMBINED_IMAGE_SAMPLER).withUniform("History", UniformType.COMBINED_IMAGE_SAMPLER).withUniform("Flow", UniformType.UNIFORM_BUFFER).build())
			.withColorTargetState(ColorTargetState.DEFAULT)
			.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
			.build();
		return flowPipeline;
	}

	private static RenderPipeline pipeline(String shader, int steps) {
		RenderPipeline[] made = PIPELINES.computeIfAbsent(shader, s -> new RenderPipeline[FpsUpscaler.STEPS + 1]);
		if (made[steps] == null) made[steps] = RenderPipeline.builder()
			.withLocation(Identifier.fromNamespaceAndPath("epiclauncher", "pipeline/" + shader + "_" + steps))
			.withVertexShader("core/screentriangle")
			.withFragmentShader(Identifier.fromNamespaceAndPath("epiclauncher", "core/" + shader))
			.withShaderDefine("SHARPNESS", steps / (float) FpsUpscaler.STEPS)
			.withShaderDefine("LOCATIONS")
			.withBindGroupLayout(BindGroupLayouts.IN_SAMPLER)
			.withColorTargetState(ColorTargetState.DEFAULT)
			.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
			.build();
		return made[steps];
	}
}
