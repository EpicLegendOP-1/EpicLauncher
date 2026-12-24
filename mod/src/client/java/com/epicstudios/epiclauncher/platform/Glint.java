package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.client.mods.EnchantGlint;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/** Paints the glint pictures on the graphics card in the color of the Enchantment Glint mod. */
final class Glint {
	private static final Identifier[] IDS = {Identifier.withDefaultNamespace("textures/misc/enchanted_glint_armor.png"), Identifier.withDefaultNamespace("textures/misc/enchanted_glint_item.png")};
	/** The game makes new textures when it loads its pictures again; then they have to be painted again. */
	private static final Object[] seen = new Object[IDS.length];
	/** The pictures as they come with the game or a resource pack, kept while the color changes all the time (RGB). */
	private static final NativeImage[] plain = new NativeImage[IDS.length];
	private static int last;

	private Glint() {}

	static void update(EnchantGlint m) {
		Minecraft mc = Minecraft.getInstance();
		int key = m.key();
		if (key == 0 && last == 0) return;
		try {
			for (int i = 0; i < IDS.length; i++) {
				var texture = mc.getTextureManager().getTexture(IDS[i]).getTexture();
				if (key == last && texture == seen[i]) continue;
				NativeImage from = plain(mc, i, texture != seen[i]);
				seen[i] = texture;
				int w = from.getWidth(), h = from.getHeight();
				if (w == texture.getWidth(0) && h == texture.getHeight(0)) {
					try (NativeImage image = new NativeImage(w, h, false)) {
						for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) image.setPixel(x, y, key == 0 ? from.getPixel(x, y) : m.tint(from.getPixel(x, y)));
						RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, image);
					}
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
}
