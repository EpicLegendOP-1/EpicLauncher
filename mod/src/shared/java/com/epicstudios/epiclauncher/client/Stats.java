package com.epicstudios.epiclauncher.client;

import com.epicstudios.epiclauncher.client.rewind.Playback;
import com.epicstudios.epiclauncher.client.rewind.Seen;

/** Live numbers the HUD mods share: clicks, combo, reach, server ticks. Filled in by the mixins. */
public final class Stats {
	private static final long[] LEFT = new long[64];
	private static final long[] RIGHT = new long[64];
	private static int leftPos, rightPos;

	public static int combo;
	public static long lastComboMs;
	public static double lastReach = -1;
	public static long lastReachMs;
	public static long sessionStart = System.currentTimeMillis();

	private static final double[] TPS = new double[6];
	private static int tpsCount;
	private static long lastTimeNs, lastGameTime;

	/** Clicks since joining. */
	public static int leftClicks, rightClicks;
	/** Since joining. */
	public static int jumps, deaths;
	public static double distance;
	private static boolean ground, dead;
	/** When the player last moved or looked around. */
	public static long lastInputMs = System.currentTimeMillis();
	private static float lastYaw, lastPitch;

	/** Follows the player, 20 times a second. True in the tick the player dies. */
	public static boolean follow(Game g) {
		boolean on = g.onGround();
		if (ground && !on && g.dy() > 0.3) jumps++;
		ground = on;
		double moved = Math.sqrt(g.dx() * g.dx() + g.dz() * g.dz());
		if (moved < 20) distance += moved; // more than that was a teleport
		if (moved > 0.01 || g.yaw() != lastYaw || g.pitch() != lastPitch || g.attack().down() || g.screen() != null) lastInputMs = System.currentTimeMillis();
		lastYaw = g.yaw();
		lastPitch = g.pitch();
		boolean d = g.health() <= 0, died = d && !dead;
		dead = d;
		if (died) deaths++;
		return died;
	}

	/** True while this key is held; in a replay, while it was held then. "bit" is its place in Sample.flags, 16 and 17 are the mouse buttons. */
	public static boolean held(int bit, Key k) {
		Playback r = Playback.active();
		return r == null ? k.down() : r.held(bit);
	}

	private static final long[] FRAMES = new long[1024];
	private static final long[] WORST = new long[10];
	private static int framePos;
	private static long lastFrameNs;

	private Stats() {}

	/** Called once per drawn frame while a mod needs frame times. */
	public static void frame() {
		long now = System.nanoTime();
		if (lastFrameNs != 0) FRAMES[framePos++ & 1023] = now - lastFrameNs;
		lastFrameNs = now;
	}

	/** The time one of the last frames took, in milliseconds; 0 is the newest. */
	public static float frameMs(int back) {
		if (Seen.now != null) return 1000 / Math.max(1, Seen.now[Seen.FPS]);
		return back >= framePos || back > 1023 ? 0 : FRAMES[framePos - 1 - back & 1023] / 1e6f;
	}

	/** FPS of the slowest 1% of the last thousand frames. */
	public static int onePercentLow() {
		if (Seen.now != null) return (int) Seen.now[Seen.LOW];
		int n = Math.min(framePos, 1000);
		if (n < 100) return 0;
		int worst = Math.max(1, n / 100);
		// Track only the slowest 1% (at most 10 frames) in place, avoiding an 8 KB allocation and full sort every update.
		int filled = 0;
		long minWorst = Long.MAX_VALUE;
		int minIdx = 0;
		for (int i = 0; i < n; i++) {
			long t = FRAMES[framePos - 1 - i & 1023];
			if (filled < worst) {
				WORST[filled] = t;
				if (t < minWorst) {
					minWorst = t;
					minIdx = filled;
				}
				filled++;
			} else if (t > minWorst) {
				WORST[minIdx] = t;
				minWorst = WORST[0];
				minIdx = 0;
				for (int j = 1; j < worst; j++) {
					if (WORST[j] < minWorst) {
						minWorst = WORST[j];
						minIdx = j;
					}
				}
			}
		}
		long sum = 0;
		for (int i = 0; i < worst; i++) sum += WORST[i];
		return (int) (1e9 * worst / Math.max(1, sum));
	}

	public static void click(boolean right) {
		long now = System.currentTimeMillis();
		if (right) {
			RIGHT[rightPos++ & 63] = now;
			rightClicks++;
		} else {
			LEFT[leftPos++ & 63] = now;
			leftClicks++;
		}
	}

	public static int cps(boolean right) {
		if (Seen.now != null) return (int) Seen.now[right ? Seen.CPS_RIGHT : Seen.CPS_LEFT];
		long from = System.currentTimeMillis() - 1000;
		int n = 0;
		for (long t : right ? RIGHT : LEFT) if (t > from) n++;
		return n;
	}

	/** Called for each damage event the server reports. */
	public static void damage(int victim, int attacker, int self) {
		if (victim == self) combo = 0;
		else if (attacker == self) {
			hit();
			combo++;
			lastComboMs = System.currentTimeMillis();
		}
	}

	/** When the server last sent anything about the time; it does so every second. */
	public static long lastServerMs;
	public static long lastHitMs;

	/** The player hit something. */
	public static void hit() {
		lastHitMs = System.currentTimeMillis();
	}

	public static void serverTime(long gameTime) {
		lastServerMs = System.currentTimeMillis();
		long now = System.nanoTime();
		long ticks = gameTime - lastGameTime;
		if (lastTimeNs != 0 && ticks > 0 && ticks <= 200) {
			TPS[tpsCount++ % TPS.length] = Math.min(20, ticks / ((now - lastTimeNs) / 1e9));
		}
		lastTimeNs = now;
		lastGameTime = gameTime;
	}

	/** Average server ticks per second, or -1 before the first measurement. */
	public static double tps() {
		if (Seen.now != null) return Seen.now[Seen.TPS];
		int n = Math.min(tpsCount, TPS.length);
		if (n == 0) return -1;
		double sum = 0;
		for (int i = 0; i < n; i++) sum += TPS[i];
		return sum / n;
	}

	public static void joined() {
		sessionStart = System.currentTimeMillis();
		combo = leftClicks = rightClicks = jumps = deaths = 0;
		distance = 0;
		dead = false;
		lastReach = -1;
		tpsCount = 0;
		lastTimeNs = 0;
		lastServerMs = 0;
	}
}
