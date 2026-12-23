package com.epicstudios.epiclauncher.client.rewind;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Where videos are saved: the Captures folder in Videos, or the folder the player picked. The
 * launcher keeps the choice, because it writes the videos and knows where Windows keeps them.
 */
final class VideoFolder {
	private static volatile Path folder;
	private static volatile boolean standard = true, busy;
	private static volatile String problem;

	private VideoFolder() {}

	/** Without the launcher this is the best guess. */
	static Path get() {
		Path f = folder;
		if (f != null) return f;
		Path videos = Paths.get(System.getProperty("user.home"), "Videos");
		return Files.isDirectory(videos) ? videos.resolve("Captures") : Recording.root().resolve("videos");
	}

	/** True while videos go to the Captures folder. */
	static boolean standard() {
		return standard;
	}

	/** True while the folder window is open. */
	static boolean picking() {
		return busy;
	}

	/** What went wrong with the last choice, or null. */
	static String problem() {
		return problem;
	}

	private static boolean ask(String what) throws IOException {
		JsonObject o = Rewind.I.send("/video/folder" + what, what.isEmpty() ? null : new byte[0], "application/json");
		folder = Paths.get(o.get("folder").getAsString());
		standard = o.get("standard").getAsBoolean();
		problem = o.has("problem") && !o.get("problem").isJsonNull() ? o.get("problem").getAsString() : null;
		return o.get("picking").getAsBoolean();
	}

	/** Reads the current choice. Quick, because the launcher is on the same computer. */
	static void refresh() throws IOException {
		if (Rewind.I.launcher()) ask("");
	}

	static void refreshSoon() {
		run("");
	}

	/** Opens the launcher's folder window above the game. */
	static void pick() {
		run("/pick");
	}

	static void reset() {
		run("/reset");
	}

	private static void run(final String what) {
		if (busy || !Rewind.I.launcher()) return;
		busy = !what.isEmpty();
		problem = null;
		Thread t = new Thread(() -> {
			try {
				boolean open = ask(what);
				while (open) {
					Thread.sleep(500);
					open = ask("");
				}
			} catch (IOException e) {
				if (!what.isEmpty()) problem = e.getMessage();
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			} finally {
				busy = false;
			}
		}, "Epic Rewind folder");
		t.setDaemon(true);
		t.start();
	}
}
