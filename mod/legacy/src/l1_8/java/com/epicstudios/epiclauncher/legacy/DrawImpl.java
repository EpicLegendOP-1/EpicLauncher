package com.epicstudios.epiclauncher.legacy;

import com.epicstudios.epiclauncher.lite.Draw;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawableHelper;

/** Draw for Minecraft 1.8.9 (yarn names). */
public final class DrawImpl implements Draw {
	private final MinecraftClient mc = MinecraftClient.getInstance();
	private final int w, h;

	public DrawImpl(int w, int h) { this.w = w; this.h = h; }

	@Override public void fill(int x0, int y0, int x1, int y1, int argb) { DrawableHelper.fill(x0, y0, x1, y1, argb); }

	@Override public void text(String s, int x, int y, int argb, boolean shadow) {
		GlStateManager.enableBlend();
		mc.textRenderer.draw(s, (float) x, (float) y, argb, shadow);
	}

	@Override public int textWidth(String s) { return mc.textRenderer.getStringWidth(s); }

	@Override public void logo(int x, int y, int lw, int lh) {
		GlStateManager.enableBlend();
		GlStateManager.blendFuncSeparate(770, 771, 1, 0);
		GlStateManager.color(1f, 1f, 1f, 1f);
		Textures.ensure();
		mc.getTextureManager().bindTexture(Textures.LOGO);
		DrawableHelper.drawTexture(x, y, 0f, 0f, lw, lh, (float) lw, (float) lh);
	}

	@Override public void push(float x, float y, float scale) {
		GlStateManager.pushMatrix();
		GlStateManager.translate(x, y, 0f);
		GlStateManager.scale(scale, scale, 1f);
	}

	@Override public void pop() { GlStateManager.popMatrix(); }

	@Override public int width() { return w; }

	@Override public int height() { return h; }
}
