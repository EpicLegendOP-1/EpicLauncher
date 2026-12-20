package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.Gfx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/** Gfx for Minecraft 26.2 - 26.3 (GuiGraphicsExtractor). */
public final class GfxImpl implements Gfx {
	private final GuiGraphicsExtractor g;
	private final Font font = Minecraft.getInstance().font;

	public GfxImpl(GuiGraphicsExtractor g) {
		this.g = g;
	}

	@Override public void fill(int x0, int y0, int x1, int y1, int argb) { g.fill(x0, y0, x1, y1, argb); }

	@Override public void gradient(int x0, int y0, int x1, int y1, int top, int bottom) { g.fillGradient(x0, y0, x1, y1, top, bottom); }

	@Override public void text(String s, int x, int y, int argb, boolean shadow) { g.text(font, s, x, y, argb, shadow); }

	@Override public int textWidth(String s) { return font.width(s); }

	@Override public void image(String path, int x, int y, int w, int h) {
		g.blit(Identifier.fromNamespaceAndPath("epiclauncher", path), x, y, x + w, y + h, 0f, 1f, 0f, 1f);
	}

	@Override public void push(float x, float y, float scale) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale, scale);
	}

	@Override public void pop() { g.pose().popMatrix(); }

	@Override public int width() { return g.guiWidth(); }

	@Override public int height() { return g.guiHeight(); }
}
