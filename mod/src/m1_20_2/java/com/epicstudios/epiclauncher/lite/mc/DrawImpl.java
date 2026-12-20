package com.epicstudios.epiclauncher.lite.mc;

import com.epicstudios.epiclauncher.lite.Draw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Draw for Minecraft 1.20.2 - 1.21.10 (GuiGraphics; see Ops). */
public final class DrawImpl implements Draw {
	private final Minecraft mc = Minecraft.getInstance();
	private final GuiGraphics g;

	public DrawImpl(GuiGraphics g) { this.g = g; }

	@Override public void fill(int x0, int y0, int x1, int y1, int argb) { g.fill(x0, y0, x1, y1, argb); }

	@Override public void text(String s, int x, int y, int argb, boolean shadow) { g.drawString(mc.font, s, x, y, argb, shadow); }

	@Override public int textWidth(String s) { return mc.font.width(s); }

	@Override public void logo(int x, int y, int w, int h) { Ops.blit(g, Textures.LOGO, x, y, w, h); }

	@Override public void push(float x, float y, float scale) { Ops.push(g, x, y, scale); }

	@Override public void pop() { Ops.pop(g); }

	@Override public int width() { return g.guiWidth(); }

	@Override public int height() { return g.guiHeight(); }
}
