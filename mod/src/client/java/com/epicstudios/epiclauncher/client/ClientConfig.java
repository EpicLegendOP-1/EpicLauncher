package com.epicstudios.epiclauncher.client;

import com.epicstudios.epiclauncher.EpicLauncherMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Saves the client's settings. When the game was started by Epic Launcher the file lives in the
 * launcher's folder, so every instance and Minecraft version shares one setup.
 */
public final class ClientConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static boolean dirty;

	private ClientConfig() {}

	private static Path file() {
		String bridge = System.getenv("EPIC_BRIDGE_FILE");
		if (bridge != null && !bridge.isBlank()) {
			Path dir = Path.of(bridge).getParent();
			if (dir != null && Files.isDirectory(dir)) return dir.resolve("epic-client.json");
		}
		return FabricLoader.getInstance().getConfigDir().resolve("epic-client.json");
	}

	private static void readSettings(JsonObject o, Iterable<Setting<?>> settings) {
		for (Setting<?> s : settings) {
			JsonElement e = o.get(s.id);
			if (e == null) continue;
			try {
				s.load(e);
			} catch (RuntimeException ignored) {
				// keep the default
			}
		}
	}

	private static JsonObject writeSettings(Iterable<Setting<?>> settings) {
		JsonObject o = new JsonObject();
		for (Setting<?> s : settings) {
			JsonElement e = s.save();
			if (e != null) o.add(s.id, e);
		}
		return o;
	}

	public static void load() {
		Path f = file();
		if (!Files.isRegularFile(f)) return;
		try {
			JsonObject root = JsonParser.parseString(Files.readString(f)).getAsJsonObject();
			if (root.has("appearance")) readSettings(root.getAsJsonObject("appearance"), java.util.Arrays.asList(Style.SETTINGS));
			if (root.has("waypoints")) Waypoints.load(root.getAsJsonArray("waypoints"));
			JsonObject mods = root.has("mods") ? root.getAsJsonObject("mods") : new JsonObject();
			for (Module m : Modules.ALL) {
				if (!mods.has(m.id)) continue;
				JsonObject o = mods.getAsJsonObject(m.id);
				if (o.has("on")) m.loadEnabled(o.get("on").getAsBoolean());
				if (o.has("settings")) readSettings(o.getAsJsonObject("settings"), m.settings);
				if (m instanceof HudModule h && o.has("pos")) {
					JsonObject p = o.getAsJsonObject("pos");
					h.anchorX = Math.floorMod(p.get("ax").getAsInt(), 3);
					h.anchorY = Math.floorMod(p.get("ay").getAsInt(), 3);
					h.dx = p.get("dx").getAsFloat();
					h.dy = p.get("dy").getAsFloat();
				}
			}
		} catch (Exception e) {
			EpicLauncherMod.LOG.warn("Epic Client: could not read {}, using defaults", f, e);
		}
	}

	/** Marks the config as changed; it is written within a second. */
	public static void changed() {
		dirty = true;
	}

	public static void saveIfChanged() {
		if (!dirty) return;
		dirty = false;
		JsonObject root = new JsonObject();
		root.add("appearance", writeSettings(java.util.Arrays.asList(Style.SETTINGS)));
		root.add("waypoints", Waypoints.save());
		JsonObject mods = new JsonObject();
		for (Module m : Modules.ALL) {
			JsonObject o = new JsonObject();
			o.addProperty("on", m.enabled());
			o.add("settings", writeSettings(m.settings));
			if (m instanceof HudModule h) {
				JsonObject p = new JsonObject();
				p.addProperty("ax", h.anchorX);
				p.addProperty("ay", h.anchorY);
				p.addProperty("dx", h.dx);
				p.addProperty("dy", h.dy);
				o.add("pos", p);
			}
			mods.add(m.id, o);
		}
		root.add("mods", mods);
		Path f = file();
		try {
			Files.createDirectories(f.getParent());
			Path tmp = f.resolveSibling(f.getFileName() + ".tmp");
			Files.writeString(tmp, GSON.toJson(root));
			Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			EpicLauncherMod.LOG.warn("Epic Client: could not save settings", e);
		}
	}
}
