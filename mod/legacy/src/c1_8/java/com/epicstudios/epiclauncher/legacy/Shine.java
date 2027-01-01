package com.epicstudios.epiclauncher.legacy;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.rewind.Exporter;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;

/**
 * Armor and enchanted things of other players. The shine of enchanted armor draws every piece two more times, so further
 * away than the FPS Boost option "Item edges and shine within" it is left out, like on Minecraft 26.2.
 */
public final class Shine {
	/** The item in the hand of somebody far away is being drawn. */
	public static boolean far;

	private static final Identifier[] TEXTURES = new Identifier[64];

	private Shine() {}

	public static boolean far(Entity e) {
		MinecraftClient mc = MinecraftClient.getInstance();
		Entity eyes = mc.getCameraEntity();
		if (eyes == null || e == eyes || !Speed.on() || Modules.ZOOM.active() || Rewind.playing() || Exporter.running() != null) return false;
		double max = Modules.BOOST.detail.get(), x = e.x - eyes.x, y = e.y - eyes.y, z = e.z - eyes.z;
		return x * x + y * y + z * z > max * max;
	}

	/**
	 * The picture of an armor piece. Minecraft puts its name together with String.format for every piece in every frame,
	 * which took a tenth of the time in a lobby. Null for a kind of armor that Minecraft itself doesn't have.
	 */
	public static Identifier texture(int kind, String name, boolean second, String extra) {
		if (kind >= 16 || extra != null && !extra.equals("overlay")) return null;
		int at = kind << 2 | (second ? 2 : 0) | (extra == null ? 0 : 1);
		Identifier t = TEXTURES[at];
		if (t == null) TEXTURES[at] = t = new Identifier("textures/models/armor/" + name + "_layer_" + (second ? 2 : 1) + (extra == null ? "" : "_overlay") + ".png");
		return t;
	}
}
