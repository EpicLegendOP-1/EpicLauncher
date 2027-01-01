package com.epicstudios.epiclauncher.client.mods;

import com.epicstudios.epiclauncher.client.Style;
import com.google.gson.JsonObject;

/** A rank that Epic Studios gave to a player, for example "Mod". */
public final class Rank {
	/** The glint needs this many milliseconds from one end to the other, and so many more for every letter. It covers WIDE letters to each side, more on a long text. */
	private static final long ONCE = 1400, LETTER = 60;
	private static final float WIDE = 2.5f;
	/** So many different colors from the rank's own to the glint. */
	private static final int STEPS = 16;

	public final String name;
	public final int color;
	/** Whether a second color moves through the name, like on enchanted items. */
	public final boolean glints;
	/** The owner. */
	final boolean top;
	/** The place in the player list: 0 comes first. */
	final int order;
	private final int glint;

	private Rank(JsonObject o) {
		name = o.get("name").getAsString();
		color = color(o, "color");
		glints = o.has("glint");
		glint = glints ? color(o, "glint") : color;
		top = o.has("top") && o.get("top").getAsBoolean();
		order = o.has("order") ? o.get("order").getAsInt() : top ? 0 : 99;
	}

	private static int color(JsonObject o, String key) { return Integer.parseInt(o.get(key).getAsString().substring(1), 16); }

	static Rank of(JsonObject o) { return new Rank(o); }

	/** Whether the glint goes on through the name of the player. Everyone else's name has the plain color of their rank. */
	public boolean glintsName() { return glints && top; }

	/** The color that the letter at this place in the rank has right now. player: the name behind it. */
	public int colorAt(int letter, String player) { return colorAt(letter, name.length() + (glintsName() ? 1 + player.length() : 0)); }

	/** The same for a letter of the player's name. */
	public int nameColorAt(int letter, String player) { return glintsName() ? colorAt(name.length() + 1 + letter, player) : color; }

	/** How many letters have a color of their own while the glint moves: the rank, and for the owner also a space and the name. */
	public int letters(String player) { return !glints ? 0 : name.length() + (glintsName() ? 1 + player.length() : 0); }

	/** Two ranks with the same look have the same text here. */
	String look() { return name + ' ' + color + ' ' + (glints ? glint : -1) + ' ' + top; }

	private int colorAt(int letter, int letters) {
		if (!glints) return color;
		long once = ONCE + LETTER * letters;
		float wide = WIDE + letters / 10f;
		float middle = Style.now() % once / (float) once * (letters - 1 + 2 * wide) - wide;
		float much = Math.max(0, 1 - Math.abs(letter - middle) / wide);
		much = Math.round(much * much * (3 - 2 * much) * STEPS) / (float) STEPS;
		return mix(16, much) << 16 | mix(8, much) << 8 | mix(0, much);
	}

	private int mix(int shift, float much) {
		int from = color >> shift & 255, to = glint >> shift & 255;
		return Math.round(from + (to - from) * much);
	}
}
