package com.epicstudios.epiclauncher.client.mods;

/** Finds the resolution that reaches the FPS the player wants, one step at a time. */
final class FpsAim {
	private static final double[] STEPS = {1, 0.85, 0.77, 0.67, 0.59, 0.5, 0.42, 0.33};
	/** The first step whose gain can be measured. */
	private static final int CLEAR = 3;
	private static final long SECOND = 1_000_000_000L;

	private int step, frames;
	private long since, next, tooMuch, patience = 4 * SECOND;
	private double wanted;

	double scale() { return STEPS[step]; }

	/** Once for each frame. Usual: the frame is drawn as in normal play. Faster: the step in use gives more FPS. */
	void frame(long now, double aim, boolean usual, boolean faster) {
		if (!usual || since == 0 || aim != wanted) {
			wanted = aim;
			since = now;
			frames = 0;
			return;
		}
		frames++;
		if (now - since < SECOND) return;
		double fps = frames * 1e9 / (now - since);
		since = now;
		frames = 0;
		if (fps < aim * 0.97) {
			if (tooMuch != 0 && now - tooMuch < 5 * SECOND) patience = Math.min(patience * 2, 60 * SECOND); // the last step up was too much
			tooMuch = 0;
			// the first steps gain too little to tell, and when a clear one brings nothing, smaller ones won't either
			if (step < CLEAR) step = CLEAR;
			else if (step < STEPS.length - 1 && faster) step++;
			next = now + patience;
		} else if (fps > aim * 1.15 && step > 0 && now >= next) {
			step--;
			tooMuch = now;
			next = now + patience;
		}
	}
}
