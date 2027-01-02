package com.epicstudios.epiclauncher.client.mods;

import com.epicstudios.epiclauncher.client.Game;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * One pet: its boxes and its picture, from pets.json (tools/make_pets.py, which also says what is in it). The launcher draws the
 * same file (src/renderer/pets.js) and moves the parts the same way, so change both.
 */
@SuppressWarnings("deprecation") // the parser call that also exists in the Gson of Minecraft 1.8.9
public final class PetArt {
	/** The same names as in tools/make_pets.py and on the server, the rarest first. */
	public static final PetArt[] ALL = {
		new PetArt("emberdragon", "Ember Dragon", 2), new PetArt("phoenix", "Phoenix", 2), new PetArt("galaxywolf", "Galaxy Wolf", 2),
		new PetArt("frostfox", "Frost Fox", 1), new PetArt("unicorn", "Unicorn", 1), new PetArt("robot", "Robo Buddy", 1), new PetArt("ghost", "Little Ghost", 1), new PetArt("owl", "Wizard Owl", 1),
		new PetArt("puppy", "Puppy", 0), new PetArt("kitten", "Kitten", 0), new PetArt("bunny", "Bunny", 0), new PetArt("penguin", "Penguin", 0), new PetArt("duckling", "Duckling", 0),
		new PetArt("frog", "Frog", 0), new PetArt("turtle", "Turtle", 0),
	};
	/** Floats per corner: where it is, its place in the picture, and where its side faces. */
	public static final int CORNER = 8;
	private static final int QUAD = 4 * CORNER;

	public final String id, name;
	/** 2 legendary, 1 rare, 0 common. */
	public final int rarity;

	private static final class Part {
		int on;
		/** Where the joint is and how the part lies in it. */
		final float[] rest = new float[12];
		String move;
		/** x, y, z, width, height, depth, u, v, whether it glows, how much bigger it is on every side. */
		float[][] boxes;
	}

	private static boolean asked;
	private volatile Part[] parts;
	private int w, h, quads, glowing;
	private int[] pixels;
	private Object texture;
	float unit;
	private float round;
	boolean fly, hop;

	private PetArt(String id, String name, int rarity) {
		this.id = id;
		this.name = name;
		this.rarity = rarity;
	}

	public static PetArt find(String id) {
		for (PetArt p : ALL) if (p.id.equals(id)) return p;
		return null;
	}

	public String rarityName() { return Emote.NAMES[rarity]; }

	public int color() { return Emote.COLORS[rarity]; }

	/** False while the file is still being read. Only the game thread asks, before or between the draws of a frame. */
	boolean ready() {
		if (parts == null) {
			if (!asked) {
				asked = true;
				Thread t = new Thread(PetArt::load, "Epic Pets");
				t.setDaemon(true);
				t.start();
			}
			return false;
		}
		if (texture == null) texture = Game.I.texture("pet/" + id, w, h, pixels);
		return true;
	}

	Object texture() { return texture; }

	/** Nothing of it is further from its middle than this, in blocks. */
	float round() { return round; }

	/** How high its middle is above its feet. */
	float middle() { return 8 * unit; }

	/** How many floats the corners of this pet take at most. */
	int size() { return quads * QUAD; }

	private static void load() {
		try (InputStreamReader in = new InputStreamReader(PetArt.class.getResourceAsStream("/assets/epiclauncher/pets.json"), StandardCharsets.UTF_8)) {
			for (JsonElement e : new JsonParser().parse(in).getAsJsonArray()) {
				PetArt p = find(e.getAsJsonObject().get("id").getAsString());
				if (p != null) p.read(e.getAsJsonObject());
			}
		} catch (IOException | RuntimeException e) {
			Game.I.warn("could not read the pets", e);
		}
	}

	private void read(JsonObject o) {
		w = o.get("w").getAsInt();
		h = o.get("h").getAsInt();
		unit = o.get("unit").getAsFloat();
		fly = o.get("fly").getAsBoolean();
		hop = o.get("hop").getAsBoolean();
		String colors = o.get("colors").getAsString();
		byte[] of = Base64.getDecoder().decode(o.get("pixels").getAsString());
		pixels = new int[w * h];
		for (int i = 0; i < pixels.length; i++) {
			int c = (of[i] & 255) * 6;
			pixels[i] = 0xFF000000 | Integer.parseInt(colors.substring(c, c + 6), 16);
		}
		JsonArray all = o.getAsJsonArray("parts");
		Part[] list = new Part[all.size()];
		for (int i = 0; i < list.length; i++) {
			JsonObject from = all.get(i).getAsJsonObject();
			Part p = list[i] = new Part();
			p.on = from.get("on").getAsInt();
			p.move = from.get("move").getAsString();
			float[] at = floats(from.getAsJsonArray("at")), turn = floats(from.getAsJsonArray("turn"));
			matrix(p.rest, Math.toRadians(turn[0]), Math.toRadians(turn[1]), Math.toRadians(turn[2]), at[0], at[1], at[2], 1);
			JsonArray boxes = from.getAsJsonArray("boxes");
			p.boxes = new float[boxes.size()][];
			for (int k = 0; k < p.boxes.length; k++) {
				float[] b = p.boxes[k] = floats(boxes.get(k).getAsJsonArray());
				quads += 6;
				if (b[8] != 0) glowing += 6;
			}
		}
		float[][] at = new float[list.length][12];
		float most = 0;
		for (int i = 0; i < list.length; i++) {
			if (list[i].on < 0) System.arraycopy(list[i].rest, 0, at[i], 0, 12);
			else times(at[i], at[list[i].on], list[i].rest);
			float[] m = at[i];
			for (float[] b : list[i].boxes) for (int c = 0; c < 8; c++) {
				float x = b[0] + (c & 1) * b[3], y = b[1] + (c >> 1 & 1) * b[4], z = b[2] + (c >> 2) * b[5];
				float X = m[0] * x + m[1] * y + m[2] * z + m[3], Y = m[4] * x + m[5] * y + m[6] * z + m[7] - 8, Z = m[8] * x + m[9] * y + m[10] * z + m[11];
				most = Math.max(most, X * X + Y * Y + Z * Z);
			}
		}
		round = ((float) Math.sqrt(most) * 1.1f + 5) * unit; // 5: it hops or floats
		parts = list;
	}

	private static float[] floats(JsonArray a) {
		float[] f = new float[a.size()];
		for (int i = 0; i < f.length; i++) f[i] = a.get(i).getAsFloat();
		return f;
	}

	/** Turns around x, then y, then z, makes it bigger, and puts it there: 3 rows of 4. */
	private static void matrix(float[] m, double x, double y, double z, double atX, double atY, double atZ, double scale) {
		double a = cos(x), b = sin(x), c = cos(y), d = sin(y), e = cos(z), f = sin(z);
		m[0] = (float) (e * c * scale);
		m[1] = (float) ((e * d * b - f * a) * scale);
		m[2] = (float) ((e * d * a + f * b) * scale);
		m[3] = (float) atX;
		m[4] = (float) (f * c * scale);
		m[5] = (float) ((f * d * b + e * a) * scale);
		m[6] = (float) ((f * d * a - e * b) * scale);
		m[7] = (float) atY;
		m[8] = (float) (-d * scale);
		m[9] = (float) (c * b * scale);
		m[10] = (float) (c * a * scale);
		m[11] = (float) atZ;
	}

	private static void times(float[] out, float[] m, float[] n) {
		for (int r = 0; r < 12; r += 4) {
			for (int k = 0; k < 4; k++) out[r + k] = m[r] * n[k] + m[r + 1] * n[4 + k] + m[r + 2] * n[8 + k];
			out[r + 3] += m[r + 3];
		}
	}

	/** What a pet does right now. t: seconds, walk: 0 to 1, step: how far its walk is, air: 0 to 1 while it hops, yaw and pitch: where its head looks. */
	static final class Pose {
		double t, walk, step, air, yaw, pitch;
		/** Set by corners: where the glowing sides begin. */
		int glow;
	}

	/** Sines from a table, because every picture needs many of them. They are exact to a tenth of a degree, and nobody can see that. */
	private static final float[] SIN = new float[4096];
	static { for (int i = 0; i < SIN.length; i++) SIN[i] = (float) Math.sin(i * 2 * Math.PI / SIN.length); }

	private static double sin(double a) { return SIN[(int) Math.floor(a * (4096 / (2 * Math.PI)) + 0.5) & 4095]; }

	private static double cos(double a) { return sin(a + Math.PI / 2); }

	private static void turn(float[] out, String move, Pose p) {
		double t = p.t, fast = t * 7 + p.step * 0.4, x = 0, y = 0, z = 0;
		switch (move) {
			case "step": x = sin(p.step) * 0.75 * p.walk; break;
			case "pets": x = -sin(p.step) * 0.75 * p.walk; break;
			case "kick": x = 0.9 * p.air; break;
			case "head":
				x = p.pitch + 0.05 * sin(t * 1.7);
				y = p.yaw;
				z = 0.04 * sin(t * 0.9);
				break;
			case "ear": z = -0.05 - 0.05 * sin(t * 2.1) - 0.25 * p.air; break;
			case "rae": z = 0.05 + 0.05 * sin(t * 2.1 + 0.6) + 0.25 * p.air; break;
			case "wag": y = 0.4 * sin(t * 6); break;
			case "tail":
				x = 0.1 * sin(t * 1.6);
				y = 0.18 * sin(t * 2);
				break;
			case "sway": z = 0.1 * sin(p.step) * p.walk + 0.03 * sin(t * 1.5); break;
			case "flap": z = 0.1 + 0.1 * sin(t * 2) + 0.5 * p.walk * Math.abs(sin(p.step)); break;
			case "palf": z = -0.1 - 0.1 * sin(t * 2) - 0.5 * p.walk * Math.abs(sin(p.step)); break;
			case "wing": z = 0.2 + 0.55 * sin(fast); break;
			case "gniw": z = -0.2 - 0.55 * sin(fast); break;
			case "wing2": z = -0.1 + 0.5 * sin(fast - 0.9); break;
			case "2gniw": z = 0.1 - 0.5 * sin(fast - 0.9); break;
			case "flick":
				x = 0.09 * sin(t * 5.3);
				z = 0.09 * sin(t * 4.1);
				break;
			case "dangle": x = 0.3 + 0.15 * sin(t * 2.3); break;
			case "orbit": y = t * 1.3; break;
			default:
		}
		matrix(out, x, y, z, 0, 0, 0, 1);
	}

	/** Used again for every pet and frame; only one thread draws. */
	private static float[][] spots = new float[0][];
	private static final float[] ROOT = new float[12], REST = new float[12], TURN = new float[12];

	/** Where the eye is for the corners, so that the sides facing away can be left out. */
	private static float eyeX, eyeY, eyeZ;

	/**
	 * Writes the corners of every side that faces the eye, four for each, with the feet at this place, and says where they end.
	 * The boxes are closed, so the other half never shows. yaw: like Minecraft's, in degrees. The glowing sides come last.
	 */
	int corners(float[] out, Pose pose, double x, double y, double z, double yaw, double seeX, double seeY, double seeZ) {
		eyeX = (float) seeX;
		eyeY = (float) seeY;
		eyeZ = (float) seeZ;
		Part[] parts = this.parts;
		if (spots.length < parts.length) spots = new float[parts.length][12];
		double up = fly ? 2 + 1.1 * sin(pose.t * 2.2) : hop ? 5 * pose.air : 0;
		matrix(ROOT, 0, Math.toRadians(-yaw), 0, x, y + up * unit, z, unit);
		int plain = 0, glowFrom = (quads - glowing) * QUAD, glow = glowFrom;
		for (int i = 0; i < parts.length; i++) {
			Part p = parts[i];
			float[] m = spots[i];
			if (p.move.isEmpty()) times(m, p.on < 0 ? ROOT : spots[p.on], p.rest);
			else {
				times(REST, p.on < 0 ? ROOT : spots[p.on], p.rest);
				turn(TURN, p.move, pose);
				times(m, REST, TURN);
			}
			for (float[] b : p.boxes) {
				if (b[8] != 0) glow = box(out, glow, m, b);
				else plain = box(out, plain, m, b);
			}
		}
		System.arraycopy(out, glowFrom, out, plain, glow - glowFrom);
		pose.glow = plain;
		return plain + glow - glowFrom;
	}

	/** The sides unfold in the picture like the boxes of Minecraft's own models. */
	private int box(float[] out, int n, float[] m, float[] b) {
		float w = b[3], h = b[4], d = b[5], u = b[6], v = b[7], g = b[9];
		float x = b[0] - g, y = b[1] - g, z = b[2] - g, X = b[0] + w + g, Y = b[1] + h + g, Z = b[2] + d + g;
		n = side(out, n, m, x, Y, Z, X, Y, Z, x, y, Z, 0, 0, 1, u + d, v + d, w, h);
		n = side(out, n, m, X, Y, z, x, Y, z, X, y, z, 0, 0, -1, u + 2 * d + w, v + d, w, h);
		n = side(out, n, m, x, Y, z, x, Y, Z, x, y, z, -1, 0, 0, u, v + d, d, h);
		n = side(out, n, m, X, Y, Z, X, Y, z, X, y, Z, 1, 0, 0, u + d + w, v + d, d, h);
		n = side(out, n, m, x, Y, z, X, Y, z, x, Y, Z, 0, 1, 0, u + d, v, w, d);
		return side(out, n, m, x, y, Z, X, y, Z, x, y, z, 0, -1, 0, u + d + w, v, w, d);
	}

	/** A, B and C are the corners at the top left, top right and bottom left of its place in the picture. */
	private int side(float[] out, int n, float[] m, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float nx, float ny, float nz, float u, float v, float pw, float ph) {
		float fx = (m[0] * nx + m[1] * ny + m[2] * nz) / unit, fy = (m[4] * nx + m[5] * ny + m[6] * nz) / unit, fz = (m[8] * nx + m[9] * ny + m[10] * nz) / unit;
		float px = m[0] * ax + m[1] * ay + m[2] * az + m[3], py = m[4] * ax + m[5] * ay + m[6] * az + m[7], pz = m[8] * ax + m[9] * ay + m[10] * az + m[11];
		if (fx * (eyeX - px) + fy * (eyeY - py) + fz * (eyeZ - pz) <= 0) return n; // it faces away
		// a tiny bit inside the edge, so that no pixel of the side beside it shows
		float u0 = (u + 0.02f) / w, v0 = (v + 0.02f) / h, u1 = (u + pw - 0.02f) / w, v1 = (v + ph - 0.02f) / h;
		n = corner(out, n, m, ax, ay, az, u0, v0, fx, fy, fz);
		n = corner(out, n, m, cx, cy, cz, u0, v1, fx, fy, fz);
		n = corner(out, n, m, bx + cx - ax, by + cy - ay, bz + cz - az, u1, v1, fx, fy, fz);
		return corner(out, n, m, bx, by, bz, u1, v0, fx, fy, fz);
	}

	private static int corner(float[] out, int n, float[] m, float x, float y, float z, float u, float v, float fx, float fy, float fz) {
		out[n] = m[0] * x + m[1] * y + m[2] * z + m[3];
		out[n + 1] = m[4] * x + m[5] * y + m[6] * z + m[7];
		out[n + 2] = m[8] * x + m[9] * y + m[10] * z + m[11];
		out[n + 3] = u;
		out[n + 4] = v;
		out[n + 5] = fx;
		out[n + 6] = fy;
		out[n + 7] = fz;
		return n + CORNER;
	}
}
