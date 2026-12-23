package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.client.rewind.Rewind;

/** What a video export needs from this package. */
public final class VideoFrames {
	private VideoFrames() {}

	/** Copies the bound framebuffer. */
	public static void start(int width, int height, Rewind.Done done) { Readback.start(width, height, done); }

	/** Hands over the pictures the graphics card has finished. */
	public static void next() { Readback.next(); }

	public static void end() { Readback.end(); }

	public static void preview(int[] argb, int width, int height) { Tex.preview(argb, width, height); }
}
