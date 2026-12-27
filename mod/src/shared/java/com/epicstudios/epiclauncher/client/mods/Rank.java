package com.epicstudios.epiclauncher.client.mods;

import com.epicstudios.epiclauncher.client.Style;
import com.google.gson.JsonObject;

/** A rank that Epic Studios gave to a player, for example "Mod". */
public final class Rank {
	/** The glint needs this many milliseconds from one end of the name to the other, and covers so many letters to each side. */
	private static final long ONCE = 1800;
	private static final float WIDE = 2.5f;
	/** So many different colors from the rank's own to the glint. */
	private static final int STEPS = 16;

	public final String name;
	public final int color;
	/** Whether a second color moves through the name, like on enchanted items. */
	public final boolean glints;
	/** Whether this player comes before everyone else in the player list. */
	final boolean top;
	private final int glint;

	private Rank(JsonObject o) {
		name = o.get("name").getAsString();
		color = color(o, "color");
		glints = o.has("glint");
		glint = glints ? color(o, "glint") : color;
		top = o.has("top") && o.get("top").getAsBoolean();
	}

	private static int color(JsonObject o, String key) { return Integer.parseInt(o.get(key).getAsString().substring(1), 16); }

	static Rank of(JsonObject o) { return new Rank(o); }

	/** The color that the letter at this place in the name has right now. */
	public int colorAt(int letter) {
		if (!glints) return color;
		float middle = Style.now() % ONCE / (float) ONCE * (name.length() - 1 + 2 * WIDE) - WIDE;
		float much = Math.max(0, 1 - Math.abs(letter - middle) / WIDE);
		much = Math.round(much * much * (3 - 2 * much) * STEPS) / (float) STEPS;
		return mix(16, much) << 16 | mix(8, much) << 8 | mix(0, much);
	}

	private int mix(int shift, float much) {
		int from = color >> shift & 255, to = glint >> shift & 255;
		return Math.round(from + (to - from) * much);
	}
}
