package com.epicstudios.epiclauncher.client.mods;

import com.epicstudios.epiclauncher.client.Game;
import java.util.Random;

/**
 * The aura of a cape: a few of Minecraft's own firework sparks around the player every tick. Only Epic Client draws them, no
 * server is involved. A speck lives for about a second, so an aura is 40 to 80 specks at a time.
 */
public final class Aura {
	/** Players further away than this have none, and never more than MOST others at once, fewer at low FPS. */
	static final int FAR = 32, MOST = 8;

	enum Kind { FLAME, HELIX, RING, SPARKS, HALO, CIRCLE }

	/** True while an aura makes its specks: FPS Boost must not leave out any of these. */
	static boolean drawing;
	private static final Random RANDOM = new Random();

	private final Kind kind;
	private final int[] colors;

	Aura(Kind kind, int... colors) {
		this.kind = kind;
		this.colors = colors;
	}

	/** For the menu: moves through the colors. */
	public int color(long time) {
		double at = Math.floorMod(time, colors.length * 1200L) / 1200.0;
		int a = colors[(int) at], b = colors[((int) at + 1) % colors.length];
		double f = at - (int) at;
		int c = 0xFF;
		for (int s = 16; s >= 0; s -= 8) c = c << 8 | (int) Math.round((a >> s & 255) * (1 - f) + (b >> s & 255) * f);
		return c;
	}

	/** x, y, z: the player's feet. */
	void tick(double x, double y, double z, int t) {
		drawing = true;
		try {
			switch (kind) {
				case FLAME: // rises from the ground around the player, narrower at the top
					for (int i = 0; i < 4; i++) {
						double h = RANDOM.nextDouble(), a = RANDOM.nextDouble() * Math.PI * 2, r = 0.75 - 0.35 * h;
						speck(x + Math.cos(a) * r, y + 0.05 + h * h * 1.9, z + Math.sin(a) * r, h > 0.55 ? 1 : 0, (float) (1.25 - 0.7 * h));
					}
					break;
				case HELIX: // one strand per color winds upwards
					for (int i = 0; i < 2 * colors.length; i++) {
						double at = t + i / colors.length * 0.5, h = at / 34 % 1, a = at * 0.42 + i % colors.length * Math.PI * 2 / colors.length;
						speck(x + Math.cos(a) * 0.75, y + 0.05 + h * 2.1, z + Math.sin(a) * 0.75, i % colors.length, 0.85f);
					}
					break;
				case RING: // a ring that goes up and down
					double h = 1.0 + 0.85 * Math.sin(t * 0.09);
					for (int i = 0; i < 4; i++) {
						double a = t * 0.31 + i * Math.PI / 2;
						speck(x + Math.cos(a) * 0.85, y + h, z + Math.sin(a) * 0.85, i % 2, 0.9f);
					}
					break;
				case SPARKS: // glitter all around
					for (int i = 0; i < 3; i++) {
						double a = RANDOM.nextDouble() * Math.PI * 2, up = RANDOM.nextDouble() * 2.1, r = 0.55 + RANDOM.nextDouble() * 0.45;
						speck(x + Math.cos(a) * r, y + up, z + Math.sin(a) * r, RANDOM.nextInt(colors.length), 0.5f + RANDOM.nextFloat() * 0.6f);
					}
					break;
				case HALO: // a halo over the head, and light that falls from it
					for (int i = 0; i < 3; i++) {
						double a = t * 0.45 + i * Math.PI * 2 / 3;
						speck(x + Math.cos(a) * 0.38, y + 2.25, z + Math.sin(a) * 0.38, 0, 0.6f);
					}
					double b = RANDOM.nextDouble() * Math.PI * 2;
					speck(x + Math.cos(b) * 0.75, y + RANDOM.nextDouble() * 1.9, z + Math.sin(b) * 0.75, 1, 0.55f);
					break;
				default: // a turning circle on the ground with a star of three points in it, and signs that rise
					for (int i = 0; i < 3; i++) {
						double a = t * 0.23 + i * Math.PI * 2 / 3;
						speck(x + Math.cos(a) * 1.05, y + 0.08, z + Math.sin(a) * 1.05, i % colors.length, 0.8f);
					}
					double corner = t * 0.02 + t % 3 * Math.PI * 2 / 3, next = corner + Math.PI * 2 / 3, f = RANDOM.nextDouble();
					speck(x + (Math.cos(corner) * (1 - f) + Math.cos(next) * f) * 1.05, y + 0.08, z + (Math.sin(corner) * (1 - f) + Math.sin(next) * f) * 1.05, 1, 0.6f);
					if (t % 2 == 0) speck(x + Math.cos(t * 0.7) * 0.8, y + t % 40 / 20.0, z + Math.sin(t * 0.7) * 0.8, 0, 0.6f);
			}
		} finally {
			drawing = false;
		}
	}

	private void speck(double x, double y, double z, int color, float size) { Game.I.dust(x, y, z, colors[color % colors.length], size); }
}
