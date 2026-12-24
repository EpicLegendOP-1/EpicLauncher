package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.client.mods.EnchantGlint;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;

/** Paints the glint pictures on the graphics card in the color of the Enchantment Glint mod. */
final class Glint {
	private static final ResourceLocation[] IDS = {ResourceLocation.withDefaultNamespace("textures/misc/enchanted_glint_entity.png"), ResourceLocation.withDefaultNamespace("textures/misc/enchanted_glint_item.png")};
	private static final Object[] seen = new Object[IDS.length];
	private static int last;

	private Glint() {}

	static void update(EnchantGlint m) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.getOverlay() != null) { // the game is loading its pictures again
			last = 0;
			return;
		}
		int key = m.key();
		if (key == 0 && last == 0) return;
		try {
			for (int i = 0; i < IDS.length; i++) {
				AbstractTexture texture = mc.getTextureManager().getTexture(IDS[i]);
				if (texture == null || key == last && texture == seen[i]) continue;
				seen[i] = texture;
				try (InputStream in = mc.getResourceManager().open(IDS[i]); NativeImage image = NativeImage.read(in)) {
					int w = image.getWidth(), h = image.getHeight();
					if (key != 0) for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) image.setPixelRGBA(x, y, swap(m.tint(swap(image.getPixelRGBA(x, y)))));
					texture.bind();
					image.upload(0, 0, 0, 0, 0, w, h, true, false, false, false);
				}
			}
		} catch (IOException | RuntimeException e) {
			System.err.println("[Epic Client] Enchantment Glint: " + e);
		}
		last = key;
	}

	/** This version keeps red and blue the other way round. */
	private static int swap(int c) { return c & 0xFF00FF00 | c >>> 16 & 0xFF | (c & 0xFF) << 16; }
}
