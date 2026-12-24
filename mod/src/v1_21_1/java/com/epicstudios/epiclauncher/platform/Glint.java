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
	/** The pictures as they come with the game or a resource pack, kept while the color changes all the time (RGB). */
	private static final NativeImage[] plain = new NativeImage[IDS.length];
	private static int last;

	private Glint() {}

	static void update(EnchantGlint m) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.getOverlay() != null) { // the game is loading its pictures again
			last = 0;
			for (int i = 0; i < IDS.length; i++) forget(i);
			return;
		}
		int key = m.key();
		if (key == 0 && last == 0) return;
		try {
			for (int i = 0; i < IDS.length; i++) {
				AbstractTexture texture = mc.getTextureManager().getTexture(IDS[i]);
				if (texture == null || key == last && texture == seen[i]) continue;
				NativeImage from = plain(mc, i, texture != seen[i]);
				seen[i] = texture;
				int w = from.getWidth(), h = from.getHeight();
				try (NativeImage image = new NativeImage(w, h, false)) {
					for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) image.setPixelRGBA(x, y, key == 0 ? from.getPixelRGBA(x, y) : swap(m.tint(swap(from.getPixelRGBA(x, y)))));
					texture.bind();
					image.upload(0, 0, 0, 0, 0, w, h, true, false, false, false);
				}
				if (key == 0) forget(i);
			}
		} catch (IOException | RuntimeException e) {
			System.err.println("[Epic Client] Enchantment Glint: " + e);
		}
		last = key;
	}

	private static NativeImage plain(Minecraft mc, int i, boolean fresh) throws IOException {
		if (plain[i] != null && !fresh) return plain[i];
		forget(i);
		try (InputStream in = mc.getResourceManager().open(IDS[i])) {
			return plain[i] = NativeImage.read(in);
		}
	}

	private static void forget(int i) {
		if (plain[i] != null) plain[i].close();
		plain[i] = null;
	}

	/** This version keeps red and blue the other way round. */
	private static int swap(int c) { return c & 0xFF00FF00 | c >>> 16 & 0xFF | (c & 0xFF) << 16; }
}
