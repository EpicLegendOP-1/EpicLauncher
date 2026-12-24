package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.client.mods.EnchantGlint;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.GpuTexture;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryUtil;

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
				var texture = mc.getTextureManager().getTexture(IDS[i]).textureView().texture();
				if (key == last && texture == seen[i]) continue;
				NativeImage image = plain(mc, i, texture != seen[i]);
				seen[i] = texture;
				if (image.getWidth() == texture.getWidth(0) && image.getHeight() == texture.getHeight(0)) upload(texture, image, key == 0 ? null : m);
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

	private static void upload(GpuTexture texture, NativeImage image, EnchantGlint m) {
		int w = image.getWidth(), h = image.getHeight();
		ByteBuffer b = MemoryUtil.memAlloc(w * h * 4);
		try {
			for (int i = 0; i < w * h; i++) {
				int c = image.getPixel(i % w, i / w);
				if (m != null) c = m.tint(c);
				// 0xAARRGGBB to red, green, blue, alpha in memory
				b.putInt(i * 4, c & 0xFF00FF00 | c >>> 16 & 0xFF | (c & 0xFF) << 16);
			}
			RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, b, 0, 0, 0, 0, w, h);
		} finally {
			MemoryUtil.memFree(b);
		}
	}
}
