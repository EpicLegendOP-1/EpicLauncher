package com.epicstudios.epiclauncher.lite.mc;

import com.epicstudios.epiclauncher.lite.Draw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiComponent;

/** Draw for Minecraft 1.14 - 1.15 (no PoseStack in GUI code yet). */
public final class DrawImpl implements Draw {
	private final Minecraft mc = Minecraft.getInstance();

	public DrawImpl() {}

	@Override public void fill(int x0, int y0, int x1, int y1, int argb) { GuiComponent.fill(x0, y0, x1, y1, argb); }

	@Override public void text(String s, int x, int y, int argb, boolean shadow) {
		Gl.blend();
		if (shadow) mc.font.drawShadow(s, x, y, argb);
		else mc.font.draw(s, x, y, argb);
	}

	@Override public int textWidth(String s) { return mc.font.width(s); }

	@Override public void logo(int x, int y, int w, int h) {
		Textures.ensure();
		Gl.blend();
		Gl.white();
		mc.getTextureManager().bind(Textures.LOGO);
		GuiComponent.blit(x, y, 0f, 0f, w, h, w, h);
	}

	@Override public void push(float x, float y, float scale) { Gl.push(x, y, scale); }

	@Override public void pop() { Gl.pop(); }

	@Override public int width() { return Gl.w(); }

	@Override public int height() { return Gl.h(); }
}
