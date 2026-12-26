package com.epicstudios.epiclauncher.client.mods;

import com.google.gson.JsonObject;

/** A rank that Epic Studios gave to a player, for example "Mod". */
public final class Rank {
	/** Minecraft's 16 text colors, in the order of their codes 0 to f. */
	private static final int[] COLORS = {0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA, 0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};

	public final String name;
	public final int color;

	private Rank(String name, int color) {
		this.name = name;
		this.color = color;
	}

	static Rank of(JsonObject o) { return new Rank(o.get("name").getAsString(), Integer.parseInt(o.get("color").getAsString().substring(1), 16)); }

	/** For versions whose texts only know the 16 colors: the rank in the closest one. What follows has its usual color. */
	public String coded() {
		int best = 15;
		long least = Long.MAX_VALUE;
		for (int i = 0; i < COLORS.length; i++) {
			long r = (COLORS[i] >> 16) - (color >> 16), g = (COLORS[i] >> 8 & 255) - (color >> 8 & 255), b = (COLORS[i] & 255) - (color & 255);
			long d = 2 * r * r + 4 * g * g + 3 * b * b; // eyes see green best
			if (d < least) {
				least = d;
				best = i;
			}
		}
		return "\u00a7" + Character.forDigit(best, 16) + name + "\u00a7r";
	}
}
