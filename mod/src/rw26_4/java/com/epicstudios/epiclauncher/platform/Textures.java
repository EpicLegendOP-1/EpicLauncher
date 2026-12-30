package com.epicstudios.epiclauncher.platform;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

/** Textures the mods paint themselves. From 26.4 on, whoever makes a texture has to close it. */
final class Textures {
	private static final Map<Identifier, TextureResources> ALL = new HashMap<>();

	private Textures() {}

	static void add(Identifier id, NativeImage image) {
		TextureResources t;
		try (image) {
			t = TextureResources.from2dImage(id::toString, image);
		}
		ALL.put(id, t);
		Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(t));
	}

	static void remove(Identifier id) {
		Minecraft.getInstance().getTextureManager().release(id);
		TextureResources t = ALL.remove(id);
		if (t != null) t.close();
	}
}
