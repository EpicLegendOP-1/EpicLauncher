package com.epicstudios.epiclauncher.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

/**
 * Saves the client's settings. When the game was started by Epic Launcher the file lives in the
 * launcher's folder, so every instance and Minecraft version shares one setup.
 */
@SuppressWarnings("deprecation") // the parser call that also exists in the Gson of Minecraft 1.8.9
public final class ClientConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static boolean dirty;

	private ClientConfig() {}

	/** Mods this version doesn't have, kept so another version finds them again. */
	private static JsonObject others = new JsonObject();

	private static Path file() { return beside("epic-client.json"); }

	/** A file in the folder that all instances share. */
	public static Path beside(String name) {
		String bridge = System.getenv("EPIC_BRIDGE_FILE");
		if (bridge != null && !bridge.trim().isEmpty()) {
			Path dir = Paths.get(bridge).getParent();
			if (dir != null && Files.isDirectory(dir)) return dir.resolve(name);
		}
		return Paths.get(Game.I.config()).resolve(name);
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
			JsonObject root = new JsonParser().parse(new String(Files.readAllBytes(f), StandardCharsets.UTF_8)).getAsJsonObject();
			if (root.has("appearance")) readSettings(root.getAsJsonObject("appearance"), java.util.Arrays.asList(Style.SETTINGS));
			if (root.has("waypoints")) Waypoints.load(root.getAsJsonArray("waypoints"));
			if (root.has("lastNews")) AdminMessages.lastNews = root.get("lastNews").getAsLong();
			JsonObject mods = root.has("mods") ? root.getAsJsonObject("mods") : new JsonObject();
			for (java.util.Map.Entry<String, JsonElement> e : mods.entrySet()) if (Modules.find(e.getKey()) == null) others.add(e.getKey(), e.getValue());
			for (Module m : Modules.ALL) {
				if (!mods.has(m.id)) continue;
				JsonObject o = mods.getAsJsonObject(m.id);
				if (o.has("on")) m.loadEnabled(o.get("on").getAsBoolean());
				if (o.has("settings")) readSettings(o.getAsJsonObject("settings"), m.settings);
				m.favorite = o.has("fav") && o.get("fav").getAsBoolean();
				if (m instanceof HudModule && o.has("pos")) {
					HudModule h = (HudModule) m;
					JsonObject p = o.getAsJsonObject("pos");
					h.anchorX = Math.floorMod(p.get("ax").getAsInt(), 3);
					h.anchorY = Math.floorMod(p.get("ay").getAsInt(), 3);
					h.dx = p.get("dx").getAsFloat();
					h.dy = p.get("dy").getAsFloat();
				}
			}
		} catch (Exception e) {
			Game.I.warn("could not read " + f + ", using defaults", e);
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
		root.addProperty("lastNews", AdminMessages.lastNews);
		JsonObject mods = new JsonObject();
		for (java.util.Map.Entry<String, JsonElement> e : others.entrySet()) mods.add(e.getKey(), e.getValue());
		for (Module m : Modules.ALL) {
			JsonObject o = new JsonObject();
			o.addProperty("on", m.switchedOn());
			if (m.favorite) o.addProperty("fav", true);
			o.add("settings", writeSettings(m.settings));
			if (m instanceof HudModule) {
				HudModule h = (HudModule) m;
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
			Files.write(tmp, GSON.toJson(root).getBytes(StandardCharsets.UTF_8));
			Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			Game.I.warn("could not save settings", e);
		}
	}
}
