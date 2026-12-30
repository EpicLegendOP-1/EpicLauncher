package com.epicstudios.epiclauncher.client.mods;

import com.epicstudios.epiclauncher.client.Game;
import java.util.Random;

/**
 * One emote: how the body moves, and the sparks around it. The launcher moves its little figures the same way
 * (src/renderer/emotes.js). Everything is in the numbers of Minecraft's player model: 16 to a block, y points down, the
 * player looks to -z, and the right arm is at -x.
 */
public final class Emote {
	/** The parts in the order of pose(): x, y and z of the joint, then the turns around x, y and z. */
	public static final int HEAD = 0, BODY = 6, RIGHT_ARM = 12, LEFT_ARM = 18, RIGHT_LEG = 24, LEFT_LEG = 30, SIZE = 36;
	private static final Random RANDOM = new Random();

	/** The number that tells other players which one it is: 1 to 7. */
	public final int number;
	public final String id, name;
	public final int color;
	/** How long it goes on, in seconds. */
	public final float seconds;

	Emote(int number, String id, String name, int color, float seconds) {
		this.number = number;
		this.id = id;
		this.name = name;
		this.color = color;
		this.seconds = seconds;
	}

	private static final double RAD = Math.PI / 180;

	private static double sin(double x) { return Math.sin(x); }

	/** From -1 to 1 and back once a second at speed 1, and it stays at the ends for a moment. */
	private static double beat(double t) { return Math.max(-1, Math.min(1, 1.6 * sin(t * 2 * Math.PI))); }

	/** The body after t seconds. */
	public float[] pose(double t) {
		float[] p = new float[SIZE];
		double up = 0, side = 0, lean = 0, bow = 0, twist = 0;
		if (id.equals("l")) { // the right hand makes an L at the forehead, the legs kick out in turns
			double b = beat(t * 1.1);
			up = 2.2 * Math.abs(sin(t * 1.1 * 2 * Math.PI));
			side = 1.2 * b;
			lean = -5 * b;
			turn(p, HEAD, 4, 0, 7 * b);
			aim(p, RIGHT_ARM, 0.40, -0.78, -0.48);
			aim(p, LEFT_ARM, 0.75, 0.55 + 0.2 * b, -0.25);
			aim(p, RIGHT_LEG, -0.55 * Math.max(0, b), 1, -0.25 * Math.max(0, b));
			aim(p, LEFT_LEG, 0.55 * Math.max(0, -b), 1, -0.25 * Math.max(0, -b));
		} else if (id.equals("meditate")) { // sits in the air with crossed legs
			up = 5 + 1.5 * sin(t * 1.8);
			turn(p, HEAD, 10 + 3 * sin(t * 1.8), 0, 0);
			aim(p, RIGHT_ARM, -0.35, 0.8, -0.5);
			aim(p, LEFT_ARM, 0.35, 0.8, -0.5);
			aim(p, RIGHT_LEG, 0.55, 0.32, -0.8);
			aim(p, LEFT_LEG, -0.55, 0.22, -0.8);
		} else if (id.equals("cheer")) { // jumps with both arms up
			double j = Math.abs(sin(t * 1.25 * Math.PI)), w = 0.22 * sin(t * 5 * Math.PI);
			up = 7 * j;
			turn(p, HEAD, -14, 0, 0);
			aim(p, RIGHT_ARM, -0.45 - w, -1, 0);
			aim(p, LEFT_ARM, 0.45 + w, -1, 0);
			aim(p, RIGHT_LEG, -0.35 * j, 1, 0.3 * j);
			aim(p, LEFT_LEG, 0.35 * j, 1, -0.2 * j);
		} else if (id.equals("groove")) { // sways, and the fists pump in turns
			double b = beat(t * 0.9), f = Math.abs(sin(t * 1.8 * Math.PI));
			up = -0.8 * f;
			side = 1.8 * b;
			lean = 10 * b;
			twist = 16 * b;
			turn(p, HEAD, 10 * f, -14 * b, -8 * b);
			aim(p, RIGHT_ARM, -0.35, 0.1 - 0.65 * b, -0.8);
			aim(p, LEFT_ARM, 0.35, 0.1 + 0.65 * b, -0.8);
			aim(p, RIGHT_LEG, -0.18 - 0.12 * b, 1, -0.25 * Math.max(0, b));
			aim(p, LEFT_LEG, 0.18 - 0.12 * b, 1, -0.25 * Math.max(0, -b));
		} else { // dab: to one side, then to the other
			double b = beat(t * 0.45), s = b > 0 ? 1 : -1, m = Math.abs(b);
			lean = 9 * b;
			up = -0.7 * m;
			turn(p, HEAD, 34 * m, 28 * b, 0);
			double[] out = {0.86 * s, -0.55, 0.05}, in = {0.72 * s, -0.42, -0.62}, down = {0, 1, 0};
			double[] r = b > 0 ? in : out, l = b > 0 ? out : in;
			aim(p, RIGHT_ARM, down[0] * (1 - m) + r[0] * m, 1 - m + r[1] * m, r[2] * m - 0.6 * (1 - m) * m);
			aim(p, LEFT_ARM, l[0] * m, 1 - m + l[1] * m, l[2] * m - 0.6 * (1 - m) * m);
			aim(p, RIGHT_LEG, -0.2, 1, 0);
			aim(p, LEFT_LEG, 0.2, 1, 0);
		}
		// the upper body leans and twists around the hips, and takes the head and the arms along
		double[] upper = matrix(bow * RAD, twist * RAD, lean * RAD);
		joint(p, HEAD, upper, 0, 0, side, up);
		joint(p, BODY, upper, 0, 0, side, up);
		joint(p, RIGHT_ARM, upper, -5, 2, side, up);
		joint(p, LEFT_ARM, upper, 5, 2, side, up);
		double[] still = matrix(0, 0, 0);
		joint(p, RIGHT_LEG, still, -1.9, 12, side, up);
		joint(p, LEFT_LEG, still, 1.9, 12, side, up);
		return p;
	}

	private static void turn(float[] p, int part, double x, double y, double z) {
		p[part + 3] = (float) (x * RAD);
		p[part + 4] = (float) (y * RAD);
		p[part + 5] = (float) (z * RAD);
	}

	/** Lets an arm or a leg point in this direction. */
	private static void aim(float[] p, int part, double x, double y, double z) {
		double n = Math.sqrt(x * x + y * y + z * z);
		p[part + 3] = (float) -Math.acos(y / n);
		p[part + 4] = (float) (x * x + z * z < 1e-6 ? 0 : Math.atan2(-x, -z));
		p[part + 5] = 0;
	}

	/** The turns in Minecraft's order: x first, z last. */
	private static double[] matrix(double x, double y, double z) {
		double a = Math.cos(x), b = Math.sin(x), c = Math.cos(y), d = Math.sin(y), e = Math.cos(z), f = Math.sin(z);
		return new double[] {e * c, e * d * b - f * a, e * d * a + f * b, f * c, f * d * b + e * a, f * d * a - e * b, -d, c * b, c * a};
	}

	private static void joint(float[] p, int part, double[] m, double x, double y, double side, double up) {
		double h = y - 12; // from the hips
		p[part] = (float) (m[0] * x + m[1] * h + side);
		p[part + 1] = (float) (m[3] * x + m[4] * h + 12 - up);
		p[part + 2] = (float) (m[6] * x + m[7] * h);
		double[] own = matrix(p[part + 3], p[part + 4], p[part + 5]), all = new double[9];
		for (int i = 0; i < 9; i++) for (int k = 0; k < 3; k++) all[i] += m[i / 3 * 3 + k] * own[k * 3 + i % 3];
		p[part + 3] = (float) Math.atan2(all[7], all[8]);
		p[part + 4] = (float) Math.asin(Math.max(-1, Math.min(1, -all[6])));
		p[part + 5] = (float) Math.atan2(all[3], all[0]);
	}

	/** The sparks of one tick. x, y, z: the player's feet. */
	void sparks(double x, double y, double z, int t) {
		if (id.equals("l")) { // a big L over the head that everyone can read from where they are
			if (t % 3 != 0) return;
			double dx = x - Game.I.camera()[0], dz = z - Game.I.camera()[2], n = Math.max(0.01, Math.sqrt(dx * dx + dz * dz)), rx = -dz / n, rz = dx / n;
			double bob = y + 2.55 + 0.08 * Math.sin(t * 0.25);
			for (int i = 0; i < 6; i++) Game.I.dust(x - rx * 0.28, bob + i * 0.17, z - rz * 0.28, 0xFF3B3B, 0.75f);
			for (int i = 1; i < 4; i++) Game.I.dust(x + rx * (i * 0.18 - 0.28), bob, z + rz * (i * 0.18 - 0.28), 0xFFB02A, 0.75f);
		} else if (id.equals("meditate")) { // two rings turn around the player
			for (int i = 0; i < 2; i++) {
				double a = t * 0.2 + i * Math.PI, h = 0.55 + 0.35 * Math.sin(t * 0.07);
				Game.I.dust(x + Math.cos(a) * 1.05, y + h, z + Math.sin(a) * 1.05, 0xA24BFF, 0.8f);
				Game.I.dust(x + Math.cos(-a) * 0.9, y + 1.9 - h * 0.6, z + Math.sin(-a) * 0.9, 0x38E0FF, 0.7f);
			}
		} else if (id.equals("cheer")) { // confetti
			int[] colors = {0xFFD23F, 0xFF5AA0, 0x5AFF8A, 0x5AA8FF};
			for (int i = 0; i < 2; i++) {
				double a = RANDOM.nextDouble() * Math.PI * 2, r = 0.3 + RANDOM.nextDouble() * 0.7;
				Game.I.dust(x + Math.cos(a) * r, y + 1.6 + RANDOM.nextDouble(), z + Math.sin(a) * r, colors[RANDOM.nextInt(4)], 0.7f);
			}
		} else if (id.equals("groove")) { // lights on the floor in the beat
			if (t % 11 == 0) for (int i = 0; i < 10; i++) {
				double a = i * Math.PI / 5;
				Game.I.dust(x + Math.cos(a) * 0.95, y + 0.1, z + Math.sin(a) * 0.95, t / 11 % 2 == 0 ? 0xFF5AD0 : 0x5AE0FF, 0.9f);
			}
		} else if (t % 22 < 3) for (int i = 0; i < 4; i++) { // dab: a flash when the arms are out
			double a = RANDOM.nextDouble() * Math.PI * 2;
			Game.I.dust(x + Math.cos(a) * 0.85, y + 1.2 + RANDOM.nextDouble(), z + Math.sin(a) * 0.85, 0x5AA8FF, 0.8f);
		}
	}
}
