package com.epicstudios.epiclauncher.client.mods;

import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Setting;

/**
 * The shimmer on enchanted items and armor. Minecraft's newer versions have a purple picture for it, which gets
 * recolored when a setting changes and all the time with RGB; the older ones have a gray picture and a fixed color, see red() to blue().
 */
public final class EnchantGlint extends Module {
	private final Setting.Color color = color("color", "Color", 0xFF9D4BFF);
	private final Setting.Num strength = num("strength", "Strength (0 turns it off)", 100, 0, 200, 5, "%");
	private final Setting.Num speed = num("speed", "Speed", 100, 0, 300, 10, "%");

	public EnchantGlint() { super("glint", "Enchantment Glint", "Pick the color, strength and speed of the shimmer on enchanted items.", Category.VISUAL, "sparkles", false); }

	/** Changes whenever the pictures have to be made again; 0 stands for the normal ones. */
	public int key() { return enabled() ? (color.steady() | 0xFF000000) * 31 + strength.i() + 1 | 1 : 0; }

	/** One pixel of the glint picture in the chosen color; both are 0xAARRGGBB. */
	public int tint(int pixel) {
		float light = Math.max(pixel >> 16 & 255, Math.max(pixel >> 8 & 255, pixel & 255)) / 255f * strength.f() / 100;
		int c = color.steady();
		return pixel & 0xFF000000 | part(c >> 16, light) << 16 | part(c >> 8, light) << 8 | part(c, light);
	}

	/** The color for the old versions, 0 to 1; "blue" is what Minecraft uses for blue at this place. */
	public float red(float normal, float blue) { return old(normal, 16, blue); }

	public float green(float normal, float blue) { return old(normal, 8, blue); }

	public float blue(float blue) { return old(blue, 0, blue); }

	public int argb(int normal) {
		return enabled() ? 0xFF000000 | Math.round(red(0, 0.8f) * 255) << 16 | Math.round(green(0, 0.8f) * 255) << 8 | Math.round(blue(0.8f) * 255) : normal;
	}

	/** The clock that moves the glint. */
	public long time(long ms) { return enabled() ? (long) (ms * (speed.get() / 100)) : ms; }

	public float speed(float normal) { return enabled() ? normal * speed.f() / 100 : normal; }

	private float old(float normal, int shift, float blue) {
		return enabled() ? Math.min(1, (color.steady() >> shift & 255) / 255f * blue * strength.f() / 100) : normal;
	}

	private static int part(int c, float light) { return Math.min(255, Math.round((c & 255) * light)); }
}
