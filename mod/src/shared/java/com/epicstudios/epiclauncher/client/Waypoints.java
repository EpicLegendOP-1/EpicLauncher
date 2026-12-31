package com.epicstudios.epiclauncher.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;

/** Saved places, kept per world or server and per dimension. */
public final class Waypoints {
	public static final class Point {
		public String world, dimension, name;
		public double x, y, z;
		public int color;
	}

	public static final List<Point> ALL = new ArrayList<>();

	/** The friends behind the addresses of this session, see Friends. */
	private static final java.util.Map<String, String> FRIENDS = new java.util.concurrent.ConcurrentHashMap<>();
	private static final java.util.regex.Pattern HOME = java.util.regex.Pattern.compile("((?:127|10|192\\.168|172\\.(?:1[6-9]|2\\d|3[01]))\\.[0-9.]+):(\\d{1,5})");

	private Waypoints() {}

	/** The world of a friend gets another address every time, so its waypoints are kept under the friend's name. */
	static void friend(String address, String name) {
		if (name != null) FRIENDS.put(address, "friend:" + name);
	}

	/** The name a server's waypoints are saved under. A world open to LAN has another port every time, so that is left out. */
	public static String place(String server) {
		String friend = FRIENDS.get(server);
		if (friend != null) return friend;
		java.util.regex.Matcher m = HOME.matcher(server);
		return m.matches() && Integer.parseInt(m.group(2)) >= 32768 ? m.group(1) : server;
	}

	static void load(JsonArray a) {
		ALL.clear();
		for (JsonElement e : a) {
			JsonObject o = e.getAsJsonObject();
			Point p = new Point();
			p.world = place(o.get("world").getAsString());
			p.dimension = o.get("dimension").getAsString();
			p.name = o.get("name").getAsString();
			p.x = o.get("x").getAsDouble();
			p.y = o.get("y").getAsDouble();
			p.z = o.get("z").getAsDouble();
			p.color = o.get("color").getAsInt();
			ALL.add(p);
		}
	}

	static JsonArray save() {
		JsonArray a = new JsonArray();
		for (Point p : ALL) {
			JsonObject o = new JsonObject();
			o.addProperty("world", p.world);
			o.addProperty("dimension", p.dimension);
			o.addProperty("name", p.name);
			o.addProperty("x", p.x);
			o.addProperty("y", p.y);
			o.addProperty("z", p.z);
			o.addProperty("color", p.color);
			a.add(o);
		}
		return a;
	}
}
