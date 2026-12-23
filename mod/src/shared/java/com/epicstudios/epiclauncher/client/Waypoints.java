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

	private Waypoints() {}

	static void load(JsonArray a) {
		ALL.clear();
		for (JsonElement e : a) {
			JsonObject o = e.getAsJsonObject();
			Point p = new Point();
			p.world = o.get("world").getAsString();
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
