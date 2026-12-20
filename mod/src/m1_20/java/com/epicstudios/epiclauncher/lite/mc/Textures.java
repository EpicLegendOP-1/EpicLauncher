package com.epicstudios.epiclauncher.lite.mc;

import com.epicstudios.epiclauncher.lite.Art;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.ByteArrayInputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;

/**
 * Registers the theme textures in memory (no Fabric API needed). The game may load or reload
 * its own textures over ours (title screen preloading, resource reloads), so refresh() checks
 * every frame it is called and puts a fresh copy of ours back when that happened.
 */
public final class Textures {
	public static final ResourceLocation LOGO = new ResourceLocation("epiclauncher", "textures/logo.png");
	private static final ResourceLocation WIDGETS = new ResourceLocation("textures/gui/widgets.png");
	private static final Map<ResourceLocation, byte[]> PNG = new LinkedHashMap<ResourceLocation, byte[]>();
	private static final Map<ResourceLocation, AbstractTexture> LIVE = new LinkedHashMap<ResourceLocation, AbstractTexture>();

	private Textures() {}

	public static void ensure() { refresh(); }

	public static void ensureWidgets() { refresh(); }

	public static void refresh() {
		if (PNG.isEmpty()) {
			PNG.put(LOGO, Art.png(Art.load("logo.png")));
			PNG.put(new ResourceLocation("textures/gui/title/minecraft.png"), Art.png(Art.load("title120.png")));
			PNG.put(new ResourceLocation("textures/gui/title/edition.png"), Art.png(Art.load("edition120.png")));
		}
		if (!PNG.containsKey(WIDGETS)) {
			try {
				byte[] w = Art.png(Art.widgets(Art.read(Compat.open(WIDGETS))));
				if (w != null) PNG.put(WIDGETS, w);
			} catch (Exception e) {
				// resources not loaded yet
			}
		}
		TextureManager tm = Minecraft.getInstance().getTextureManager();
		for (Map.Entry<ResourceLocation, byte[]> e : PNG.entrySet()) {
			if (e.getValue() == null) continue;
			AbstractTexture mine = LIVE.get(e.getKey());
			if (mine != null && tm.getTexture(e.getKey()) == mine) continue;
			try {
				DynamicTexture t = new DynamicTexture(NativeImage.read(new ByteArrayInputStream(e.getValue())));
				tm.register(e.getKey(), t);
				LIVE.put(e.getKey(), t);
			} catch (Exception ex) {
				org.apache.logging.log4j.LogManager.getLogger("Epic Launcher").warn("Could not load " + e.getKey(), ex);
			}
		}
	}
}
