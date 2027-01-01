package com.epicstudios.epiclauncher.client.mods;

import com.epicstudios.epiclauncher.client.Game;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.GZIPInputStream;

/**
 * One Epic Cape. Its file (written by tools/make_capes.py) holds the outside of the cape, 40 x 64 pixels per frame.
 * Every frame becomes a texture of its own the first time it is shown, so a moving cape costs no more than one that
 * stands still: drawing it only picks another texture. Used by the render thread, except for load().
 */
public final class CapeArt {
	/** One pixel of Minecraft's 64 x 32 cape picture is this many of ours. */
	private static final int SCALE = 4, FACE_W = 10 * SCALE, FACE_H = 16 * SCALE;
	public static final int W = 64 * SCALE, H = 32 * SCALE;
	/** Where the outside is in the texture (0 to 1), for menus. */
	public static final float U0 = 1 / 64f, U1 = 11 / 64f, V0 = 1 / 32f, V1 = 17 / 32f;
	/** Textures nobody has looked at for this long are given back. Short, because the menu shows many capes one after the other. */
	private static final long UNUSED = 15_000;

	public final String id, name;
	private boolean asked;
	private volatile byte[] pixels;
	private int[] colors;
	private int ms;
	private Object[] frames;
	private int shown;
	private long used;

	/** The aura around whoever wears it, or null. */
	public final Aura aura;

	/** 2 legendary, 1 rare, 0 common, like the emotes. */
	public final int rarity;
	/** The same ones as in tools/make_capes.py. The other ones with an aura are rare, everything else is common. */
	private static final String LEGENDARY = " arcane angel phoenix dragoneye coderain magma blackhole storm dragon blade creeperboom ";

	/** The color of its rarity: green, blue or red. */
	public int color() { return Emote.COLORS[rarity]; }

	public String rarityName() { return Emote.NAMES[rarity]; }

	CapeArt(String id, String name) { this(id, name, null); }

	CapeArt(String id, String name, Aura aura) {
		this.id = id;
		this.name = name;
		this.aura = aura;
		this.rarity = LEGENDARY.contains(" " + id + " ") ? 2 : aura != null ? 1 : 0;
	}

	/** The picture to show at this time, or null while the file is still being read. now: whether this frame may not be left out, as in a video. */
	Object at(long time, boolean now) {
		used = System.currentTimeMillis();
		if (pixels == null) {
			if (now) load();
			else if (!asked) {
				asked = true;
				Thread t = new Thread(this::load, "Epic Capes");
				t.setDaemon(true);
				t.start();
			}
			if (pixels == null) return null;
		}
		if (frames == null) frames = new Object[pixels.length / (FACE_W * FACE_H)];
		int i = (int) Math.floorMod(time / ms, (long) frames.length);
		if (frames[i] == null) frames[i] = Game.I.texture("cape/" + id + "/" + i, W, H, paint(i));
		return frames[i];
	}

	/** The first picture, for a cape that stands still. */
	Object still() { return at(0, false); }

	void clean() {
		if (frames == null || System.currentTimeMillis() - used < UNUSED) return;
		for (Object f : frames) if (f != null) Game.I.free(f);
		frames = null;
	}

	private synchronized void load() {
		if (pixels != null) return;
		try (InputStream file = CapeArt.class.getResourceAsStream("/assets/epiclauncher/textures/capes/" + id + ".cape")) {
			DataInputStream in = new DataInputStream(new GZIPInputStream(file));
			if (in.readUnsignedByte() != 'E' || in.readUnsignedByte() != 'C' || in.readUnsignedByte() != '1') throw new IOException("not a cape");
			int n = in.readUnsignedByte();
			ms = in.readUnsignedShort();
			colors = new int[256];
			for (int i = 0; i < 256; i++) colors[i] = 0xFF000000 | in.readUnsignedByte() << 16 | in.readUnsignedByte() << 8 | in.readUnsignedByte();
			byte[] all = new byte[n * FACE_W * FACE_H];
			in.readFully(all);
			pixels = all;
		} catch (IOException | RuntimeException e) {
			Game.I.warn("could not read the cape " + id, e);
		}
	}

	/** Lays a frame out the way Minecraft's cape and elytra models want it. */
	private int[] paint(int frame) {
		int[] out = new int[W * H];
		// cape: a box of 10 x 16 x 1. The outside is on the left, the inside is a darker copy
		box(out, frame, 0, 0, 10, 16, 1, false);
		// elytra: a box of 10 x 20 x 2 per wing
		box(out, frame, 22, 0, 10, 20, 2, true);
		return out;
	}

	private void box(int[] out, int frame, int u, int v, int w, int h, int d, boolean wing) {
		int pw = w * SCALE, ph = h * SCALE, pd = d * SCALE, x0 = u * SCALE, y0 = v * SCALE;
		for (int y = 0; y < ph; y++) {
			for (int x = 0; x < pw; x++) {
				if (wing && !inWing(x, y, pw, ph)) continue;
				int c = face(frame, x, y * FACE_H / ph);
				out[(y0 + pd + y) * W + x0 + pd + x] = c;
				out[(y0 + pd + y) * W + x0 + pd + pw + pd + pw - 1 - x] = dark(c);
			}
			for (int x = 0; x < pd; x++) {
				if (wing && !inWing(0, y, pw, ph)) continue;
				out[(y0 + pd + y) * W + x0 + x] = dark(face(frame, 0, y * FACE_H / ph));
				out[(y0 + pd + y) * W + x0 + pd + pw + x] = dark(face(frame, FACE_W - 1, y * FACE_H / ph));
			}
		}
		for (int y = 0; y < pd; y++) for (int x = 0; x < pw; x++) {
			out[(y0 + y) * W + x0 + pd + x] = dark(face(frame, x, 0));
			if (!wing) out[(y0 + y) * W + x0 + pd + pw + x] = dark(face(frame, x, FACE_H - 1));
		}
	}

	/** Wings get round at their lower end. */
	private static boolean inWing(int x, int y, int w, int h) {
		int r = w / 2, below = y - (h - r);
		if (below < 0) return true;
		float dx = x + 0.5f - r, dy = below + 0.5f;
		return dx * dx + dy * dy <= r * r;
	}

	private int face(int frame, int x, int y) { return colors[pixels[(frame * FACE_H + y) * FACE_W + x] & 255]; }

	private static int dark(int c) { return 0xFF000000 | (c >> 1 & 0x7F7F7F) + (c >> 3 & 0x1F1F1F); }
}
