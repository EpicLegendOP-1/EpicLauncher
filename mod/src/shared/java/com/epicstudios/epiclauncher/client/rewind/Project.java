package com.epicstudios.epiclauncher.client.rewind;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Everything the player set up in the editor for one recording or clip. */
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
		/** Only read, from before parts had a speed. */
		private float speed = 1;
	}

	public static final class Title {
		public double start, end;
		/** Replaced by the first letter that is typed. */
		static final String EXAMPLE = "Your text";
		public String text = EXAMPLE;
		/** 0 top, 1 middle, 2 bottom. */
		public int place = 2;
		public float size = 2;
		public int color = 0xFFFFFF;
		/** A dark box behind the text. */
		public boolean box;
	}

	/** A piece of the recording that is kept, in ticks. The video plays all parts one after another. */
	public static final class Part {
		public double start, end;
		public float speed = 1;

		Part(double start, double end, float speed) {
			this.start = start;
			this.end = end;
			this.speed = speed;
		}

		/** Length in the video, in ticks. */
		public double length() {
			return (end - start) / speed;
		}
	}

	public static final String[] TINTS = {"None", "Warm", "Cool", "Pink", "Dark"};
	static final int[] TINT = {0, 0x30FF9A3C, 0x2C3C8CFF, 0x28FF5CAA, 0x50000000};

	/** Always in order and never overlapping. */
	public List<Part> parts;
	public List<Key> keys = new ArrayList<Key>();
	public List<Title> titles = new ArrayList<Title>();
	/** Mods the player switched on or off for this video; the others are as recorded. */
	public Map<String, Boolean> mods = new LinkedHashMap<String, Boolean>();
	/** Menus and the mouse, as they were on screen. */
	public boolean menus = true;
	/** One of SHADERS in lower case, "pack:" and the name of a shader pack, or empty. */
	public String shader = "";
	/** File names of the resource packs in this video, the strongest last; null for the ones the player uses anyway. */
	public List<String> packs;
	/** Built in; mod/tools/looks.py makes their files. */
	public static final String[] SHADERS = {"Vivid", "Cinematic", "Golden Hour", "Dreamy", "Moonlight", "Neon", "Vintage", "Noir", "Cartoon"};
	public boolean hud = true, bars, fadeIn, fadeOut, fadeCuts;
	public int tint;
	/** The game's sounds, not music or voices. */
	public boolean sound = true;
	public int size = 1, fps = 60, quality = 1;
	/** From before a video could have more than one part. Only read. */
	private Integer in, out;

	private static Path file(Recording r, Recording.Clip clip) {
		return clip == null ? r.projectFile() : r.dir.resolve("project-" + clip.start + "-" + clip.end + ".json");
	}

	static Project parse(String json, int ticks) {
		Project p = Recording.GSON.fromJson(json, Project.class);
		if (p == null) p = new Project();
		p.repair(ticks);
		return p;
	}

	String json() {
		return Recording.GSON.toJson(this);
	}

	/** Never edited; the replay may leave out the empty world at the start. */
	transient boolean fresh;

	/** Every clip has its own edit; "clip" is null for the whole recording. */
	static Project load(Recording r, Recording.Clip clip) {
		Path f = file(r, clip);
		Project p = null;
		try {
			if (Files.exists(f)) p = parse(new String(Files.readAllBytes(f), StandardCharsets.UTF_8), r.meta.ticks);
		} catch (IOException e) {
			// starts over below
		} catch (RuntimeException e) {
			// a damaged project starts over; the recording itself is untouched
		}
		if (p == null) {
			p = new Project();
			p.fresh = clip == null;
			if (clip != null) {
				p.parts = new ArrayList<Part>();
				p.parts.add(new Part(clip.start, clip.end, 1));
			}
			p.repair(r.meta.ticks);
		}
		return p;
	}

	void save(Recording r, Recording.Clip clip) {
		Recording.write(file(r, clip), json());
	}

	/** Makes sure everything lies inside the recording. */
	void repair(int ticks) {
		if (keys == null) keys = new ArrayList<Key>();
		if (titles == null) titles = new ArrayList<Title>();
		if (shader == null) shader = "";
		if (mods == null) mods = new LinkedHashMap<String, Boolean>();
		sort();
		if (parts == null) {
			// an edit from an older version: one part, with the speed kept in the keyframes
			parts = new ArrayList<Part>();
			double from = in == null ? 0 : in, to = out == null || out < 0 ? ticks : out;
			float speed = 1;
			for (Key k : keys) {
				if (k.speed == speed) continue;
				if (k.t > from + 1 && k.t < to - 1) {
					parts.add(new Part(from, k.t, speed));
					from = k.t;
				}
				if (k.t < to) speed = k.speed;
			}
			parts.add(new Part(from, to, speed));
		}
		in = out = null;
		double last = 0;
		for (Iterator<Part> i = parts.iterator(); i.hasNext();) {
			Part p = i.next();
			p.start = Math.max(last, p.start);
			p.end = Math.min(ticks, p.end);
			if (!(p.speed > 0.01f)) p.speed = 1;
			if (p.end - p.start < 0.5) i.remove();
			else last = p.end;
		}
		if (parts.isEmpty()) parts.add(new Part(0, Math.max(1, ticks), 1));
		tint = Math.max(0, Math.min(TINTS.length - 1, tint));
		size = Math.max(0, Math.min(Exporter.SIZES.length - 1, size));
		quality = Math.max(0, Math.min(2, quality));
		if (fps < 10 || fps > 240) fps = 60;
	}

	void sort() {
		Collections.sort(keys, new Comparator<Key>() {
			@Override public int compare(Key a, Key b) { return Double.compare(a.t, b.t); }
		});
	}

	// ---- video time and recording time, both in ticks ----

	/** The part that plays at this moment of the recording; in a gap, the one after it. */
	Part partAt(double t) {
		for (Part p : parts) if (t < p.end - 1e-4) return p;
		return parts.get(parts.size() - 1);
	}

	Part after(Part p) {
		int i = parts.indexOf(p) + 1;
		return i < parts.size() ? parts.get(i) : null;
	}

	/** Length of the video. */
	double length() {
		double l = 0;
		for (Part p : parts) l += p.length();
		return l;
	}

	double toVideo(double t) {
		double v = 0;
		for (Part p : parts) {
			if (t < p.start) return v;
			if (t < p.end) return v + (t - p.start) / p.speed;
			v += p.length();
		}
		return v;
	}

	double toSource(double v) {
		for (Part p : parts) {
			double l = p.length();
			if (v < l - 1e-6) return p.start + Math.max(0, v) * p.speed;
			v -= l;
		}
		return parts.get(parts.size() - 1).end - 0.01;
	}

	private int before(double t) {
		int i = -1;
		while (i + 1 < keys.size() && keys.get(i + 1).t <= t) i++;
		return i;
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
		return length() / 20;
	}
}
