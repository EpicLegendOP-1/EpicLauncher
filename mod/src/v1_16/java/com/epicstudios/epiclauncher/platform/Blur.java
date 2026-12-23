package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.mods.MotionBlur;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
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
		RenderTarget target = Minecraft.getInstance().getMainRenderTarget();
		int w = target.width, h = target.height, steps = m.frame(w, h);
		if (steps > 0 && texture != 0) {
			RenderSystem.matrixMode(GL11.GL_PROJECTION);
			RenderSystem.pushMatrix();
			RenderSystem.loadIdentity();
			RenderSystem.matrixMode(GL11.GL_MODELVIEW);
			RenderSystem.pushMatrix();
			RenderSystem.loadIdentity();
			RenderSystem.disableDepthTest();
			RenderSystem.depthMask(false);
			RenderSystem.disableLighting();
			RenderSystem.disableFog();
			RenderSystem.disableAlphaTest();
			RenderSystem.disableCull();
			RenderSystem.enableTexture();
			RenderSystem.enableBlend();
			RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE); // the window's own alpha stays
			RenderSystem.bindTexture(texture);
			RenderSystem.color4f(1, 1, 1, steps / (float) MotionBlur.STEPS);
			GL11.glBegin(GL11.GL_QUADS);
			corner(0, 0);
			corner(1, 0);
			corner(1, 1);
			corner(0, 1);
			GL11.glEnd();
			RenderSystem.color4f(1, 1, 1, 1);
			RenderSystem.defaultBlendFunc();
			RenderSystem.disableBlend();
			RenderSystem.enableCull();
			RenderSystem.enableAlphaTest();
			RenderSystem.depthMask(true);
			RenderSystem.enableDepthTest();
			RenderSystem.matrixMode(GL11.GL_PROJECTION);
			RenderSystem.popMatrix();
			RenderSystem.matrixMode(GL11.GL_MODELVIEW);
			RenderSystem.popMatrix();
		}
		if (!m.keep()) return;
		if (texture == 0) {
			texture = GL11.glGenTextures();
			width = 0;
		}
		RenderSystem.bindTexture(texture);
		if (w != width || h != height) {
			width = w;
			height = h;
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
			GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, w, h, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
		}
		GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, w, h);
	}

	private static void corner(int x, int y) {
		GL11.glTexCoord2f(x, y);
		GL11.glVertex2f(x * 2 - 1, y * 2 - 1);
	}
}
