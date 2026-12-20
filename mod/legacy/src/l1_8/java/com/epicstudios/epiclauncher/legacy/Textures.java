package com.epicstudios.epiclauncher.legacy;

import com.epicstudios.epiclauncher.lite.Art;
import java.awt.image.BufferedImage;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.util.Identifier;

/** Registers the theme textures (1.8.9 has no mod resource loading without an API mod). */
public final class Textures {
	public static final Identifier LOGO = new Identifier("epiclauncher", "textures/logo.png");
	private static boolean done;

	private Textures() {}

	public static void ensure() {
		if (done) return;
		done = true;
		MinecraftClient mc = MinecraftClient.getInstance();
		TextureManager tm = mc.getTextureManager();
		put(tm, LOGO, Art.load("logo.png"));
		put(tm, new Identifier("textures/gui/title/minecraft.png"), Art.load("title.png"));
		put(tm, new Identifier("textures/gui/title/edition.png"), Art.load("edition.png"));
		try {
			BufferedImage vanilla = Art.read(mc.getResourceManager().getResource(new Identifier("textures/gui/widgets.png")).getInputStream());
			put(tm, new Identifier("textures/gui/widgets.png"), Art.widgets(vanilla));
		} catch (Exception ignored) {}
	}

	private static void put(TextureManager tm, Identifier id, BufferedImage img) {
		if (img != null) tm.loadTexture(id, new NativeImageBackedTexture(img));
	}
}
