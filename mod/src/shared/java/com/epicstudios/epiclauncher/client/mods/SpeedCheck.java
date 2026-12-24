package com.epicstudios.epiclauncher.client.mods;

import java.util.Arrays;

/**
 * Finds out whether something that should save time really does, by leaving it out for a moment and comparing the frame
 * times: as it is, the other way, as it is again. It looks again now and then, and soon after the FPS changes a lot.
 */
final class SpeedCheck {
	private static final long MS = 1_000_000L;
	/** Frames after a switch that still belong to the old way, because the graphics card runs behind. */
	private static final int SETTLE = 4;
	private static final int MIN_FRAMES = 10, MAX_FRAMES = 400;
	private static final long PART = 150 * MS, SOON = 1500 * MS, SHORTEST = 10_000 * MS, LONGEST = 60_000 * MS;

	/** The last answer. It counts as faster until the first check. */
	private boolean faster = true;
	/** 0 to 2 while checking, else -1. */
	private int part = -1;
	private final double[] took = new double[3];
	private final long[] times = new long[MAX_FRAMES];
	private int skipped, count, unclear;
	private long sum, last, next, checked, wait = SHORTEST;
	/** The usual frame time now, and right after the last check. */
	private double usual, before;

	/** Starts over, after something changed that makes the old answer worthless. */
	void reset() {
		faster = true;
		part = -1;
		last = next = 0;
		unclear = 0;
		usual = before = 0;
		wait = SHORTEST;
	}

	/** What the last check found. */
	boolean faster() { return faster; }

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
			if (count == MAX_FRAMES || count >= MIN_FRAMES && sum >= PART) {
				this.took[part] = middle();
				if (part == 2) finish(now);
				else begin(part + 1);
			}
		}
		return part == 1 ? !faster : faster;
	}

	private void begin(int p) {
		part = p;
		skipped = count = 0;
		sum = 0;
	}

	/** The average without the slowest and fastest fifth, so a chunk that loads meanwhile doesn't decide. */
	private double middle() {
		Arrays.sort(times, 0, count);
		int cut = count / 5;
		double s = 0;
		for (int i = cut; i < count - cut; i++) s += times[i];
		return s / (count - 2 * cut);
	}

	private void finish(long now) {
		part = -1;
		checked = now;
		before = usual = 0;
		double now1 = (took[0] + took[2]) / 2, other = took[1];
		if (Math.abs(took[0] - took[2]) > now1 * 0.08 && ++unclear < 4) { // the view changed meanwhile
			next = now + 2 * SOON;
			return;
		}
		unclear = 0;
		double with = faster ? now1 : other, without = faster ? other : now1;
		// it has to win clearly to come back, so it doesn't go on and off all the time
		boolean better = with < without * (faster ? 0.98 : 0.95);
		wait = better == faster ? Math.min(wait * 2, LONGEST) : SHORTEST;
		faster = better;
		next = now + wait;
	}
}
