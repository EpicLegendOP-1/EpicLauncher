package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.client.Modules;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.UUID;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;

/** Textures for Epic Capes, and the skins that wear them. */
public final class Capes {
	private Capes() {}

	static Object texture(String name, int w, int h, int[] argb) {
		ResourceLocation id = ResourceLocation.fromNamespaceAndPath("epiclauncher", name);
		NativeImage image = new NativeImage(w, h, false);
		for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
			int c = argb[y * w + x]; // the image wants red and blue the other way round
			image.setPixelRGBA(x, y, c & 0xFF00FF00 | c >> 16 & 255 | (c & 255) << 16);
		}
		Textures.add(id, image);
		return id;
	}

	static void free(Object texture) { Textures.remove(id(texture)); }

	static ResourceLocation id(Object texture) { return (ResourceLocation) texture; }

	/** The skin with the player's Epic Cape, which elytras use too. last: the answer for the same player before, so it can stay the same. */
	public static PlayerSkin on(UUID player, PlayerSkin skin, PlayerSkin last) {
		ResourceLocation cape = (ResourceLocation) Modules.CAPES.on(player);
		if (cape == null) return skin;
		if (last != null && last.capeTexture() == cape && last.texture() == skin.texture() && last.model() == skin.model()) return last;
		return new PlayerSkin(skin.texture(), skin.textureUrl(), cape, null, skin.model(), skin.secure());
	}
}
