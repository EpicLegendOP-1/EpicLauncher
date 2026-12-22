package com.epicstudios.epiclauncher.client.rewind;

/** Added to Minecraft's tick timer so a replay can run at its own speed. */
public interface ReplayTimer {
	/** Moves the clock and returns how many whole ticks passed. */
	int epic$advance(float ticks);

	void epic$partial(float partial);
}
