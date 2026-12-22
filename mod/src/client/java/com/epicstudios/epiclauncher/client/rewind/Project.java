package com.epicstudios.epiclauncher.client.rewind;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Everything the player set up in the editor for one recording. Saved as project.json. */
public final class Project {
	/** Camera modes. */
	public static final int PLAYER = 0, CHASE = 1, ORBIT = 2, FREE = 3;
	public static final String[] MODES = {"Player", "Chase", "Orbit", "Free"};

	/** A camera position. x, y and z only count in FREE mode, dist only in CHASE and ORBIT. */
	public static class Pose {
		public int mode;
		public double x, y, z;
		public float yaw, pitch, dist = 4, fov = 70;

		Pose copyFrom(Pose p) {
			mode = p.mode;
			x = p.x;
			y = p.y;
			z = p.z;
			yaw = p.yaw;
			pitch = p.pitch;
			dist = p.dist;
			fov = p.fov;
			return this;
		}
	}

	public static final class Key extends Pose {
		public double t;
		/** Playback speed from this keyframe until the next one. */
		public float speed = 1;
	}

	public static final class Title {
		public double start, end;
		public String text = "Your text";
		/** 0 top, 1 middle, 2 bottom. */
		public int place = 2;
		public float size = 2;
	}

	public int in, out = -1;
	public List<Key> keys = new ArrayList<>();
	public List<Title> titles = new ArrayList<>();
	public boolean hud = true, bars, fadeIn, fadeOut;
	public int size = 1, fps = 60, quality = 1;

	static Project load(Recording r) {
		Project p = null;
		try {
			if (Files.exists(r.projectFile())) p = Recording.GSON.fromJson(Files.readString(r.projectFile()), Project.class);
		} catch (IOException | RuntimeException e) {
			// a damaged project starts over; the recording itself is untouched
		}
		if (p == null) p = new Project();
		if (p.out < 0 || p.out > r.meta.ticks) p.out = r.meta.ticks;
		p.in = Math.max(0, Math.min(p.in, p.out - 1));
		if (p.keys == null) p.keys = new ArrayList<>();
		if (p.titles == null) p.titles = new ArrayList<>();
		p.sort();
		return p;
	}

	void save(Recording r) {
		Recording.write(r.projectFile(), Recording.GSON.toJson(this));
	}

	void sort() {
		keys.sort(Comparator.comparingDouble(k -> k.t));
	}

	private int before(double t) {
		int i = -1;
		while (i + 1 < keys.size() && keys.get(i + 1).t <= t) i++;
		return i;
	}

	float speedAt(double t) {
		int i = before(t);
		return i < 0 ? 1 : keys.get(i).speed;
	}

	/** Where the keyframes put the camera at this moment, or null without keyframes. */
	Pose poseAt(double t) {
		if (keys.isEmpty()) return null;
		int i = before(t);
		Pose out = new Pose();
		if (i < 0) return out.copyFrom(keys.get(0));
		Key a = keys.get(i);
		if (i + 1 >= keys.size() || a.mode == PLAYER || keys.get(i + 1).mode != a.mode) return out.copyFrom(a);
		Key b = keys.get(i + 1);
		// a smooth curve through the neighbouring keyframes of the same kind
		Key p = i > 0 && keys.get(i - 1).mode == a.mode ? keys.get(i - 1) : a;
		Key n = i + 2 < keys.size() && keys.get(i + 2).mode == a.mode ? keys.get(i + 2) : b;
		double f = (t - a.t) / Math.max(0.001, b.t - a.t);
		out.mode = a.mode;
		out.x = curve(p.x, a.x, b.x, n.x, p.t, a.t, b.t, n.t, f);
		out.y = curve(p.y, a.y, b.y, n.y, p.t, a.t, b.t, n.t, f);
		out.z = curve(p.z, a.z, b.z, n.z, p.t, a.t, b.t, n.t, f);
		float ya = near(a.yaw, 0), yb = near(b.yaw, ya), yp = near(p.yaw, ya), yn = near(n.yaw, yb);
		out.yaw = (float) curve(yp, ya, yb, yn, p.t, a.t, b.t, n.t, f);
		out.pitch = Math.max(-90, Math.min(90, (float) curve(p.pitch, a.pitch, b.pitch, n.pitch, p.t, a.t, b.t, n.t, f)));
		out.dist = Math.max(0.5f, (float) curve(p.dist, a.dist, b.dist, n.dist, p.t, a.t, b.t, n.t, f));
		out.fov = Math.max(5, Math.min(130, (float) curve(p.fov, a.fov, b.fov, n.fov, p.t, a.t, b.t, n.t, f)));
		return out;
	}

	/** The same angle, less than half a turn away from "to". */
	private static float near(float angle, float to) {
		float d = (angle - to) % 360;
		if (d > 180) d -= 360;
		if (d < -180) d += 360;
		return to + d;
	}

	/** Cubic Hermite with tangents that respect the time between keyframes. */
	private static double curve(double p, double a, double b, double n, double tp, double ta, double tb, double tn, double f) {
		double len = tb - ta;
		double ma = tb - tp > 0.001 ? (b - p) / (tb - tp) * len : b - a;
		double mb = tn - ta > 0.001 ? (n - a) / (tn - ta) * len : b - a;
		double f2 = f * f, f3 = f2 * f;
		return (2 * f3 - 3 * f2 + 1) * a + (f3 - 2 * f2 + f) * ma + (-2 * f3 + 3 * f2) * b + (f3 - f2) * mb;
	}

	/** Seconds the exported video will last. */
	double seconds() {
		double total = 0, t = in;
		while (t < out) {
			double next = out;
			for (Key k : keys) if (k.t > t && k.t < next) next = k.t;
			total += (next - t) / 20 / speedAt(t);
			t = next;
		}
		return total;
	}
}
