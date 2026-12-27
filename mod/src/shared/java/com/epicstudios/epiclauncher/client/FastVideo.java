package com.epicstudios.epiclauncher.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Minecraft's own video settings are slow: VSync holds the FPS at the screen's 60, and it shows far more chunks than a
 * small PC can draw. An instance that starts for the first time gets fast settings; players who already have
 * settings are asked on the title screen, once for each instance. It also says when Vulkan is slow on this PC (old
 * laptops often draw much faster with OpenGL) and when no graphics driver is in use.
 */
public final class FastVideo {
	private static final int DISTANCE = 8, FAR = 12;
	/** Blocks up to which other players' items have edges and shine on a small PC, see FarDetail. */
	public static final int DETAIL = 12;
	/** Vulkan with fewer FPS than this, on average over this many ticks of playing, is worth a try with OpenGL. */
	private static final int SLOW = 60, PLAYED = 1200;
	private static final String[] NO_CARD = {"llvmpipe", "softpipe", "swiftshader", "gdi generic", "microsoft basic render"};
	/** Graphics that are a part of the processor: they have little power of their own and share the PC's memory. */
	private static final Pattern CHIP = Pattern.compile("intel(?!.*arc)|radeon.*(graphics|\\d{3}m\\b)");
	/** Exists when the player has answered in this instance, or it got its settings from here. */
	private static Path answered, vulkanAnswered, driverAnswered, chipAnswered;
	private static boolean fresh, asking;
	private static String slow, button;
	private static Runnable run;
	/** The answer that hides what is asked now. */
	private static Path about;
	private static long frames;
	private static int ticks, vulkanFps;
	private static boolean restart;

	private FastVideo() {}

	public static boolean smallPc() { return Runtime.getRuntime().availableProcessors() <= 4; }

	/** Must run before Minecraft writes its options for the first time. */
	static void init() {
		Path config = Paths.get(Game.I.config()).toAbsolutePath();
		answered = config.resolve("epic-client-video.txt");
		vulkanAnswered = config.resolve("epic-client-vulkan.txt");
		driverAnswered = config.resolve("epic-client-driver.txt");
		chipAnswered = config.resolve("epic-client-chip.txt");
		boolean done = Files.exists(answered);
		fresh = !done && !Files.exists(config.resolveSibling("options.txt"));
		asking = !done && !fresh;
	}

	/** The options are loaded by the first tick. */
	static void tick() {
		if (!fresh) return;
		fresh = false;
		if (smallPc() || chip()) {
			closer(DISTANCE);
			faster();
		}
		else {
			// a bigger PC keeps the nicer picture
			Game.I.option("vsync", 0);
			Game.I.option("fps", 0);
			Game.I.option("clouds", 0);
			Game.I.option("shadows", 0);
			closer(DISTANCE + 2);
			Game.I.saveOptions();
		}
		write(answered);
	}

	/** 20 times a second while playing: how fast Vulkan is here. Limits, menus and other windows don't count. */
	static void playing() {
		if (vulkanFps != 0 || restart || !Game.I.windowActive() || Game.I.screen() != null) return;
		if (ticks == 0 && (Game.I.option("vulkan") == 0 || Files.exists(vulkanAnswered))) {
			vulkanFps = -1;
			return;
		}
		int limit = Game.I.option("fps");
		if (Game.I.option("vsync") == 1 || limit != 0 && limit <= SLOW) return;
		ticks++;
		if (ticks <= PLAYED / 2) return; // the first half minute is loading
		frames += Game.I.fps();
		if (ticks < PLAYED * 3 / 2) return;
		int fps = (int) (frames / (ticks - PLAYED / 2));
		vulkanFps = fps < SLOW ? Math.max(1, fps) : -1;
	}

	private static String card() { return String.valueOf(Game.I.graphicsCard()).toLowerCase(Locale.ROOT); }

	private static boolean chip() { return CHIP.matcher(card()).find(); }

	private static boolean noCard() {
		String card = card();
		for (String s : NO_CARD) if (card.contains(s)) return true;
		return false;
	}

	private static void ask(String why, String label, Runnable what, Path file) {
		slow = why;
		button = label;
		run = what;
		about = file;
	}

	private static void openGl() {
		Game.I.option("vulkan", 0);
		Game.I.saveOptions();
		write(vulkanAnswered);
		vulkanFps = -1;
		restart = true;
		look();
	}

	/** Reads the settings again; they may have changed since the title screen was last open. */
	public static void look() {
		slow = null;
		if (restart) ask("Restart Minecraft to use OpenGL", null, null, null);
		else if (vulkanFps > 0) ask("Vulkan is slow here: " + vulkanFps + " FPS", "Try OpenGL", FastVideo::openGl, vulkanAnswered);
		else if (!Files.exists(driverAnswered) && noCard()) ask("No graphics driver found, so FPS is low", null, null, driverAnswered);
		else if (asking && Game.I.option("vsync") == 1) ask("VSync holds your FPS back", "Get more FPS", FastVideo::video, answered);
		else if (asking && Game.I.option("distance") > FAR) ask("Render distance " + Game.I.option("distance") + " costs a lot of FPS", "Get more FPS", FastVideo::video, answered);
		// 1.5.2 gave these laptops the nicer settings when their processor was a bigger one
		else if (Game.I.option("textures") == 1 && !Files.exists(chipAnswered) && chip()) ask("Your settings are heavy for your graphics", "Get more FPS", FastVideo::video, chipAnswered);
	}

	/** What costs this player FPS, or null when there is nothing to ask. */
	public static String slow() { return slow; }

	/** What the button of the offer says, or null when there is nothing to press. */
	public static String button() { return button; }

	public static void accept() { if (run != null) run.run(); }

	private static void video() {
		closer(DISTANCE);
		faster();
		answer();
	}

	/** Never asks this again in this instance. */
	public static void answer() {
		if (about == answered) asking = false;
		if (about == vulkanAnswered) vulkanFps = -1;
		restart = false;
		if (about != null) write(about);
		look();
	}

	private static void write(Path file) {
		try {
			Files.createDirectories(file.getParent());
			Files.write(file, new byte[0]);
		} catch (IOException e) {
			Game.I.warn("could not remember the answer about video settings", e);
		}
	}

	/** The fastest settings that still look like Minecraft. How far to see stays the player's choice. */
	public static void faster() {
		Game.I.option("fps", 0);
		if (Modules.BOOST.detail != null && Modules.BOOST.detail.get() > DETAIL) Modules.BOOST.detail.set((double) DETAIL);
		Game.I.lowEndSettings();
	}

	private static void closer(int distance) {
		if (Game.I.option("distance") > distance) Game.I.option("distance", distance);
	}
}
