package com.epicstudios.epiclauncher.lite.mc;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.ResourceLocation;

/** GuiGraphics calls that changed shape: 1.21.6 - 1.21.10 (2D pose matrix, render pipelines). */
final class Ops {
	/** 1.21.6+ draws the screen background (with its once-per-frame blur) before render(). */
	static final boolean MANUAL_BACKGROUND = false;
	private Ops() {}
	static void blit(GuiGraphics g, ResourceLocation id, int x, int y, int w, int h) { g.blit(RenderPipelines.GUI_TEXTURED, id, x, y, 0f, 0f, w, h, w, h); }
	static void push(GuiGraphics g, float x, float y, float s) { g.pose().pushMatrix(); g.pose().translate(x, y); g.pose().scale(s, s); }
	static void pop(GuiGraphics g) { g.pose().popMatrix(); }
}
