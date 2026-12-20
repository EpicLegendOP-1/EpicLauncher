package com.epicstudios.epiclauncher.lite.mc;

import com.mojang.blaze3d.systems.RenderSystem;

/** GL state helpers for 1.15 (RenderSystem). */
final class Gl {
	private Gl() {}
	static void blend() { RenderSystem.enableBlend(); RenderSystem.defaultBlendFunc(); }
	static void white() { RenderSystem.color4f(1f, 1f, 1f, 1f); }
	static void push(float x, float y, float s) { RenderSystem.pushMatrix(); RenderSystem.translatef(x, y, 0f); RenderSystem.scalef(s, s, 1f); }
	static int w() { return net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScaledWidth(); }
	static int h() { return net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScaledHeight(); }
	static void pop() { RenderSystem.popMatrix(); }
}
