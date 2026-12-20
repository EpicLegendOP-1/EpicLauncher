package com.epicstudios.epiclauncher.lite;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import javax.imageio.ImageIO;

/**
 * Theme art for older versions. Older loaders can't load mod resources, so the mod registers its
 * textures itself, and paints its buttons onto the game's own widgets texture in memory
 * (so no Mojang art ships with the mod).
 */
public final class Art {
	private Art() {}

	public static BufferedImage load(String name) {
		try (InputStream in = Art.class.getResourceAsStream("/epiclauncher/legacy/" + name)) {
			return in == null ? null : ImageIO.read(in);
		} catch (Exception e) {
			return null;
		}
	}

	public static BufferedImage read(InputStream in) {
		try (InputStream i = in) {
			return ImageIO.read(i);
		} catch (Exception e) {
			return null;
		}
	}

	public static byte[] png(BufferedImage img) {
		try {
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			ImageIO.write(img, "png", out);
			return out.toByteArray();
		} catch (Exception e) {
			return null;
		}
	}

	/**
	 * Copy of the vanilla widgets sheet (256x256 at any resolution) with the three button rows
	 * (disabled at v=46, normal at v=66, hovered at v=86; 200x20 each) replaced by the theme's.
	 */
	public static BufferedImage widgets(BufferedImage vanilla) {
		if (vanilla == null) return null;
		int s = Math.max(1, vanilla.getWidth() / 256);
		BufferedImage out = new BufferedImage(vanilla.getWidth(), vanilla.getHeight(), BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.drawImage(vanilla, 0, 0, null);
		String[] names = {"button_disabled.png", "button.png", "button_highlighted.png"};
		int[] v = {46, 66, 86};
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
		g.setComposite(java.awt.AlphaComposite.Src);
		for (int i = 0; i < 3; i++) {
			BufferedImage b = load(names[i]);
			if (b != null) g.drawImage(b, 0, v[i] * s, 200 * s, (v[i] + 20) * s, 0, 0, b.getWidth(), b.getHeight(), null);
		}
		g.dispose();
		return out;
	}
}
