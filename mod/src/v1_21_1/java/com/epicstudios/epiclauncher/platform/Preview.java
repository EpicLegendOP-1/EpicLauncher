package com.epicstudios.epiclauncher.platform;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** The small picture of the video that plays while it is exported. */
final class Preview {
	private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("epiclauncher", "rewind_preview");
	private static DynamicTexture texture;

	private Preview() {}

	static void upload(int[] argb, int w, int h) {
		if (texture == null || texture.getPixels().getWidth() != w || texture.getPixels().getHeight() != h) {
			texture = new DynamicTexture(w, h, false);
			Minecraft.getInstance().getTextureManager().register(ID, texture);
		}
		NativeImage image = texture.getPixels();
		for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
			int c = argb[y * w + x]; // the image wants red and blue the other way round
			image.setPixelRGBA(x, y, c & 0xFF00FF00 | c >> 16 & 255 | (c & 255) << 16);
		}
		texture.upload();
	}

	static void draw(GuiGraphics g, int x, int y, int w, int h) {
		if (texture != null) GfxImpl.blit(g, ID, x, y, w, h, -1);
	}
}
