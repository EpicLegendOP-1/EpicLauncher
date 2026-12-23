package com.epicstudios.epiclauncher.legacy;

import com.epicstudios.epiclauncher.lite.Art;
import com.mojang.blaze3d.platform.GlStateManager;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.texture.NativeImageBackedTexture;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

/** The client's pictures, read from the mod's own jar (1.8.9 has no resources from mods). */
final class Tex {
	private static final Map<String, NativeImageBackedTexture> ALL = new HashMap<String, NativeImageBackedTexture>();

	private Tex() {}

	/** Binds "textures/..." and returns false when there is no such picture. */
	static boolean bind(String path) {
		NativeImageBackedTexture t = ALL.get(path);
		if (t == null && !ALL.containsKey(path)) {
			t = load(path);
			ALL.put(path, t);
		}
		if (t == null) return false;
		GlStateManager.bindTexture(t.getGlId());
		return true;
	}

	private static NativeImageBackedTexture load(String path) {
		InputStream in = Tex.class.getResourceAsStream("/assets/epiclauncher/" + path);
		BufferedImage img = in != null ? Art.read(in) : Art.load(path.substring(path.lastIndexOf('/') + 1));
		if (img == null) return null;
		NativeImageBackedTexture t = new NativeImageBackedTexture(img);
		smooth(t);
		return t;
	}

	static void smooth(NativeImageBackedTexture t) {
		GlStateManager.bindTexture(t.getGlId());
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
	}
	private static NativeImageBackedTexture preview;
	private static int previewW, previewH;

	/** The small picture of the video that plays while it is exported. */
	static void preview(int[] argb, int w, int h) {
		if (preview == null || previewW != w || previewH != h) {
			if (preview != null) preview.clearGlId();
			preview = new NativeImageBackedTexture(w, h);
			smooth(preview);
			previewW = w;
			previewH = h;
		}
		System.arraycopy(argb, 0, preview.getPixels(), 0, w * h);
		preview.upload();
		smooth(preview);
	}

	static boolean bindPreview() {
		if (preview == null) return false;
		GlStateManager.color(1, 1, 1, 1);
		GlStateManager.bindTexture(preview.getGlId());
		return true;
	}
}
