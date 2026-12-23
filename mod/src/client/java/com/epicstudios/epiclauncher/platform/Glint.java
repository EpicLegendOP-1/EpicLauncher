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
				seen[i] = texture;
				try (InputStream in = mc.getResourceManager().open(IDS[i]); NativeImage image = NativeImage.read(in)) {
					if (image.getWidth() != texture.getWidth(0) || image.getHeight() != texture.getHeight(0)) continue;
					if (key != 0) for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) image.setPixel(x, y, m.tint(image.getPixel(x, y)));
					RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, image);
				}
			}
		} catch (IOException | RuntimeException e) {
			System.err.println("[Epic Client] Enchantment Glint: " + e);
		}
		last = key;
	}
}
