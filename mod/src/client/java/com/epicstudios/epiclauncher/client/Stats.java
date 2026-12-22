package com.epicstudios.epiclauncher.client;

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

	private Stats() {}

	public static void click(boolean right) {
		long now = System.currentTimeMillis();
		if (right) RIGHT[rightPos++ & 63] = now;
		else LEFT[leftPos++ & 63] = now;
	}

	public static int cps(boolean right) {
		long from = System.currentTimeMillis() - 1000;
		int n = 0;
		for (long t : right ? RIGHT : LEFT) if (t > from) n++;
		return n;
	}

	/** Called for each damage event the server reports. */
	public static void damage(int victim, int attacker, int self) {
		if (victim == self) combo = 0;
		else if (attacker == self) {
			combo++;
			lastComboMs = System.currentTimeMillis();
		}
	}

	public static void serverTime(long gameTime) {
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
		int n = Math.min(tpsCount, TPS.length);
		if (n == 0) return -1;
		double sum = 0;
		for (int i = 0; i < n; i++) sum += TPS[i];
		return sum / n;
	}

	public static void joined() {
		sessionStart = System.currentTimeMillis();
		combo = 0;
		lastReach = -1;
		tpsCount = 0;
		lastTimeNs = 0;
	}
}
