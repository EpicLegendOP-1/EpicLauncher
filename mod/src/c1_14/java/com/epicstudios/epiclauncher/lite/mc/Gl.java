package com.epicstudios.epiclauncher.lite.mc;

import com.mojang.blaze3d.platform.GlStateManager;

/** GL state helpers for 1.14 (GlStateManager). */
final class Gl {
	private Gl() {}
	static void blend() { GlStateManager.enableBlend(); GlStateManager.blendFuncSeparate(770, 771, 1, 0); }
	static void white() { GlStateManager.color4f(1f, 1f, 1f, 1f); }
	static void push(float x, float y, float s) { GlStateManager.pushMatrix(); GlStateManager.translatef(x, y, 0f); GlStateManager.scalef(s, s, 1f); }
	static int w() { return net.minecraft.client.Minecraft.getInstance().window.getGuiScaledWidth(); }
	static int h() { return net.minecraft.client.Minecraft.getInstance().window.getGuiScaledHeight(); }
	static void pop() { GlStateManager.popMatrix(); }
}
