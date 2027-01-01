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
	/** After the parts and the number that says how much of the pose counts: the sword, and its size. */
	public static final int SWORD = SIZE + 1;
	private static final Random RANDOM = new Random();

	/** The number that tells other players which one it is: the first five fit into three bits, see Emotes. */
	public final int number;
	public final String id, name;
	/** 2 legendary, 1 rare, 0 common. The same groups as in api/launcher/_epyc.js, where the chances of the crate come from. */
	public final int rarity;
	/** How long it goes on, in seconds. */
	public final float seconds;

	Emote(int number, String id, String name, int rarity, float seconds) {
		this.number = number;
		this.id = id;
		this.name = name;
		this.rarity = rarity;
		this.seconds = seconds;
	}

	/** Green, blue and red, for emotes and capes. */
	static final int[] COLORS = {0xFF58E02E, 0xFF2FC8FF, 0xFFFF2B2B};
	static final String[] NAMES = {"Common", "Rare", "Legendary"};

	/** The color of its rarity: green, blue or red. */
	public int color() { return COLORS[rarity]; }

	public String rarityName() { return NAMES[rarity]; }

	private static final double RAD = Math.PI / 180;

	/** From -1 to 1 and back once a second at speed 1, and it stays at the ends for a moment. */
	private static double beat(double t) { return Math.max(-1, Math.min(1, 1.6 * Math.sin(t * 2 * Math.PI))); }

	/** From 0 to 1 while x goes from a to b, softly. */
	private static double ease(double a, double b, double x) {
		double f = Math.max(0, Math.min(1, (x - a) / (b - a)));
		return f * f * (3 - 2 * f);
	}

	private static double[] v(double x, double y, double z) { return new double[] {x, y, z}; }

	private static double[] mix(double[] a, double[] b, double f) { return v(a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f); }

	/** The poses of the robot: the twist of the body, the right arm and the left arm. */
	private static final double[][][] ROBOT = {
		{{0}, {0, 0, -1}, {0, 1, 0}}, {{22}, {0, 0, -1}, {0, 0, -1}}, {{22}, {-1, 0, 0}, {0, 0, -1}}, {{-22}, {-1, 0, 0}, {1, 0, 0}},
		{{-22}, {-0.25, -1, 0}, {0.25, 1, 0}}, {{0}, {-0.25, 1, 0}, {0.25, -1, 0}}, {{0}, {-1, -0.05, 0}, {1, 0.05, 0}}, {{0}, {0, 1, 0}, {0, 0, -1}},
	};

	/** The body after t seconds, and from SWORD on the sword, if this one has one. */
	public float[] pose(double t) {
		float[] p = new float[id.equals("sword") || id.equals("orb") ? SWORD + 7 : SIZE + 1];
		// bow, twist and lean turn the upper body; tip and spin turn all of it around the middle; rh and lh: places the hands reach for
		double up = 0, side = 0, lean = 0, bow = 0, twist = 0, tip = 0, spin = 0;
		double[] head = v(0, 0, 0), ra = v(0, 1, 0), la = v(0, 1, 0), rl = v(0, 1, 0), ll = v(0, 1, 0), rh = null, lh = null;
		double[][] sword = null;
		if (id.equals("l")) {
			// the hand stays at the forehead, and the legs kick out to the sides in turns
			double b = beat(t * 1.25), r = Math.max(0, b), l = Math.max(0, -b), a = 13 * b * RAD;
			up = 3.2 * Math.abs(Math.sin(t * 1.25 * 2 * Math.PI));
			side = -1.6 * b;
			lean = 13 * b;
			bow = -4;
			head = v(6, 10, -6 * b);
			rh = v(-3.2 + 19 * Math.sin(a), 12 - 19 * Math.cos(a), -4.5);
			la = v(0.45 + 0.35 * r, 0.7 - 0.5 * r, -0.65);
			rl = mix(v(-0.12, 1, 0), v(-1, 0.16, -0.25), r);
			ll = mix(v(0.12, 1, 0), v(1, 0.16, -0.25), l);
		} else if (id.equals("meditate")) {
			up = 5 + 1.5 * Math.sin(t * 1.8);
			head = v(10 + 3 * Math.sin(t * 1.8), 0, 0);
			ra = v(-0.35, 0.8, -0.5);
			la = v(0.35, 0.8, -0.5);
			rl = v(0.55, 0.32, -0.8);
			ll = v(-0.55, 0.22, -0.8);
		} else if (id.equals("cheer")) {
			double j = Math.abs(Math.sin(t * 1.25 * Math.PI)), w = 0.22 * Math.sin(t * 5 * Math.PI);
			up = 7 * j;
			head = v(-14, 0, 0);
			ra = v(-0.45 - w, -1, 0);
			la = v(0.45 + w, -1, 0);
			rl = v(-0.35 * j, 1, 0.3 * j);
			ll = v(0.35 * j, 1, -0.2 * j);
		} else if (id.equals("groove")) {
			double b = beat(t / 1.2), f = Math.abs(Math.sin(t / 0.6 * Math.PI));
			up = -0.8 * f;
			side = 1.8 * b;
			lean = 10 * b;
			twist = 16 * b;
			head = v(10 * f, -14 * b, -8 * b);
			ra = v(-0.35, 0.1 - 0.65 * b, -0.8);
			la = v(0.35, 0.1 + 0.65 * b, -0.8);
			rl = v(-0.18 - 0.12 * b, 1, -0.25 * Math.max(0, b));
			ll = v(0.18 - 0.12 * b, 1, -0.25 * Math.max(0, -b));
		} else if (id.equals("sword")) { // a sword falls into the ground; the player pulls it out and lifts it up
			double reach = ease(1.0, 1.5, t), heave = t > 1.5 && t < 3 ? Math.abs(Math.sin((t - 1.5) * 2 * Math.PI)) : 0, free = ease(3.0, 3.45, t), jolt = t > 0.35 ? Math.exp(-(t - 0.35) * 9) : 0;
			double shake = t > 1.5 && t < 3 ? 0.35 * Math.sin(t * 70) : 0;
			bow = (18 * reach - 9 * heave) * (1 - free) - 5 * free;
			head = v(22 * (1 - free) - 24 * free, 0, 0);
			up = 1.6 * jolt - 1.5 * reach * (1 - free) + 5 * Math.sin(Math.PI * ease(3.0, 3.6, t));
			side = shake;
			rl = v(-0.22 - 0.1 * free, 1, -0.3 * reach * (1 - free));
			ll = v(0.22 + 0.1 * free, 1, 0.3 * reach * (1 - free));
			double fall = Math.min(1, t / 0.35);
			double[] stuck = v(shake, 5.5 - 75 * (1 - fall * fall) - 1.6 * heave - 1.2 * ease(1.5, 3, t), -8);
			double[] at = mix(stuck, v(-5 + 0.4 * Math.sin(t * 1.5), -8 - up, -1.5), free);
			double[] way = mix(v(0, 1, 0.12 * heave), v(0.12 + 0.05 * Math.sin(t * 1.5), -1, 0), free);
			if (free > 0 && free < 1) way[2] -= 1.6 * Math.sin(Math.PI * free);
			sword = new double[][] {at, way};
			double[] grip = v(at[0] - side, at[1] + 1.5 * (1 - free) + up, at[2]);
			rh = mix(v(-6, 12, 0), v(grip[0] - 0.6 * (1 - free), grip[1], grip[2]), reach);
			lh = mix(mix(v(6, 12, 0), v(grip[0] + 0.6, grip[1] + 1.2, grip[2]), reach), v(6.5, 11, -1.5), free);
		} else if (id.equals("power")) { // gathers strength, then lets it out and floats
			double load = ease(0, 0.6, t), out = ease(2.6, 2.85, t), down = ease(7.3, 7.9, t), shake = (1 - out) * load * (0.15 + 0.2 * t) * Math.sin(t * 80);
			up = -2.6 * load * (1 - out) + (11 + 1.2 * Math.sin(t * 2.4)) * ease(2.6, 3.3, t) * (1 - down);
			side = shake;
			bow = 16 * load * (1 - out) - 8 * out * (1 - down);
			head = v(18 * load * (1 - out) - 26 * out * (1 - down), 0, 0);
			ra = mix(v(-0.45, 0.9, 0.35), v(-1, -0.42 + 0.08 * Math.sin(t * 2.4), 0.12), out * (1 - down));
			la = v(-ra[0], ra[1], ra[2]);
			rl = mix(v(-0.35 * load, 1, 0), v(-0.22, 1, 0.12), out);
			ll = mix(v(0.35 * load, 1, 0), v(0.08, 0.9, -0.45), out * (1 - down));
			spin = 360 * ease(3.2, 7.2, t);
		} else if (id.equals("guitar")) { // plays a guitar that isn't there, with a big swing of the arm now and then
			double b = Math.sin(t * 2.5 * Math.PI), bar = t % 3.2, big = bar > 2.2 ? Math.sin(Math.PI * (bar - 2.2)) : 0, jump = Math.abs(Math.sin(t * 2.5 * Math.PI));
			bow = -9 + 3 * b;
			lean = 6 * Math.sin(t * 1.25 * Math.PI);
			up = 0.5 * jump + 6 * big;
			head = v(16 * jump - 8, 12, 8 * b);
			lh = v(9.5 - 1.5 * Math.abs(Math.sin(t * 1.7)), 3.5, -6);
			rh = v(-1.5, 9.5 + 2.4 * Math.sin(t * 10 * Math.PI), -5.5);
			if (bar > 2.2) { // the big swing
				double a = (bar - 2.2) * 4 * Math.PI;
				ra = v(-0.9 * Math.abs(Math.cos(a)) - 0.2, -Math.sin(a), -0.45);
				rh = null;
			}
			rl = v(-0.42, 1, 0.15 + 0.5 * big);
			ll = v(0.42, 1, -0.15 - 0.6 * big);
		} else if (id.equals("flip")) { // a backward somersault, and arms up for the applause
			double c = t % 2, low = ease(0, 0.3, c) * (1 - ease(0.3, 0.42, c)) + 0.8 * ease(0.98, 1.05, c) * (1 - ease(1.05, 1.35, c)), f = Math.max(0, Math.min(1, (c - 0.36) / 0.66)), air = Math.sin(Math.PI * f), show = ease(1.15, 1.4, c) * (1 - ease(1.85, 2, c));
			up = -3.4 * low + 21 * air;
			tip = -360 * ease(0.4, 1.0, c);
			bow = 22 * low;
			head = v(-16 * show, 0, 0);
			double tuck = ease(0.05, 0.35, f) * (1 - ease(0.65, 0.95, f));
			ra = mix(mix(v(-0.15, 1, 0.75 * low), v(-0.1, 0.5, -0.9), tuck), v(-0.6, -1, 0), show);
			la = v(-ra[0], ra[1], ra[2]);
			rl = v(-0.12 - 0.12 * show, 1 - 0.75 * tuck, -1.0 * tuck - 0.45 * low);
			ll = v(0.12 + 0.12 * show, 1 - 0.75 * tuck, -1.0 * tuck + 0.45 * low);
		} else if (id.equals("headspin")) { // turns on the head, legs in the air
			double on = ease(0.1, 0.7, t) * (1 - ease(5.7, 6.3, t)), w = Math.sin(t * 2.5 * Math.PI);
			tip = 180 * on;
			spin = 360 * 6 * ease(0.5, 6.0, t);
			up = 8 * on + 5 * Math.sin(Math.PI * on);
			ra = mix(v(-0.2, 1, 0), v(-0.8, -0.95, -0.2), on);
			la = mix(v(0.2, 1, 0), v(0.8, -0.95, 0.2), on);
			rl = v(-0.1 - on * (0.65 + 0.3 * w), 1, 0.55 * w * on);
			ll = v(0.1 + on * (0.65 - 0.3 * w), 1, -0.55 * w * on);
		} else if (id.equals("kick")) { // squats with crossed arms, and the legs kick forward in turns
			double b = Math.sin(t * 2.5 * Math.PI), r = Math.max(0, Math.min(1, 1.8 * b)), l = Math.max(0, Math.min(1, -1.8 * b)), low = ease(0, 0.4, t);
			up = (-5.5 + 2.6 * Math.abs(Math.cos(t * 2.5 * Math.PI))) * low;
			bow = 6;
			lean = 3 * b;
			head = v(-6, 0, -4 * b);
			rh = v(3.4, 5.5, -5.2);
			lh = v(-3.4, 7, -6);
			rl = mix(v(-0.35, 0.62, 0.75 * low), v(-0.12, 0.42, -1), r * low);
			ll = mix(v(0.35, 0.62, 0.75 * low), v(0.12, 0.42, -1), l * low);
		} else if (id.equals("robot")) { // stops hard after every move
			int k = (int) Math.floor(t * 2.5), was = (k + 7) % 8, is = k % 8;
			double f = ease(0, 0.3, t * 2.5 - k);
			twist = ROBOT[was][0][0] + (ROBOT[is][0][0] - ROBOT[was][0][0]) * f;
			ra = mix(mix(ROBOT[was][1], ROBOT[is][1], f), v(-0.02, 0.02, 0), 1e-3);
			la = mix(mix(ROBOT[was][2], ROBOT[is][2], f), v(0.02, 0.02, 0), 1e-3);
			double n = (k % 2 == 1 ? 1 : -1) * (2 * f - 1);
			head = v(0, 26 * n, 0);
			up = -0.5 * (1 - f);
			rl = v(-0.1, 1, -0.22 * Math.max(0, n));
			ll = v(0.1, 1, -0.22 * Math.max(0, -n));
		} else if (id.equals("laugh")) { // holds the belly, points, and slaps the knee
			double ha = Math.sin(t / 0.15 * Math.PI), low = ease(2.4, 2.9, t) * (1 - ease(4.6, 5.1, t));
			bow = -13 * (1 - low) + 30 * low + 3.5 * ha;
			up = 0.5 * Math.abs(ha) - 0.6 * low;
			head = v(-14 * (1 - low) + 10 * low + 5 * ha, 0, 5 * Math.sin(t * 3));
			lh = v(1.5, 9, -4.6);
			rh = mix(v(-6, 1.5 + 0.7 * ha, -11), v(-3.4, 13.5 + 2.2 * Math.max(0, ha), -6.5), low);
			rl = v(-0.16, 1, -0.28 * low);
			ll = v(0.16, 1, 0.12 * low);
		} else if (id.equals("clap")) { // claps over the head at the end of every bar
			double o = 0.5 + 0.5 * Math.cos(t * 5 * Math.PI), high = ease(3.0, 3.4, t) * (1 - ease(5.4, 5.8, t));
			double y = 6.5 * (1 - high) - 7 * high, z = -8 * (1 - high) - 2 * high;
			up = (0.4 + 2.2 * high) * Math.abs(Math.sin(t * 2.5 * Math.PI));
			head = v(6 * (1 - o) - 16 * high, 0, 4 * Math.sin(t * 2.5 * Math.PI));
			lean = 3 * Math.sin(t * 2.5 * Math.PI);
			rh = v(-0.9 - 5 * o, y, z);
			lh = v(0.9 + 5 * o, y, z);
			rl = v(-0.14, 1, 0);
			ll = v(0.14, 1, 0);
		} else if (id.equals("wave")) { // says hello
			double w = Math.sin(t / 0.3 * Math.PI);
			ra = v(-0.62 - 0.42 * w, -1, -0.12);
			la = v(0.22, 1, 0);
			lean = -4;
			twist = 5 * Math.sin(t / 0.6 * Math.PI);
			head = v(-3, 0, 9 + 2 * w);
			up = 0.7 * Math.abs(Math.sin(t / 0.6 * Math.PI));
			rl = v(-0.1, 1, 0);
			ll = v(0.12, 1, 0);
		} else if (id.equals("orb")) { // lifts a ball of light over the head until it flies up and bursts
			double on = ease(0.2, 1.1, t), go = ease(5.5, 5.7, t), down = ease(6.9, 7.6, t), shake = on * (1 - go) * ease(1, 5, t) * 0.5 * Math.sin(t * 60);
			double[] o = orb(t);
			up = -2.5 * ease(5.1, 5.45, t) * (1 - go) + (3 + Math.sin(t * 3)) * on * (1 - ease(5.0, 5.4, t)) + 6 * Math.sin(Math.PI * ease(5.5, 6.2, t));
			side = shake;
			bow = -6 * on * (1 - down);
			head = v(-24 * on * (1 - down), 0, 0);
			ra = mix(v(-0.15, 1, 0), v(-0.3 - 0.045 * (o == null ? 7 : o[1]), -1, -0.05), on * (1 - down));
			la = v(-ra[0], ra[1], ra[2]);
			rl = v(-0.16 - 0.1 * on, 1, 0.12 * on);
			ll = v(0.12, 1, -0.2 * on * (1 - go));
		} else if (id.equals("brush")) { // dusts off one shoulder, then the other
			int n = (int) Math.floor(t / 1.5), s = n % 2 == 1 ? -1 : 1;
			double c = t / 1.5 - n, on = ease(0.05, 0.25, c) * (1 - ease(0.82, 0.98, c)), w = Math.sin(c * 1.5 * 5 * Math.PI) * on;
			double[] hand = mix(v(-s * 6.5, 11, -1), v(s * (5.2 + 2.2 * w), 0.2 - 0.7 * Math.abs(w), -4.2), on);
			twist = -8 * s * on;
			lean = -5 * s * on;
			head = v(10 * on, -38 * s * on, 0);
			up = 0.5 * Math.abs(w);
			if (s > 0) {
				rh = hand;
				la = v(0.35, 1, 0.1);
			} else {
				lh = hand;
				ra = v(-0.35, 1, 0.1);
			}
			rl = v(-0.2, 1, 0);
			ll = v(0.2, 1, 0);
		} else if (id.equals("moonwalk")) { // glides backwards without moving, a hand at the hat
			double b = Math.sin(t * 1.25 * Math.PI * 2), c = Math.cos(t * 1.25 * Math.PI * 2), sway = Math.sin(t * 1.25 * Math.PI);
			bow = 9;
			side = 1.6 * sway;
			up = -0.9 * Math.abs(b);
			head = v(14, 8 * sway, 0);
			twist = 7 * b;
			rh = v(-2.6, -5.5, -7.5);
			la = v(0.3, 1, 0.55 * b);
			rl = v(-0.06, 1 - 0.22 * Math.max(0, c), 0.62 * b - 0.05);
			ll = v(0.06, 1 - 0.22 * Math.max(0, -c), -0.62 * b - 0.05);
		} else if (id.equals("shiver")) { // so cold
			double z = Math.sin(t * 52), big = 0.5 + 0.5 * Math.sin(t * 2.2);
			side = 0.28 * z * (0.6 + big);
			bow = 13 + 4 * big;
			twist = 2.5 * z;
			head = v(16 + 3 * big, 5 * z, 0);
			up = -0.7;
			rh = v(3.6, 5.4 + 0.5 * z, -5);
			lh = v(-3.6, 7.6 - 0.5 * z, -5.6);
			rl = v(0.1, 1, -0.1 + 0.05 * z);
			ll = v(-0.1, 1, -0.1 - 0.05 * z);
		} else if (id.equals("sneak")) { // on tiptoe, looking around
			double q = Math.sin(t * 1.1 * Math.PI), r = Math.max(0, q), l = Math.max(0, -q), look = Math.sin(t * 1.9);
			bow = 24;
			up = 0.9 * Math.abs(q) - 1;
			side = 1.3 * q;
			head = v(-16, 38 * look, 4 * look);
			rh = v(-2.6, 5 - 1.2 * r, -9);
			lh = v(2.6, 5 - 1.2 * l, -9);
			rl = v(-0.1, 1 - 0.35 * r, -0.9 * r + 0.18 * l);
			ll = v(0.1, 1 - 0.35 * l, -0.9 * l + 0.18 * r);
		} else if (id.equals("salute")) { // stamps a foot, then the hand goes to the forehead
			double stamp = Math.sin(Math.PI * ease(0, 0.45, t)), on = ease(0.55, 0.75, t) * (1 - ease(3.9, 4.2, t));
			head = v(-5 * on, 0, 0);
			up = 0.3 * on;
			rh = mix(v(-6, 12, 0), v(-4.2, -5.6, -4.2), on);
			la = v(0.06, 1, 0);
			rl = v(-0.06, 1 - 0.45 * stamp, -0.9 * stamp);
			ll = v(0.06, 1, 0);
		} else { // dab: to one side, then to the other
			double b = beat(t / 2.4), s = b > 0 ? 1 : -1, m = Math.abs(b);
			double[] out = v(0.86 * s, -0.55, 0.05), into = v(0.72 * s, -0.42, -0.62);
			lean = 9 * b;
			up = -0.7 * m;
			head = v(34 * m, 28 * b, 0);
			ra = mix(v(0, 1, 0), b > 0 ? into : out, m);
			la = mix(v(0, 1, 0), b > 0 ? out : into, m);
			ra[2] -= 0.6 * (1 - m) * m; // the arms swing past the front
			la[2] -= 0.6 * (1 - m) * m;
			rl = v(-0.2, 1, 0);
			ll = v(0.2, 1, 0);
		}
		double[] upper = matrix(bow * RAD, twist * RAD, lean * RAD), still = matrix(0, 0, 0), all = times(matrix(0, spin * RAD, 0), matrix(tip * RAD, 0, 0));
		joint(p, HEAD, all, upper, v(0, 0, 0), matrix(head[0] * RAD, head[1] * RAD, head[2] * RAD), null, side, up);
		joint(p, BODY, all, upper, v(0, 0, 0), still, null, side, up);
		joint(p, RIGHT_ARM, all, upper, v(-5, 2, 0), aim(ra), rh, side, up);
		joint(p, LEFT_ARM, all, upper, v(5, 2, 0), aim(la), lh, side, up);
		joint(p, RIGHT_LEG, all, still, v(-1.9, 12, 0), aim(rl), null, side, up);
		joint(p, LEFT_LEG, all, still, v(1.9, 12, 0), aim(ll), null, side, up);
		if (id.equals("orb")) star(p, t);
		if (sword != null) hold(p, sword[0], sword[1], 1.5 * ease(0, 0.05, t) * (1 - ease(8.7, 8.95, t)));
		return p;
	}

	/** Where the sword of a pose has its end and its tip: x, y, z and x, y, z. For the figures in the menu. */
	public static double[] blade(float[] p) {
		double[] h = Game.I.swordHold(), m = matrix(p[SWORD + 3], p[SWORD + 4], p[SWORD + 5]);
		double k = p[SWORD + 6], bz = -Math.sqrt(1 - h[3] * h[3]);
		double[] end = times(m, h[0] * k, h[1] * k, h[2] * k), way = times(m, 0, h[3], bz);
		double x = p[SWORD] + end[0], y = p[SWORD + 1] + end[1], z = p[SWORD + 2] + end[2];
		return new double[] {x, y, z, x + way[0] * 15.4 * k, y + way[1] * 15.4 * k, z + way[2] * 15.4 * k};
	}

	/** The ball of light of Star Orb: how far its middle is above the ground and its size, in sixteenths of a block, or null. */
	public static double[] orb(double t) {
		if (t < 1.1 || t > 6.15) return null;
		double r = 8 * ease(0.9, 4.6, t) + 0.5 * Math.sin(t * 12), fly = Math.max(0, t - 5.55);
		return new double[] {38 + r * 0.8 + 90 * fly * fly + 24 * fly, Math.max(0.5, r)};
	}

	/** The star inside that ball. It is an item like the sword, so it also shows where sparks don't. */
	private static void star(float[] p, double t) {
		double[] o = orb(t);
		p[SWORD + 6] = 0;
		if (o == null) return;
		double[] h = Game.I.starHold(), a = frame(h[3], h[4], h[5], h[6], h[7], h[8]), b = frame(Math.sin(t * 2.6), 0, -Math.cos(t * 2.6), 0, -1, 0), all = new double[9];
		for (int i = 0; i < 9; i++) for (int k = 0; k < 3; k++) all[i] += b[i / 3 * 3 + k] * a[i % 3 * 3 + k];
		double player = 0.9375, scale = o[1] * 2.7 / 16 / h[9] / player; // players are drawn a little smaller than their model
		double[] g = times(all, h[0] * scale, h[1] * scale, h[2] * scale);
		p[SWORD] = (float) -g[0];
		p[SWORD + 1] = (float) (24 - o[0] / player - g[1]);
		p[SWORD + 2] = (float) -g[2];
		angles(p, SWORD, all);
		p[SWORD + 6] = (float) scale;
	}

	/** The directions of something flat as columns: where it faces, its top, and both crossed. */
	private static double[] frame(double nx, double ny, double nz, double ux, double uy, double uz) {
		return new double[] {nx, ux, ny * uz - nz * uy, ny, uy, nz * ux - nx * uz, nz, uz, nx * uy - ny * ux};
	}

	/** How to turn an arm or a leg so that it points in this direction. */
	private static double[] aim(double[] d) {
		double n = Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]);
		return matrix(-Math.acos(d[1] / n), d[0] * d[0] + d[2] * d[2] < 1e-6 ? 0 : Math.atan2(-d[0], -d[2]), 0);
	}

	public static double[] times(double[] a, double[] b) {
		double[] m = new double[9];
		for (int i = 0; i < 9; i++) for (int k = 0; k < 3; k++) m[i] += a[i / 3 * 3 + k] * b[k * 3 + i % 3];
		return m;
	}

	public static double[] times(double[] m, double x, double y, double z) {
		return v(m[0] * x + m[1] * y + m[2] * z, m[3] * x + m[4] * y + m[5] * z, m[6] * x + m[7] * y + m[8] * z);
	}

	/**
	 * Moves the sword so that its grip is at this place and the blade points in this direction, flat side to the front.
	 * Minecraft draws the item as if it was in the right hand of an arm with these numbers.
	 */
	private static void hold(float[] p, double[] at, double[] way, double scale) {
		double[] h = Game.I.swordHold();
		double n = Math.sqrt(way[0] * way[0] + way[1] * way[1] + way[2] * way[2]), l = Math.hypot(way[1], way[0]);
		double[] d = v(way[0] / n, way[1] / n, way[2] / n);
		// the item's own directions: along the blade, and across its flat side (x)
		double by = h[3], bz = -Math.sqrt(1 - by * by);
		double[] own = {0, by, bz, 1, 0, 0, 0, bz, -by}; // rows: blade, flat side, and both crossed
		double fx = 0, fy = 0, fz = 1, dot = d[2];
		if (l > 0.05) { // the flat side to the front, straight to the blade
			fx = -dot * d[0];
			fy = -dot * d[1];
			fz = 1 - dot * d[2];
			double m = Math.sqrt(fx * fx + fy * fy + fz * fz);
			fx /= m;
			fy /= m;
			fz /= m;
		} else {
			fz = 0;
			fx = 1;
		}
		double[] to = {d[0], fx, d[1] * fz - d[2] * fy, d[1], fy, d[2] * fx - d[0] * fz, d[2], fz, d[0] * fy - d[1] * fx};
		double[] all = times(to, own), g = times(all, h[0] * scale, h[1] * scale, h[2] * scale);
		for (int i = 0; i < 3; i++) p[SWORD + i] = (float) (at[i] - g[i]);
		angles(p, SWORD, all);
		p[SWORD + 6] = (float) scale;
	}

	/** The turns in Minecraft's order: x first, z last. */
	public static double[] matrix(double x, double y, double z) {
		double a = Math.cos(x), b = Math.sin(x), c = Math.cos(y), d = Math.sin(y), e = Math.cos(z), f = Math.sin(z);
		return new double[] {e * c, e * d * b - f * a, e * d * a + f * b, f * c, f * d * b + e * a, f * d * a - e * b, -d, c * b, c * a};
	}

	/** Puts a part where the body has it. own: how it is turned itself, or to: the place it points at. */
	private static void joint(float[] p, int part, double[] all, double[] m, double[] at, double[] own, double[] to, double side, double up) {
		double[] j = times(m, at[0], at[1] - 12, 0); // from the hips
		double[] turned = to == null ? times(m, own) : aim(v(to[0] - j[0], to[1] - j[1] - 12, to[2] - j[2]));
		j = times(all, j[0], j[1], j[2]);
		p[part] = (float) (j[0] + side);
		p[part + 1] = (float) (j[1] + 12 - up);
		p[part + 2] = (float) j[2];
		angles(p, part, times(all, turned));
	}

	private static void angles(float[] p, int part, double[] m) {
		boolean edge = Math.abs(m[6]) > 0.99999; // turned by 90 degrees, x and z do the same
		p[part + 3] = (float) (edge ? 0 : Math.atan2(m[7], m[8]));
		p[part + 4] = (float) Math.asin(Math.max(-1, Math.min(1, -m[6])));
		p[part + 5] = (float) (edge ? Math.atan2(-m[1], m[4]) : Math.atan2(m[3], m[0]));
	}

	/** One spark at this place seen from the player: to their right, up, and in front of them, in blocks. */
	private static void spark(double[] at, double right, double up, double front, int rgb, float size) {
		double a = at[3] * RAD, s = Math.sin(a), c = Math.cos(a);
		Game.I.dust(at[0] - c * right - s * front, at[1] + up, at[2] - s * right + c * front, rgb, size);
	}

	private static double random(double from, double to) { return from + RANDOM.nextDouble() * (to - from); }

	/** A ring of n sparks around a place in front of the player. */
	private static void ring(double[] at, double front, double up, double r, int n, double turn, int rgb, float size) {
		for (int i = 0; i < n; i++) spark(at, Math.cos(turn + i * 2 * Math.PI / n) * r, up, front + Math.sin(turn + i * 2 * Math.PI / n) * r, rgb, size);
	}

	/** The sparks of one tick. at: the player's feet, and where the body looks. t: ticks since the emote began. */
	void sparks(double[] at, int t) {
		double x = at[0], y = at[1], z = at[2];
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
			if (t % 12 == 0) for (int i = 0; i < 10; i++) {
				double a = i * Math.PI / 5;
				Game.I.dust(x + Math.cos(a) * 0.95, y + 0.1, z + Math.sin(a) * 0.95, t / 12 % 2 == 0 ? 0xFF5AD0 : 0x5AE0FF, 0.9f);
			}
		} else if (id.equals("sword")) {
			if (t >= 7 && t < 11) ring(at, 0.5, 0.08, 0.35 + (t - 7) * 0.4, 14, t, t % 2 == 0 ? 0x5AF0FF : 0xFFFFFF, 1.1f); // it hits the ground
			else if (t > 28 && t < 60) for (int i = 0; i < 2; i++) spark(at, random(-0.3, 0.3), random(0.05, 0.3), 0.5 + random(-0.3, 0.3), i == 0 ? 0xFFC24B : 0x5AF0FF, 0.7f); // it is stuck
			else if (t >= 60 && t < 68) { // it comes out
				ring(at, 0, 0.1, 0.4 + (t - 60) * 0.25, 12, t * 0.3, 0x5AF0FF, 1);
				for (int i = 0; i < 4; i++) spark(at, 0.31, 1.6 + (t - 60) * 0.35 + i * 0.09, 0.1, 0xFFFFFF, 0.9f);
			} else if (t >= 68) { // light around the blade, and a crown of light over it
				for (int i = 0; i < 2; i++) {
					double h = (t * 0.05 + i * 0.5) % 1, a = t * 0.5 + i * Math.PI;
					spark(at, 0.31 + Math.cos(a) * 0.22, 2.2 + h * 1.5, 0.1 + Math.sin(a) * 0.22, i == 0 ? 0x5AF0FF : 0xFFE9A8, 0.8f);
				}
				if (t % 24 == 0) ring(at, 0, 0.1, 1.1, 16, t, 0x5AF0FF, 0.9f);
				if (t % 3 == 0) spark(at, random(-1, 1), random(0.2, 2.6), random(-1, 1), 0xFFE9A8, 0.6f);
			}
		} else if (id.equals("power")) {
			if (t < 52) { // strength rises from the ground, more and more of it
				for (int i = 0; i < 1 + t / 13; i++) {
					double a = random(0, Math.PI * 2), r = random(0.55, 0.95);
					spark(at, Math.cos(a) * r, random(0.05, 0.4 + t * 0.035), Math.sin(a) * r, i % 2 == 0 ? 0xFFD21F : 0xFF8A1F, 0.7f + t * 0.01f);
				}
			} else if (t < 60) { // and bursts out
				ring(at, 0, 1.1, 0.5 + (t - 52) * 0.4, 18, t, 0xFFF3B0, 1.2f);
				ring(at, 0, 0.1, 0.5 + (t - 52) * 0.3, 12, t, 0xFF8A1F, 1.1f);
			} else for (int i = 0; i < 3; i++) { // two rings cross while the player floats
				double a = t * 0.35 + i * Math.PI * 2 / 3;
				spark(at, Math.cos(a) * 1.05, 1.5 + Math.sin(a) * 0.55, Math.sin(a) * 0.9, 0xFFD21F, 0.9f);
				spark(at, Math.cos(-a) * 1.05, 1.5 + Math.sin(a) * 0.55, Math.sin(-a) * 0.9, 0xFF8A1F, 0.8f);
			}
		} else if (id.equals("guitar")) { // notes fly off the strings, fire on the big swing
			if (t % 4 == 0) spark(at, random(-0.5, 0.2), random(0.7, 1.1), 0.45, RANDOM.nextBoolean() ? 0xFF5A3C : 0xFFD23F, 0.8f);
			if (t % 64 >= 44) for (int i = 0; i < 4; i++) {
				double a = random(0, Math.PI * 2);
				spark(at, Math.cos(a) * 0.8, random(0.05, 0.9), Math.sin(a) * 0.8, i % 2 == 0 ? 0xFF3B1F : 0xFFA01F, 1.1f);
			}
		} else if (id.equals("flip")) {
			int c = t % 40;
			if (c >= 8 && c < 20) for (int i = 0; i < 3; i++) spark(at, random(-0.3, 0.3), 0.9 + 1.3 * Math.sin((c - 7) / 13.0 * Math.PI) + random(-0.3, 0.3), 0, i % 2 == 0 ? 0xFF5AE0 : 0x5AE0FF, 0.9f);
			else if (c == 20 || c == 21) ring(at, 0, 0.08, 0.6 + (c - 20) * 0.35, 12, c, 0xFF5AE0, 1);
		} else if (id.equals("headspin")) {
			if (t > 14 && t < 116) for (int i = 0; i < 3; i++) {
				double a = t * 0.75 + i * Math.PI * 2 / 3;
				spark(at, Math.cos(a) * 0.95, 0.12, Math.sin(a) * 0.95, 0x4BFFB0, 0.8f);
				if (i == t % 3) spark(at, Math.cos(-a) * 0.7, 1.9, Math.sin(-a) * 0.7, 0xFFE45A, 0.7f);
			}
		} else if (id.equals("kick")) {
			if (t % 8 == 4) for (int i = 0; i < 5; i++) spark(at, (t % 16 < 8 ? 0.15 : -0.15) + random(-0.15, 0.15), random(0.5, 0.8), 0.85, 0xFF9A3F, 0.8f);
		} else if (id.equals("robot")) {
			if (t % 8 == 0) for (int i = -1; i < 2; i += 2) for (int k = 0; k < 3; k++) spark(at, i * 0.45, 1.5 + random(-0.1, 0.1), random(-0.2, 0.2), k == 0 ? 0xFFFFFF : 0x8AC4FF, 0.7f);
		} else if (id.equals("laugh")) {
			if (t % 6 == 0) spark(at, random(-0.6, 0.6), 1.9 + random(0, 0.4), random(-0.3, 0.3), 0xFFE45A, 0.8f);
		} else if (id.equals("clap")) {
			boolean high = t > 64 && t < 112;
			if (t % 8 == 4) for (int i = 0; i < 6; i++) spark(at, random(-0.3, 0.3), (high ? 2.1 : 1.1) + random(-0.2, 0.25), high ? 0.15 : 0.6, i % 2 == 0 ? 0xFFB02A : 0xFFF0C0, 0.8f);
		} else if (id.equals("wave")) {
			if (t % 4 == 0) spark(at, 0.6 + random(-0.2, 0.2), 2.05 + random(-0.1, 0.2), 0.1, RANDOM.nextBoolean() ? 0x5AFF8A : 0xFFFFFF, 0.7f);
		} else if (id.equals("orb")) {
			double[] o = orb(t / 20.0);
			if (o != null) { // sparks around the star, and two rings that cross around it
				double y0 = o[0] / 16, r = o[1] / 16;
				int n = 1 + (int) (o[1] * 0.5);
				for (int i = 0; i < n; i++) { // evenly over the ball
					double h = 1 - 2 * ((i + 0.5) / n), far = r * 1.35, w = Math.sqrt(1 - h * h) * far, a = i * 2.39996 + t * 0.35;
					spark(at, Math.cos(a) * w, y0 + h * far, Math.sin(a) * w, i % 3 == 0 ? 0xFFFFFF : 0xFF4DE1, 0.9f);
				}
				for (int i = 0; i < 2; i++) {
					double a = t * 0.55 + i * Math.PI, big = r * 1.6;
					spark(at, Math.cos(a) * big, y0 + Math.sin(a) * big * 0.5, Math.sin(a) * big * 0.85, 0x8FEFFF, 0.8f);
					spark(at, Math.cos(-a) * big, y0 + Math.sin(a) * big * 0.5, Math.sin(-a) * big * 0.85, 0xB06BFF, 0.8f);
				}
			} else if (t < 22) for (int i = 0; i < 2; i++) { // light comes together over the head
				double a = random(0, Math.PI * 2), r = 1.1 * (1 - t / 24.0);
				spark(at, Math.cos(a) * r, 2.4, Math.sin(a) * r, 0xFF4DE1, 0.8f);
			} else if (t >= 124 && t < 132) { // and bursts high above
				double r = 0.5 + (t - 124) * 0.38;
				ring(at, 0, 5.6, r, 16, t, 0xFF4DE1, 1.2f);
				for (int i = 0; i < 6; i++) spark(at, random(-r, r), 5.6 + random(-r, r), random(-r, r), i % 2 == 0 ? 0xFFFFFF : 0x8FEFFF, 1);
			} else if (t >= 132 && t % 2 == 0) spark(at, random(-1.6, 1.6), random(2, 5), random(-1.6, 1.6), 0xFFC6F6, 0.7f);
		} else if (id.equals("brush")) { // dust off the shoulder
			if (t % 30 > 6 && t % 30 < 25 && t % 4 == 0) for (int i = 0; i < 2; i++) spark(at, (t / 30 % 2 == 0 ? -1 : 1) * random(0.35, 0.6), 1.5 + random(-0.05, 0.15), random(0, 0.3), i == 0 ? 0xFFE9A8 : 0xFFFFFF, 0.6f);
		} else if (id.equals("moonwalk")) { // light under the shoes
			if (t % 4 == 0) spark(at, random(-0.3, 0.3), 0.06, random(-0.4, 0.5), t % 8 == 0 ? 0x5AE0FF : 0xFFFFFF, 0.8f);
			if (t % 16 == 0) ring(at, 0, 0.06, 0.8, 10, t, 0x5AE0FF, 0.7f);
		} else if (id.equals("shiver")) { // snow
			if (t % 2 == 0) spark(at, random(-0.8, 0.8), random(1.4, 2.5), random(-0.8, 0.8), RANDOM.nextBoolean() ? 0xFFFFFF : 0xA8E4FF, 0.7f);
		} else if (id.equals("sneak")) {
			if (t % 18 == 9) for (int i = 0; i < 4; i++) spark(at, random(-0.25, 0.25), 0.06, 0.3 + random(-0.1, 0.2), 0x9A96B0, 0.6f);
		} else if (id.equals("salute")) {
			if (t == 9) ring(at, 0.1, 0.06, 0.5, 10, 0, 0xC8C8D0, 0.7f); // the stamp
			else if (t > 14 && t < 80 && t % 6 == 0) spark(at, 0.3, 1.9 + random(0, 0.2), 0.3, 0xFFD23F, 0.7f);
		} else if (t % 24 > 3 && t % 24 < 8) for (int i = 0; i < 4; i++) { // dab: a flash when the arms are out
			double a = RANDOM.nextDouble() * Math.PI * 2;
			Game.I.dust(x + Math.cos(a) * 0.85, y + 1.2 + RANDOM.nextDouble(), z + Math.sin(a) * 0.85, 0x5AA8FF, 0.8f);
		}
	}
}
