package com.epicstudios.epiclauncher.lite.mc;

import com.epicstudios.epiclauncher.lite.Art;
import com.mojang.blaze3d.platform.NativeImage;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;

/** Registers the theme textures in memory (no Fabric API needed). */
public final class Textures {
	public static final ResourceLocation LOGO = new ResourceLocation("epiclauncher", "textures/logo.png");
	private static boolean done, widgets;

	private Textures() {}

	public static void ensure() {
		if (done) return;
		done = true;
		Minecraft mc = Minecraft.getInstance();
		TextureManager tm = mc.getTextureManager();
		put(tm, LOGO, Art.load("logo.png"));
		put(tm, new ResourceLocation("textures/gui/title/minecraft.png"), Art.load("title.png"));
		put(tm, new ResourceLocation("textures/gui/title/edition.png"), Art.load("edition.png"));
		ensureWidgets();
	}

	/** The game's own widgets sheet only exists once resources have loaded, so this retries until then. */
	public static void ensureWidgets() {
		if (widgets) return;
		Minecraft mc = Minecraft.getInstance();
		TextureManager tm = mc.getTextureManager();
		try {
			BufferedImage vanilla = Art.read(mc.getResourceManager().getResource(new ResourceLocation("textures/gui/widgets.png")).getInputStream());
			put(tm, new ResourceLocation("textures/gui/widgets.png"), Art.widgets(vanilla));
			widgets = true;
		} catch (Exception e) {
			// resources not loaded yet
		}
	}

	private static void put(TextureManager tm, ResourceLocation id, BufferedImage img) {
		if (img == null) return;
		try {
			tm.register(id, new DynamicTexture(NativeImage.read(new ByteArrayInputStream(Art.png(img)))));
		} catch (Exception e) {
			org.apache.logging.log4j.LogManager.getLogger("Epic Launcher").warn("Could not load " + id, e);
		}
	}
}
