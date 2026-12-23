package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.mods.MotionBlur;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import java.nio.IntBuffer;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

/** Draws the Motion Blur mod, right after the world and before the HUD. */
public final class Blur {
	private static int texture, width, height;

	private Blur() {}

	public static void draw() {
		MotionBlur m = Modules.MOTION_BLUR;
		if (!m.wanted()) {
			if (texture != 0) RenderSystem.deleteTexture(texture);
			texture = 0;
			return;
		}
		RenderTarget target = RewindPlatform.target();
		int w = target.width, h = target.height, steps = m.frame(w, h);
		if (steps > 0 && texture != 0) {
			RenderSystem.backupProjectionMatrix();
			RenderSystem.setProjectionMatrix(new Matrix4f(), VertexSorting.ORTHOGRAPHIC_Z);
			RenderSystem.getModelViewStack().pushMatrix().identity();
			RenderSystem.applyModelViewMatrix();
			RenderSystem.disableDepthTest();
			RenderSystem.depthMask(false);
			RenderSystem.disableCull();
			RenderSystem.enableBlend();
			// the window's own alpha stays
			RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE);
			RenderSystem.setShader(GameRenderer::getPositionTexShader);
			RenderSystem.setShaderTexture(0, texture);
			RenderSystem.setShaderColor(1, 1, 1, steps / (float) MotionBlur.STEPS);
			BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
			b.addVertex(-1, -1, 0).setUv(0, 0);
			b.addVertex(1, -1, 0).setUv(1, 0);
			b.addVertex(1, 1, 0).setUv(1, 1);
			b.addVertex(-1, 1, 0).setUv(0, 1);
			BufferUploader.drawWithShader(b.buildOrThrow());
			RenderSystem.setShaderColor(1, 1, 1, 1);
			RenderSystem.defaultBlendFunc();
			RenderSystem.disableBlend();
			RenderSystem.enableCull();
			RenderSystem.depthMask(true);
			RenderSystem.enableDepthTest();
			RenderSystem.getModelViewStack().popMatrix();
			RenderSystem.applyModelViewMatrix();
			RenderSystem.restoreProjectionMatrix();
		}
		if (!m.keep()) return;
		if (texture == 0) {
			texture = GL11.glGenTextures();
			width = 0;
		}
		RenderSystem.activeTexture(33984);
		RenderSystem.bindTexture(texture);
		if (w != width || h != height) {
			width = w;
			height = h;
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
			GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, w, h, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (IntBuffer) null);
		}
		GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, w, h);
	}
}
