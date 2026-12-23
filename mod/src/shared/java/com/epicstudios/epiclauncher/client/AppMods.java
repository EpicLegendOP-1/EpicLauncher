package com.epicstudios.epiclauncher.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

/**
 * The phone app shows these mods with switches in its own menu. It names a file in EPIC_MODS_FILE: the list goes
 * there, and the app puts what the player switched into the same name + ".switch", as lines like "zoom on".
 * Without EPIC_MODS_FILE (on a PC) this does nothing.
 */
final class AppMods {
	private static final Path FILE = file();
	private static String written;

	private AppMods() {}

	private static Path file() {
		String f = System.getenv("EPIC_MODS_FILE");
		return f == null || f.trim().isEmpty() ? null : Paths.get(f);
	}

	/** Once a second. */
	static void update() {
		if (FILE == null) return;
		try {
			Path switches = FILE.resolveSibling(FILE.getFileName() + ".switch");
			if (Files.isRegularFile(switches)) {
				String text = new String(Files.readAllBytes(switches), StandardCharsets.UTF_8);
				Files.delete(switches);
				for (String line : text.split("\n")) {
					String[] p = line.trim().split(" ");
					Module m = p.length == 2 ? Modules.find(p[0]) : null;
					if (m == null) continue;
					m.setEnabled(p[1].equals("on"));
					ClientConfig.changed();
				}
			}
			write();
		} catch (IOException | RuntimeException e) {
			Game.I.warn("could not share the mods with the app", e);
		}
	}

	private static void write() throws IOException {
		JsonArray list = new JsonArray();
		for (Module m : Modules.ALL) {
			JsonObject o = new JsonObject();
			o.addProperty("id", m.id);
			o.addProperty("name", m.name);
			o.addProperty("text", m.description);
			o.addProperty("category", m.category.label);
			o.addProperty("on", m.switchedOn());
			list.add(o);
		}
		String text = list.toString();
		if (text.equals(written)) return;
		Path tmp = FILE.resolveSibling(FILE.getFileName() + ".tmp");
		Files.write(tmp, text.getBytes(StandardCharsets.UTF_8));
		Files.move(tmp, FILE, StandardCopyOption.REPLACE_EXISTING);
		written = text;
	}
}
