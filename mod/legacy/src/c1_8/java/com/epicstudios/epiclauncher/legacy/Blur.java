package com.epicstudios.epiclauncher.legacy;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.mods.MotionBlur;
import com.mojang.blaze3d.platform.GlStateManager;
import java.nio.ByteBuffer;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

/** Draws the Motion Blur mod, right after the world and before the HUD. */
public final class Blur {
	private static int texture, width, height;

	private Blur() {}

	public static void draw() {
		MotionBlur m = Modules.MOTION_BLUR;
		if (!m.wanted()) {
			if (texture != 0) GlStateManager.deleteTexture(texture);
			texture = 0;
			return;
		}
		MinecraftClient mc = MinecraftClient.getInstance();
		int w = mc.width, h = mc.height, steps = m.frame(w, h);
		if (steps > 0 && texture != 0) {
			GlStateManager.matrixMode(GL11.GL_PROJECTION);
			GlStateManager.pushMatrix();
			GlStateManager.loadIdentity();
			GlStateManager.matrixMode(GL11.GL_MODELVIEW);
			GlStateManager.pushMatrix();
			GlStateManager.loadIdentity();
			GlStateManager.disableDepthTest();
			GlStateManager.depthMask(false);
			GlStateManager.disableLighting();
			GlStateManager.disableFog();
			GlStateManager.disableAlphaTest();
			GlStateManager.disableCull();
			GlStateManager.enableTexture();
			GlStateManager.enableBlend();
			GlStateManager.blendFuncSeparate(770, 771, 0, 1); // the window's own alpha stays
			GlStateManager.bindTexture(texture);
			GlStateManager.color(1, 1, 1, steps / (float) MotionBlur.STEPS);
			GL11.glBegin(GL11.GL_QUADS);
			corner(0, 0);
			corner(1, 0);
			corner(1, 1);
			corner(0, 1);
			GL11.glEnd();
			GlStateManager.color(1, 1, 1, 1);
			GlStateManager.blendFuncSeparate(770, 771, 1, 0);
			GlStateManager.disableBlend();
			GlStateManager.enableCull();
			GlStateManager.enableAlphaTest();
			GlStateManager.depthMask(true);
			GlStateManager.enableDepthTest();
			GlStateManager.matrixMode(GL11.GL_PROJECTION);
			GlStateManager.popMatrix();
			GlStateManager.matrixMode(GL11.GL_MODELVIEW);
			GlStateManager.popMatrix();
		}
		if (!m.keep()) return;
		if (texture == 0) {
			texture = GL11.glGenTextures();
			width = 0;
		}
		GlStateManager.bindTexture(texture);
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
