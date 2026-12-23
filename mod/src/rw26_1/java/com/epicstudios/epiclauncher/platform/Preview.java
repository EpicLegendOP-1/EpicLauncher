package com.epicstudios.epiclauncher.platform;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** The small picture of the video that plays while it is exported. */
final class Preview {
	private static final Identifier ID = Identifier.fromNamespaceAndPath("epiclauncher", "rewind_preview");
	private static DynamicTexture texture;

	private Preview() {}

	static void upload(int[] argb, int w, int h) {
		if (texture == null || texture.getPixels().getWidth() != w || texture.getPixels().getHeight() != h) {
			texture = new DynamicTexture(() -> "Epic Rewind preview", w, h, false);
			Minecraft.getInstance().getTextureManager().register(ID, texture);
		}
		NativeImage image = texture.getPixels();
		for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) image.setPixel(x, y, argb[y * w + x]);
		texture.upload();
	}

	static void draw(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		if (texture != null) g.blit(ID, x, y, x + w, y + h, 0f, 1f, 0f, 1f);
	}
}
