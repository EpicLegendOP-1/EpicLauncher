package com.epicstudios.epiclauncher.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Minecraft's own video settings are slow: VSync holds the FPS at the screen's 60, and it shows far more chunks than a
 * small PC can draw. An instance that starts for the first time gets fast settings; players who already have
 * settings are asked on the title screen, once for each instance.
 */
public final class FastVideo {
	private static final int DISTANCE = 8, FAR = 12;
	/** Blocks up to which other players' items have edges and shine on a small PC, see FarDetail. */
	public static final int DETAIL = 12;
	/** Exists when the player has answered in this instance, or it got its settings from here. */
	private static Path answered;
	private static boolean fresh, asking;
	private static String slow;

	private FastVideo() {}

	public static boolean smallPc() { return Runtime.getRuntime().availableProcessors() <= 4; }

	/** Must run before Minecraft writes its options for the first time. */
	static void init() {
		Path config = Paths.get(Game.I.config()).toAbsolutePath();
		answered = config.resolve("epic-client-video.txt");
		boolean done = Files.exists(answered);
		fresh = !done && !Files.exists(config.resolveSibling("options.txt"));
		asking = !done && !fresh;
	}

	/** The options are loaded by the first tick. */
	static void tick() {
		if (!fresh) return;
		fresh = false;
		if (smallPc()) {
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
		answer();
	}

	/** Reads the settings again; they may have changed since the title screen was last open. */
	public static void look() {
		slow = null;
		if (!asking) return;
		if (Game.I.option("vsync") == 1) slow = "VSync holds your FPS back";
		else if (Game.I.option("distance") > FAR) slow = "Render distance " + Game.I.option("distance") + " costs a lot of FPS";
	}

	/** What costs this player FPS, or null when there is nothing to ask. */
	public static String slow() { return slow; }

	public static void accept() {
		closer(DISTANCE);
		faster();
		answer();
	}

	/** Never asks again in this instance. */
	public static void answer() {
		asking = false;
		slow = null;
		try {
			Files.createDirectories(answered.getParent());
			Files.write(answered, new byte[0]);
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
