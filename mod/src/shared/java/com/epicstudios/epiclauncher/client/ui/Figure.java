package com.epicstudios.epiclauncher.client.ui;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.Theme;
import com.epicstudios.epiclauncher.client.mods.Emote;
import java.util.Arrays;

/** The little player who shows an emote in the menus: six boxes with light and shadow, like in the launcher (src/renderer/emotes.js). */
final class Figure {
	/** The boxes from their joints: where the part is in a pose, and from and to in x, y and z. */
	private static final int[][] BOXES = {{Emote.RIGHT_LEG, -2, 0, -2, 2, 12, 2}, {Emote.LEFT_LEG, -2, 0, -2, 2, 12, 2}, {Emote.BODY, -4, 0, -2, 4, 12, 2}, {Emote.HEAD, -4, -8, -4, 4, 0, 4},
		{Emote.RIGHT_ARM, -3, -2, -2, 1, 10, 2}, {Emote.LEFT_ARM, -1, -2, -2, 3, 10, 2}};
	/** The sides of a box: four corners (bits: x, y, z), and where the side looks. */
	private static final int[][] SIDES = {{0, 1, 3, 2, 0, 0, -1}, {5, 4, 6, 7, 0, 0, 1}, {4, 0, 2, 6, -1, 0, 0}, {1, 5, 7, 3, 1, 0, 0}, {4, 5, 1, 0, 0, -1, 0}, {2, 3, 7, 6, 0, 1, 0}};
	private static final double[][] FACE = {{-2.3, -5, 1, 1.6}, {1.3, -5, 1, 1.6}, {-1.6, -2.3, 3.2, 0.7}, {-2.2, -2.9, 0.7, 0.8}, {1.5, -2.9, 0.7, 0.8}};
	/** We look at the player a little from the side and from above. */
	private static final double[] VIEW = Emote.times(Emote.matrix(-0.17, 0, 0), Emote.matrix(0, 0.42, 0));
	/** Steps for one unit of the page, so that the edges aren't rough. */
	private static final int FINE = 2;

	private final Gfx g;
	private final double k;
	private final float light;

	private Figure(Gfx g, double k, float light) {
		this.g = g;
		this.k = k * FINE;
		this.light = light;
	}

	/** x, y: between the feet. k: units for a sixteenth of a block. light: 1, or less for one that isn't picked. t: seconds since it began. */
	static void draw(Gfx g, Emote e, double t, int x, int y, double k, float light) {
		float[] p = e.pose(t % e.seconds);
		Figure f = new Figure(g, k, light);
		g.push(x, y, 1f / FINE);
		double[] orb = e.id.equals("orb") ? Emote.orb(t % e.seconds) : null;
		if (orb != null) f.orb(orb);
		f.body(p);
		if (p.length > Emote.SWORD) f.sword(Emote.blade(p));
		g.pop();
	}

	/** Where we see a place of Minecraft's model: to the right and down from the feet, and how far away. */
	private double[] see(double x, double y, double z) {
		double[] v = Emote.times(VIEW, x, y - 24, z);
		v[0] *= k;
		v[1] *= k;
		return v;
	}

	private int shade(int r, int green, int b, double l) {
		l *= light;
		return 0xFF000000 | (int) (r * l) << 16 | (int) (green * l) << 8 | (int) (b * l);
	}

	private void body(float[] p) {
		final double[] far = new double[BOXES.length];
		Integer[] order = new Integer[BOXES.length];
		double[][] turned = new double[BOXES.length][];
		for (int i = 0; i < BOXES.length; i++) {
			int[] b = BOXES[i];
			int at = b[0];
			turned[i] = Emote.matrix(p[at + 3], p[at + 4], p[at + 5]);
			far[i] = corner(p, at, turned[i], (b[1] + b[4]) / 2.0, (b[2] + b[5]) / 2.0, (b[3] + b[6]) / 2.0)[2];
			order[i] = i;
		}
		Arrays.sort(order, (a, b) -> Double.compare(far[b], far[a]));
		for (int i : order) box(p, BOXES[i], turned[i]);
	}

	private double[] corner(float[] p, int at, double[] m, double x, double y, double z) {
		double[] v = Emote.times(m, x, y, z);
		return see(v[0] + p[at], v[1] + p[at + 1], v[2] + p[at + 2]);
	}

	private void box(float[] p, int[] b, double[] m) {
		double[][] c = new double[8][];
		for (int i = 0; i < 8; i++) c[i] = corner(p, b[0], m, (i & 1) == 0 ? b[1] : b[4], (i & 2) == 0 ? b[2] : b[5], (i & 4) == 0 ? b[3] : b[6]);
		for (int[] s : SIDES) {
			double[] way = Emote.times(m, s[4], s[5], s[6]), n = Emote.times(VIEW, way[0], way[1], way[2]);
			if (n[2] > -0.01) continue;
			quad(c[s[0]], c[s[1]], c[s[2]], c[s[3]], shade(226, 229, 250, 0.5 + 0.5 * Math.max(0, Math.min(1, -0.38 * n[0] - 0.72 * n[1] - 0.58 * n[2]))));
			if (b[0] != Emote.HEAD || s[6] != -1 || n[2] > -0.15) continue;
			for (double[] f : FACE) quad(corner(p, b[0], m, f[0], f[1], -4), corner(p, b[0], m, f[0] + f[2], f[1], -4), corner(p, b[0], m, f[0] + f[2], f[1] + f[3], -4), corner(p, b[0], m, f[0], f[1] + f[3], -4), shade(49, 52, 76, 1));
		}
	}

	/** A side with four corners, in rows. Rows with the same ends become one box. */
	private void quad(double[] a, double[] b, double[] c, double[] d, int argb) {
		double[][] q = {a, b, c, d};
		double top = Math.min(Math.min(a[1], b[1]), Math.min(c[1], d[1])), bottom = Math.max(Math.max(a[1], b[1]), Math.max(c[1], d[1]));
		int from = (int) Math.round(top), to = Math.max(from + 1, (int) Math.round(bottom)), x0 = 0, x1 = 0, start = from;
		for (int y = from; y <= to; y++) {
			double h = Math.max(top, Math.min(bottom, y + 0.5)), left = 1e9, right = -1e9;
			if (y < to) for (int i = 0; i < 4; i++) {
				double[] u = q[i], w = q[(i + 1) % 4];
				if (h < Math.min(u[1], w[1]) || h > Math.max(u[1], w[1])) continue;
				double at = Math.abs(w[1] - u[1]) < 1e-6 ? u[0] : u[0] + (w[0] - u[0]) * (h - u[1]) / (w[1] - u[1]);
				left = Math.min(left, Math.min(at, Math.abs(w[1] - u[1]) < 1e-6 ? w[0] : at));
				right = Math.max(right, Math.max(at, Math.abs(w[1] - u[1]) < 1e-6 ? w[0] : at));
			}
			int l = left > right ? 0 : (int) Math.round(left), r = left > right ? 0 : Math.max(l + 1, (int) Math.round(right));
			if (y > from && l == x0 && r == x1 && y < to) continue;
			if (y > from && x1 > x0) g.fill(x0, start, x1, y, argb);
			x0 = l;
			x1 = r;
			start = y;
		}
	}

	private void orb(double[] o) {
		double[] at = see(0, 24 - o[0], 0);
		int cx = (int) Math.round(at[0]), cy = (int) Math.round(at[1]);
		// from the soft light outside to the white middle
		double[] sizes = {1.6, 1.3, 1, 0.8, 0.45};
		int[] colors = {0x28A24BFF, 0x50A24BFF, 0xFFFF4DE1, 0xFFFF8CEC, 0xFFFFFFFF};
		for (int i = 0; i < sizes.length; i++) {
			int r = (int) Math.round(o[1] * sizes[i] * k), c = Theme.mix(0xFF000000, colors[i] | 0xFF000000, light) & 0xFFFFFF | colors[i] & 0xFF000000;
			for (int y = -r; y < r; y += FINE) {
				int half = (int) Math.round(Math.sqrt(Math.max(0, r * r - (y + 1) * (y + 1))));
				if (half > 0) g.fill(cx - half, cy + y, cx + half, cy + Math.min(r, y + FINE), c);
			}
		}
	}

	private void sword(double[] s) {
		double[] a = see(s[0], s[1], s[2]), b = see(s[3], s[4], s[5]);
		double n = Math.hypot(b[0] - a[0], b[1] - a[1]), wide = Math.max(2, 2.6 * k);
		for (int i = 0; i <= n; i++) {
			double f = i / Math.max(1, n);
			if (s[1] + (s[4] - s[1]) * f > 24) continue; // in the ground
			boolean guard = f > 0.24 && f < 0.32;
			double w = guard ? wide * 3 : f < 0.24 ? wide / 2 : wide;
			int x = (int) Math.round(a[0] + (b[0] - a[0]) * f - w / 2), y = (int) Math.round(a[1] + (b[1] - a[1]) * f);
			g.fill(x, y, x + (int) Math.round(w), y + 2, guard ? shade(42, 143, 163, 1) : f < 0.24 ? shade(122, 75, 36, 1) : shade(143, 246, 255, 1));
		}
	}
}
