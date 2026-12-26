package com.epicstudios.epiclauncher.client.mods;

/**
 * Finds out whether something that should save time really does, by leaving it out for a moment and comparing the frame
 * times: as it is, the other way, as it is again, and so on until the answer is clear. It looks again now and then, and
 * soon after the FPS changes a lot.
 */
final class SpeedCheck {
	private static final long MS = 1_000_000L;
	/** Frames after a switch that still belong to the old way, because the graphics card runs behind. */
	private static final int SETTLE = 4;
	/** Graphics cards often show frames in bursts of 2, 3 or 4. Only whole bursts can be compared. */
	private static final int BURSTS = 12, MAX_FRAMES = 40 * BURSTS;
	/** Every second part is the other way. */
	private static final int PARTS = 9;
	/** A gain this far from the limit needs no second look. */
	private static final double CLEAR = 0.12;
	private static final long PART = 150 * MS, SOON = 1500 * MS, SHORTEST = 10_000 * MS, LONGEST = 60_000 * MS;

	/** The last answer. It counts as faster until the first check. */
	private boolean faster = true;
	/** How much shorter the last check found the frames, 0.1 for 10%. NaN before the first one. */
	private double gain = Double.NaN, best;
	/** From 0 on while checking, else -1. */
	private int part = -1;
	private final double[] took = new double[PARTS];
	private final long[] times = new long[MAX_FRAMES];
	private int skipped, count;
	private long sum, last, next, checked, wait = SHORTEST;
	/** The usual frame time now, and right after the last check. */
	private double usual, before;

	/** Starts over, after something changed that makes the old answer worthless. */
	void reset() {
		faster = true;
		gain = Double.NaN;
		part = -1;
		last = next = 0;
		usual = before = 0;
		wait = SHORTEST;
	}

	/** What the last check found. */
	boolean faster() { return faster; }

	double gain() { return gain; }

	/** The shorter of the two frame times of the last check, in milliseconds. */
	double best() { return best; }

	boolean checking() { return part >= 0; }

	/** Forgets a running check, while frames aren't drawn as usual. */
	boolean pause() {
		part = -1;
		last = 0;
		return faster;
	}

	/** Once for each frame: whether to use it for this one. */
	boolean frame(long now) {
		long took = now - last;
		boolean gap = last == 0 || took <= 0 || took > 1000 * MS;
		last = now;
		if (gap) {
			part = -1;
			next = Math.max(next, now + SOON);
			return faster;
		}
		if (part < 0) {
			usual = usual == 0 ? took : usual + (took - usual) * Math.min(1, took / (1000.0 * MS));
			if (before == 0 && checked != 0 && now - checked > 1000 * MS) before = usual;
			boolean changed = before > 0 && now - checked > 5000 * MS && (usual > before * 1.3 || usual < before / 1.3);
			if (now < next && !changed) return faster;
			if (changed) wait = SHORTEST;
			begin(0);
		} else if (skipped < SETTLE) skipped++;
		else {
			times[count++] = took;
			sum += took;
			if (count == MAX_FRAMES || count % BURSTS == 0 && sum >= PART) {
				this.took[part] = average();
				if (part % 2 == 0 && part > 0 && decide(now)) part = -1;
				else begin(part + 1);
			}
		}
		return part % 2 == 1 ? !faster : faster;
	}

	private void begin(int p) {
		part = p;
		skipped = count = 0;
		sum = 0;
	}

	/** The average, in which a chunk that loads meanwhile counts as a normal slow frame. */
	private double average() {
		double most = 4.0 * sum / count, s = 0;
		for (int i = 0; i < count; i++) s += Math.min(times[i], most);
		return s / count;
	}

	/** False when it needs another look. */
	private boolean decide(long now) {
		// it has to win clearly to come back, so it doesn't go on and off all the time
		double limit = faster ? 0.02 : 0.05, all = 0;
		int above = 0, tests = part / 2;
		for (int i = 1; i < part; i += 2) {
			double same = (took[i - 1] + took[i + 1]) / 2;
			double one = faster ? 1 - same / took[i] : 1 - took[i] / same;
			all += one;
			if (one > limit) above++;
		}
		double g = all / tests;
		boolean agree = above == 0 || above == tests, clear = Math.abs(g - limit) > CLEAR;
		if (part < PARTS - 1 && !(agree && (clear || tests > 1))) return false;
		gain = g;
		best = Math.min(took[part], took[part - 1]) / MS;
		boolean better = g > limit;
		wait = better == faster ? Math.min(wait * 2, LONGEST) : SHORTEST;
		faster = better;
		checked = now;
		before = usual = 0;
		next = now + wait;
		return true;
	}
}
