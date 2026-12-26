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
	public static final int LEAP = 0, FSR1 = 1, SIMPLE = 2, FLOW = 3;
	/** The same steps AMD uses for FSR. */
	private static final double[] SCALES = {0.77, 0.67, 0.59, 0.5, 0.33};
	private static final int LEVEL = 0, RESOLUTION = 1, PERCENT = 2;

	private final Setting.Choice method = choice("method", "Method", LEAP, "Epic Leap", "AMD FSR 1", "Simple", "Epic Flow");
	private final Setting.Choice by = choice("by", "Choose by", LEVEL, "Quality level", "Resolution", "Percentage", "FPS to aim for");
	private final Setting.Choice quality = choice("quality", "Quality", 1, "Ultra Quality", "Quality", "Balanced", "Performance", "Ultra Performance");
	private final Setting.Choice from = choice("from", "Upscale from", 4, "360p", "480p", "540p", "600p", "720p", "900p", "1080p", "1440p").shownAs(this::fromTo);
	private final Setting.Num scale = num("scale", "World resolution", 67, 25, 100, 1, "%");
	private final Setting.Num aim = num("aim", "FPS to aim for", 120, 30, 360, 10, " FPS");
	private final Setting.Num sharpness = num("sharpness", "Sharpness", 50, 0, 100, 10, "%");
	private final Setting.Num steady = num("steady", "Steadiness (less makes moving things clearer)", 50, 0, 100, 10, "%");
	private final Setting.Num detail = num("detail", "Detail of far blocks", 100, 0, 150, 10, "%");
	private final Setting.Bool auto = bool("auto", "Only when it gives more FPS", true);
	private final Setting.Bool shaders = bool("shaders", "Use with Iris shader packs", true);
	private final Key compare = key("upscaler", "Hold to see the game without it", Game.NONE);
	private final SpeedCheck check = new SpeedCheck();
	private final FpsAim aiming = new FpsAim();
	/** What the last check was about. */
	private int checked;
	/** The height of the window in pixels, once a world was drawn. */
	private int window;
	private boolean broken, pack;
	/** True until the player was told on screen what the last change did. */
	private boolean tell;

	public FpsUpscaler() {
		super("upscaler", "FPS Upscaler", "Draws the world smaller and makes it big and sharp again. Helps when the graphics card is the slow part.", Category.PERFORMANCE, "maximize", false);
		quality.when(() -> by.is(LEVEL));
		from.when(() -> by.is(RESOLUTION));
		scale.when(() -> by.is(PERCENT));
		aim.when(this::aims);
		sharpness.when(() -> !method.is(SIMPLE));
		steady.when(() -> method.is(FLOW));
		shaders.when(ShaderPacks::available);
	}

	private boolean aims() { return by.get() > PERCENT; }

	/** "720p to 1080p", with the player's own window. */
	private String fromTo(String option) {
		if (window == 0) return option;
		return lines(option) >= window ? "Full resolution" : option + " to " + window + "p";
	}

	private static int lines(String option) { return Integer.parseInt(option.substring(0, option.length() - 1)); }

	/** Replays and videos keep the full resolution. Asked once for each frame. */
	public boolean wanted() {
		if (broken || !enabled() || Playback.active() != null || Exporter.running() != null || !Game.I.inWorld() || compare.down()) return false;
		pack = ShaderPacks.inUse();
		return !pack || shaders.on() && ShaderPacks.plainColors();
	}

	/**
	 * Asked once for each frame that could be drawn smaller: false while full resolution is as fast. Shader packs always
	 * gain, and would have to start over with every change of the size.
	 */
	public boolean helps(int width, int height) {
		window = height;
		boolean usual = Game.I.screen() == null && Game.I.windowActive();
		long time = System.nanoTime();
		if (aims()) aiming.frame(time, aim.get(), usual && !check.checking(), check.faster());
		if (scale() >= 1) {
			check.pause();
			if (usual && !aims()) tell();
			return false;
		}
		if (!auto.on() || pack) {
			checked = 0;
			check.pause();
			if (usual) tell();
			return true;
		}
		int now = ((width * 31 + height) * 31 + method()) * 31 + size(1000);
		if (now != checked) {
			checked = now;
			check.reset();
			if (!aims()) tell = true;
		}
		if (!usual) return check.pause();
		boolean use = check.frame(time);
		if (!check.checking() && !Double.isNaN(check.gain())) tell();
		return use;
	}

	/** Starts with a new test, so the player sees right away what it does. */
	@Override public void onEnable() {
		checked = 0;
		tell = true;
	}

	private void tell() {
		if (!tell) return;
		tell = false;
		Game.I.actionBar(name + ": " + status().split("\n")[0]);
	}

	@Override public String status() {
		if (broken) return "Off: it doesn't work on this graphics card";
		if (!enabled()) return "Off";
		if (window == 0 || !Game.I.inWorld()) return "Open a world, then this shows what it does";
		if (pack && !shaders.on()) return "Resting: it is switched off for shader packs";
		if (scale() >= 1) {
			if (aims()) return "Full resolution: " + (check.faster() ? "you reach the FPS to aim for" : "a lower one gave no more FPS");
			return "Full resolution: your window is " + window + "p\nChoose a lower resolution to get more FPS.";
		}
		String size = size(window) + "p to " + window + "p";
		if (!auto.on() || pack) return "On: " + size + "\nIt stays on without testing if it helps.";
		if (Double.isNaN(check.gain())) return "Testing: " + size + "\nClose the menu for a few seconds.";
		if (check.faster()) return "On: " + size + ", about " + Math.max(1, Math.round(100 * check.gain() / (1 - check.gain()))) + "% more FPS";
		if (limited()) return "Resting: VSync or your FPS limit holds the FPS back\nTurn off \"" + auto.name + "\" to give the graphics card less work.";
		return "Resting: " + size + " gives no more FPS here\nThe processor is probably the slow part. Fewer chunks can help more.";
	}

	/** Whether the FPS limit or VSync is what holds the FPS back. */
	private boolean limited() {
		int limit = Game.I.option("fps");
		return Game.I.option("vsync") == 1 || limit > 0 && check.best() > 950.0 / limit;
	}

	private double scale() {
		switch (by.get()) {
			case LEVEL: return SCALES[quality.get()];
			case RESOLUTION: return window == 0 ? 1 : Math.min(1, (double) lines(from.options.get(from.get())) / window);
			case PERCENT: return scale.get() / 100;
			default: return aiming.scale();
		}
	}

	/** The width or height the world is drawn at. */
	public int size(int full) { return Math.max(1, (int) Math.round(full * scale())); }

	/** Shader packs move the picture themselves, which Epic Flow can't follow. */
	public int method() { return method.is(FLOW) && pack ? LEAP : method.get(); }

	public int sharp() { return (int) Math.round(sharpness.get() / 100 * STEPS); }

	/** How many earlier frames Epic Flow mixes in. */
	public float steady() { return (float) (4 * Math.pow(8, steady.get() / 100)); }

	/** A smaller picture makes the game pick blurrier block textures; this picks the ones of the full size. */
	public float textureBias() { return (float) (Math.log(scale()) / Math.log(2) * detail.get() / 100); }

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
