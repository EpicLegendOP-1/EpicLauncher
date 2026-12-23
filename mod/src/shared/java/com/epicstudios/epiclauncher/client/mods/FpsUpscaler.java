package com.epicstudios.epiclauncher.client.mods;

import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Key;
import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Setting;
import com.epicstudios.epiclauncher.client.rewind.Exporter;
import com.epicstudios.epiclauncher.client.rewind.Playback;
import com.epicstudios.epiclauncher.client.rewind.ShaderPacks;

/**
 * Draws the world at a lower resolution and enlarges it, so the graphics card has fewer pixels to fill. The hand and
 * the HUD are drawn afterwards at full resolution. It can't help when the processor is what holds the FPS back.
 * The code for each Minecraft version does the drawing, with the shaders in src/up26.
 */
public final class FpsUpscaler extends Module {
	/** The steps of the sharpness; the drawing code has a prepared shader for each. */
	public static final int STEPS = 10;
	public static final int LEAP = 0, FSR1 = 1, SIMPLE = 2;
	/** The same steps AMD uses for FSR. */
	private static final double[] SCALES = {0.77, 0.67, 0.59, 0.5, 0.33};

	private final Setting.Choice method = choice("method", "Method", LEAP, "Epic Leap", "AMD FSR 1", "Simple");
	private final Setting.Choice quality = choice("quality", "Quality", 1, "Ultra Quality", "Quality", "Balanced", "Performance", "Ultra Performance", "Custom");
	private final Setting.Num scale = num("scale", "World resolution", 67, 25, 100, 1, "%");
	private final Setting.Num sharpness = num("sharpness", "Sharpness", 50, 0, 100, 10, "%");
	private final Setting.Bool textures = bool("textures", "Keep far blocks detailed", true);
	private final Setting.Bool shaders = bool("shaders", "Use with Iris shader packs", true);
	private final Key compare = key("upscaler", "Hold to see the game without it", Game.NONE);
	private boolean broken;

	public FpsUpscaler() {
		super("upscaler", "FPS Upscaler", "Draws the world smaller and makes it big and sharp again. Helps when the graphics card is the slow part.", Category.PERFORMANCE, "maximize", false);
		scale.when(() -> quality.is(SCALES.length));
		sharpness.when(() -> !method.is(SIMPLE));
		shaders.when(ShaderPacks::available);
	}

	/** Replays and videos keep the full resolution. */
	public boolean wanted() {
		return !broken && enabled() && Playback.active() == null && Exporter.running() == null && Game.I.inWorld() && !compare.down()
			&& (!ShaderPacks.inUse() || shaders.on() && ShaderPacks.plainColors());
	}

	private double scale() { return quality.is(SCALES.length) ? scale.get() / 100 : SCALES[quality.get()]; }

	/** The width or height the world is drawn at. */
	public int size(int full) { return Math.max(1, (int) Math.round(full * scale())); }

	public int method() { return method.get(); }

	public int sharp() { return (int) Math.round(sharpness.get() / 100 * STEPS); }

	/** A smaller picture makes the game pick blurrier block textures; this picks the ones of the full size. */
	public float textureBias() { return textures.on() ? (float) (Math.log(scale()) / Math.log(2)) : 0; }

	/** A graphics card that can't do it loses the upscaler, not the game. */
	public void safely(Runnable draw) {
		if (broken) return;
		try {
			draw.run();
		} catch (RuntimeException | LinkageError e) {
			broken = true;
			System.err.println("[Epic Client] FPS Upscaler does not work here and is off: " + e);
		}
	}
}
