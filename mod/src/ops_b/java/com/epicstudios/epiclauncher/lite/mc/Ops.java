package com.epicstudios.epiclauncher.lite.mc;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/** GuiGraphics calls that changed shape: 1.21.2 - 1.21.5. */
final class Ops {
	/** Screens draw their own background in render() (before 1.21.6). */
	static final boolean MANUAL_BACKGROUND = true;
	private Ops() {}
	static void blit(GuiGraphics g, ResourceLocation id, int x, int y, int w, int h) { g.blit(RenderType::guiTextured, id, x, y, 0f, 0f, w, h, w, h); }
	static void push(GuiGraphics g, float x, float y, float s) { g.pose().pushPose(); g.pose().translate(x, y, 0); g.pose().scale(s, s, 1f); }
	static void pop(GuiGraphics g) { g.pose().popPose(); }
}
