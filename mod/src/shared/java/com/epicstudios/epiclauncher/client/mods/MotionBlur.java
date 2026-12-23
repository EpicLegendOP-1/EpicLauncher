package com.epicstudios.epiclauncher.client.mods;

import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Setting;
import com.epicstudios.epiclauncher.client.rewind.Exporter;
import com.epicstudios.epiclauncher.client.rewind.Playback;

/**
 * Lets the pictures before this one shine through. One picture is kept on the graphics card and drawn over the
 * new one; it is only renewed 60 times a second, and nothing at all is done while the camera is still, so high
 * frame rates stay high. The code for each Minecraft version does the drawing.
 */
public final class MotionBlur extends Module {
	/** The steps of how much shines through; some versions need something prepared for each. */
	public static final int STEPS = 20;
	private static final long EVERY = 1_000_000_000L / 62, STILL = 300_000_000L, OLD = 250_000_000L;

	private final Setting.Num strength = num("strength", "Strength", 50, 10, 90, 5, "%");

	private long kept, turned;
	private boolean picture, keep, broken;
	private int width, height;
	private double x, y, z;
	private float yaw, pitch;

	public MotionBlur() { super("motionblur", "Motion Blur", "Smooth, soft movement when you turn. Made to cost very little FPS.", Category.VISUAL, "blend", false); }

	/** For every frame that shows the world: how much of the kept picture to draw over it, in steps (0: nothing). */
	public int frame(int w, int h) {
		Exporter e = Exporter.running();
		long now = e != null ? e.time() : System.nanoTime(), age = now - kept;
		if (w != width || h != height || age < 0 || age > OLD) picture = false;
		width = w;
		height = h;
		if (e != null || moved()) turned = now;
		else if (now - turned > STILL || now < turned) {
			picture = keep = false;
			return 0;
		}
		keep = !picture || age >= EVERY;
		if (!picture) return 0;
		// below 60 FPS a picture has been fading for longer
		return (int) Math.round(Math.pow(strength.get() / 100, Math.max(1, age / 16_666_667.0)) * STEPS);
	}

	/** Asked after frame() and the drawing: true when the picture has to be kept for the next frames. */
	public boolean keep() {
		if (!keep) return false;
		Exporter e = Exporter.running();
		kept = e != null ? e.time() : System.nanoTime();
		picture = true;
		return true;
	}

	private boolean moved() {
		Playback r = Playback.active();
		if (r != null) return r.moving();
		Game g = Game.I;
		float ya = g.cameraYaw(), p = g.pitch();
		double a = g.x(), b = g.y(), c = g.z();
		if (ya == yaw && p == pitch && a == x && b == y && c == z) return false;
		yaw = ya;
		pitch = p;
		x = a;
		y = b;
		z = c;
		return true;
	}

	/** The world is shown, and not only the progress of an export. */
	public boolean wanted() { return enabled() && Game.I.inWorld() && !Exporter.skipsWorld(); }

	@Override public void onEnable() { picture = false; }

	/** A graphics card that can't do it loses the blur, not the game. */
	public void safely(Runnable draw) {
		if (broken) return;
		try {
			draw.run();
		} catch (RuntimeException | LinkageError e) {
			broken = true;
			System.err.println("[Epic Client] Motion Blur does not work here and is off: " + e);
		}
	}
}
