package com.epicstudios.epiclauncher.lite.mc;

import com.epicstudios.epiclauncher.lite.Draw;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiComponent;

/** Draw for Minecraft 1.17 - 1.19 (PoseStack + GuiComponent). */
public final class DrawImpl implements Draw {
	private final Minecraft mc = Minecraft.getInstance();
	private final PoseStack pose;

	public DrawImpl(PoseStack pose) { this.pose = pose; }

	@Override public void fill(int x0, int y0, int x1, int y1, int argb) { GuiComponent.fill(pose, x0, y0, x1, y1, argb); }

	@Override public void text(String s, int x, int y, int argb, boolean shadow) {
		RenderSystem.enableBlend();
		if (shadow) mc.font.drawShadow(pose, s, x, y, argb);
		else mc.font.draw(pose, s, x, y, argb);
	}

	@Override public int textWidth(String s) { return mc.font.width(s); }

	@Override public void logo(int x, int y, int w, int h) {
		Textures.ensure();
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
		RenderSystem.setShaderTexture(0, Textures.LOGO);
		GuiComponent.blit(pose, x, y, 0f, 0f, w, h, w, h);
	}

	@Override public void push(float x, float y, float scale) {
		pose.pushPose();
		pose.translate(x, y, 0);
		pose.scale(scale, scale, 1f);
	}

	@Override public void pop() { pose.popPose(); }

	@Override public int width() { return mc.getWindow().getGuiScaledWidth(); }

	@Override public int height() { return mc.getWindow().getGuiScaledHeight(); }
}
