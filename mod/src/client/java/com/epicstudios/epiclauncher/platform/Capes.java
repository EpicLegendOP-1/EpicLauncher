package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.client.Modules;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.UUID;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;

/** Textures for Epic Capes, and the skins that wear them. */
public final class Capes {
	private Capes() {}

	static Object texture(String name, int w, int h, int[] argb) {
		Identifier id = Identifier.fromNamespaceAndPath("epiclauncher", name);
		NativeImage image = new NativeImage(w, h, false);
		for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) image.setPixel(x, y, argb[y * w + x]);
		Textures.add(id, image);
		return new ClientAsset.ResourceTexture(id, id);
	}

	static void free(Object texture) { Textures.remove(id(texture)); }

	public static Identifier id(Object texture) { return ((ClientAsset.ResourceTexture) texture).texturePath(); }

	/** The skin with the player's Epic Cape, which elytras use too. last: the answer for the same player before, so it can stay the same. */
	public static PlayerSkin on(UUID player, PlayerSkin skin, PlayerSkin last) {
		ClientAsset.Texture cape = (ClientAsset.Texture) Modules.CAPES.on(player);
		if (cape == null) return skin;
		if (last != null && last.cape() == cape && last.body() == skin.body() && last.model() == skin.model()) return last;
		return new PlayerSkin(skin.body(), cape, null, skin.model(), skin.secure());
	}
}
