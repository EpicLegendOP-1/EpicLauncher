package com.epicstudios.epiclauncher.client;

import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

/**
 * Tells Epic Client where the player is right now, through the file named by EPIC_SERVER_FILE. Epic Client only
 * names one after the player has seen the notice about it. The file holds just the current place, never older ones:
 * {"kind": "none" | "single" | "server" | "other", "address": "..."}
 */
final class ServerFile {
	private static final Path FILE = file();
	private static String written;

	private ServerFile() {}

	private static Path file() {
		String f = System.getenv("EPIC_SERVER_FILE");
		return f == null || f.trim().isEmpty() ? null : Paths.get(f);
	}

	/** Once a second. */
	static void update() {
		if (FILE == null) return;
		try {
			JsonObject o = new JsonObject();
			if (Rewind.playing() || !Game.I.inWorld()) o.addProperty("kind", "none");
			else if (Game.I.singleplayer()) o.addProperty("kind", "single");
			else {
				String address = Game.I.server();
				o.addProperty("kind", address == null || address.isEmpty() ? "other" : "server");
				if (address != null && !address.isEmpty()) o.addProperty("address", address);
			}
			String text = o.toString();
			if (text.equals(written)) return;
			Path tmp = FILE.resolveSibling(FILE.getFileName() + ".tmp");
			Files.write(tmp, text.getBytes(StandardCharsets.UTF_8));
			Files.move(tmp, FILE, StandardCopyOption.REPLACE_EXISTING);
			written = text;
		} catch (IOException | RuntimeException e) {
			Game.I.warn("could not tell the launcher which server this is", e);
		}
	}
}
