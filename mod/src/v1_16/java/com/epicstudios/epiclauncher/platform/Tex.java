package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.lite.Art;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

/** The client's pictures, read from the mod's own jar, because Minecraft only looks there with Fabric API. */
final class Tex {
	private Tex() {}

	private static final Map<String, DynamicTexture> ALL = new HashMap<>();
	private static DynamicTexture preview;

	/** Binds "textures/..." and returns false when there is no such picture. */
	static boolean bind(String path) {
		if (!ALL.containsKey(path)) ALL.put(path, load(path));
		DynamicTexture t = ALL.get(path);
		if (t != null) t.bind();
		return t != null;
	}

	private static DynamicTexture load(String path) {
		try (InputStream in = Tex.class.getResourceAsStream("/assets/epiclauncher/" + path)) {
			if (in != null) return smooth(new DynamicTexture(NativeImage.read(in)));
			byte[] png = Art.png(Art.load(path.substring(path.lastIndexOf('/') + 1)));
			return png == null ? null : smooth(new DynamicTexture(NativeImage.read(new ByteArrayInputStream(png))));
		} catch (java.io.IOException e) {
			return null;
		}
	}

	private static DynamicTexture smooth(DynamicTexture t) {
		t.setFilter(true, false);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
		return t;
	}

	/** The small picture of the video that plays while it is exported. */
	static void preview(int[] argb, int w, int h) {
		if (preview == null || preview.getPixels().getWidth() != w || preview.getPixels().getHeight() != h) {
			if (preview != null) preview.close();
			preview = smooth(new DynamicTexture(w, h, false));
		}
		NativeImage image = preview.getPixels();
		for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
			int c = argb[y * w + x]; // the image wants red and blue the other way round
			image.setPixelRGBA(x, y, c & 0xFF00FF00 | c >> 16 & 255 | (c & 255) << 16);
		}
		preview.upload();
		smooth(preview);
	}

	static boolean bindPreview() {
		if (preview != null) preview.bind();
		return preview != null;
	}
}
