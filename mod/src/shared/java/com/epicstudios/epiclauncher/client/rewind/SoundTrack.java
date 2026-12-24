package com.epicstudios.epiclauncher.client.rewind;

import com.epicstudios.epiclauncher.client.Game;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * The sound of a video. An export runs slower or faster than the game, so its sounds can't be heard and
 * recorded. Instead, everything the replay wants to play comes here, and for each frame this notes how loud every
 * sound is on the left and on the right. The launcher mixes the sound files from that (see renderer/video.js).
 */
public final class SoundTrack {
	/** One of Minecraft's sounds, already matched with a file. */
	public abstract static class Sound {
		/** Minecraft's own object. */
		public final Object instance;

		protected Sound(Object instance) { this.instance = instance; }

		/** The name and category that a "stop sound" packet uses. */
		public abstract String event();

		public abstract String category();

		public abstract String file();

		public abstract InputStream open() throws IOException;

		public abstract boolean loops();

		/** Ticks between two rounds. */
		public abstract int delay();

		/** True for sounds that change while they play. */
		public abstract boolean ticks();

		public abstract void tick();

		public abstract boolean stopped();

		/** 0 to 1, with the player's volume for this category but without the master volume. */
		public abstract float volume();

		public abstract float pitch();

		public abstract double x();

		public abstract double y();

		public abstract double z();

		/** True when the position counts from the listener. */
		public abstract boolean relative();

		/** How far away it can be heard, or 0 when the distance doesn't matter. */
		public abstract float range();
	}

	private static final class Clip {
		int id;
		/** In seconds; 0 when the file is missing. */
		double length;
	}

	private static final class Voice {
		int id, first;
		Sound sound;
		Clip clip;
		/** Seconds of the file that were played. */
		double at;
		/** Waiting for its next round, in ticks. */
		int wait;
		/** Over: it goes silent in the next frame. Gone: that is done. */
		boolean over, gone;
		float volume, pitch, range;
		double x, y, z;
		/** Left, right and pitch for each frame since "first". */
		float[] frames = new float[96];
		int count;

		void read() {
			volume = sound.volume();
			pitch = sound.pitch();
			x = sound.x();
			y = sound.y();
			z = sound.z();
			range = sound.range();
		}

		void add(float l, float r) {
			if (count + 3 > frames.length) frames = java.util.Arrays.copyOf(frames, frames.length * 2);
			frames[count++] = l;
			frames[count++] = r;
			frames[count++] = pitch;
		}
	}

	private static volatile SoundTrack now;

	private final int fps;
	private final boolean wanted;
	private final List<Voice> voices = new ArrayList<Voice>();
	private final Map<String, Clip> clips = new HashMap<String, Clip>();
	private final Map<Integer, byte[]> fresh = new java.util.LinkedHashMap<Integer, byte[]>();
	private final ConcurrentLinkedQueue<byte[]> done = new ConcurrentLinkedQueue<byte[]>();
	private int nextVoice, frame;
	/** True while recorded time passes; on the way to a part only sounds that go on and on are kept. */
	private boolean open;

	private SoundTrack(int fps, boolean wanted) {
		this.fps = fps;
		this.wanted = wanted;
	}

	/** From here on the game's sounds go into the video. When they are not wanted, they are only kept quiet. */
	static SoundTrack start(int fps, boolean wanted) {
		Rewind.I.quiet();
		return now = new SoundTrack(fps, wanted);
	}

	void end() {
		if (now == this) now = null;
	}

	/** The track that takes the game's sounds, or null while they are played as always. */
	public static SoundTrack now() {
		return now;
	}

	void open(boolean open) {
		this.open = open;
	}

	// ---- called in place of Minecraft's sound engine ----

	public void play(Sound s) {
		if (!wanted || !open && !s.loops()) return;
		Voice v = new Voice();
		v.id = nextVoice++;
		v.sound = s;
		v.read();
		if (v.volume <= 0 && !s.ticks()) return;
		v.clip = clip(s);
		if (v.clip.length <= 0) return;
		v.first = frame % fps;
		voices.add(v);
	}

	public boolean playing(Object instance) {
		for (Voice v : voices) if (!v.over && v.sound.instance == instance) return true;
		return false;
	}

	public void stop(Object instance) {
		for (Voice v : voices) if (v.sound.instance == instance) v.over = true;
	}

	/** Null stands for every name or category. */
	public void stop(String event, String category) {
		for (Voice v : voices) if ((event == null || event.equals(v.sound.event())) && (category == null || category.equals(v.sound.category()))) v.over = true;
	}

	/** Once per tick of the game. */
	public void tick() {
		// a sound may start others or stop itself
		for (Voice v : new ArrayList<Voice>(voices)) {
			if (v.over) continue;
			if (v.sound.ticks()) {
				v.sound.tick();
				if (v.sound.stopped()) {
					v.over = true;
					continue;
				}
				v.read();
			}
			if (v.wait > 0 && --v.wait == 0) {
				v.over = v.gone = true;
				play(v.sound);
			}
		}
	}

	/** The video jumps to another part: what was heard there ends. */
	void cut() {
		for (Voice v : voices) if (!v.sound.loops()) v.over = true;
	}

	// ---- called for every frame of the video ----

	/** "ear" is where the camera is and the direction it looks in, in degrees. */
	void frame(double[] ear, boolean last) {
		double yaw = Math.toRadians(ear[3]), rx = -Math.cos(yaw), rz = -Math.sin(yaw);
		for (Voice v : voices) {
			if (v.wait > 0 || v.gone) continue;
			if (v.over) v.gone = true;
			float l = 0, r = 0;
			if (!v.over) {
				double dx = v.x, dy = v.y, dz = v.z, side = dx;
				if (!v.sound.relative()) {
					dx -= ear[0];
					dy -= ear[1];
					dz -= ear[2];
					side = dx * rx + dz * rz;
				}
				double far = Math.sqrt(dx * dx + dy * dy + dz * dz);
				double loud = v.volume * (v.range <= 0 ? 1 : Math.max(0, 1 - far / v.range));
				// from one side it is still heard on the other a little, and right at the ear it has no side
				double pan = v.range <= 0 && !v.sound.relative() || far < 0.001 ? 0 : side / Math.max(1, far) * 0.75;
				double a = (pan + 1) * Math.PI / 4;
				l = (float) (loud * Math.cos(a) * Math.sqrt(2));
				r = (float) (loud * Math.sin(a) * Math.sqrt(2));
			}
			v.add(l, r);
			v.at += v.pitch / fps;
			if (v.at >= v.clip.length && !(v.sound.loops() && v.sound.delay() == 0)) {
				if (v.sound.loops() && !v.over) v.wait = v.sound.delay();
				else v.over = v.gone = true;
			}
		}
		frame++;
		if (frame % fps == 0 || last) pack((frame - 1) % fps + 1);
	}

	/** Writes one second down for the launcher. */
	private void pack(int length) {
		if (!wanted) return;
		try {
			ByteArrayOutputStream b = new ByteArrayOutputStream(8192);
			DataOutputStream o = new DataOutputStream(b);
			o.writeInt(fresh.size());
			for (Map.Entry<Integer, byte[]> c : fresh.entrySet()) {
				o.writeInt(c.getKey());
				o.writeInt(c.getValue().length);
				o.write(c.getValue());
			}
			fresh.clear();
			int n = 0;
			for (Voice v : voices) if (v.count > 0) n++;
			o.writeInt(length);
			o.writeInt(n);
			for (Iterator<Voice> i = voices.iterator(); i.hasNext();) {
				Voice v = i.next();
				if (v.count > 0) {
					o.writeInt(v.id);
					o.writeInt(v.clip.id);
					o.writeInt(v.sound.loops() && v.sound.delay() == 0 ? 1 : 0);
					o.writeInt(v.first);
					o.writeInt(v.count / 3);
					for (int k = 0; k < v.count; k++) o.writeFloat(v.frames[k]);
				}
				v.first = v.count = 0;
				if (v.gone) i.remove();
			}
			done.add(b.toByteArray());
		} catch (IOException e) {
			throw new IllegalStateException(e); // writing to memory can't fail
		}
	}

	/** The next second that is complete, or null. Any thread. */
	byte[] next() {
		return done.poll();
	}

	private Clip clip(Sound s) {
		Clip c = clips.get(s.file());
		if (c != null) return c;
		c = new Clip();
		c.id = clips.size();
		clips.put(s.file(), c);
		try (InputStream in = s.open()) {
			ByteArrayOutputStream b = new ByteArrayOutputStream(1 << 16);
			byte[] part = new byte[1 << 14];
			for (int n; (n = in.read(part)) > 0;) b.write(part, 0, n);
			byte[] ogg = b.toByteArray();
			c.length = length(ogg);
			if (c.length > 0) fresh.put(c.id, ogg);
		} catch (IOException | RuntimeException e) {
			Game.I.warn("Epic Rewind could not read the sound " + s.file(), e);
		}
		return c;
	}

	/** Seconds in an Ogg Vorbis file: the last page says how many samples there are. */
	static double length(byte[] b) {
		int rate = 0;
		for (int i = 0; i + 16 < b.length && i < 200; i++) if (b[i] == 1 && b[i + 1] == 'v' && b[i + 2] == 'o' && b[i + 3] == 'r' && b[i + 4] == 'b' && b[i + 5] == 'i' && b[i + 6] == 's') {
			rate = (int) little(b, i + 12, 4);
			break;
		}
		if (rate <= 0) return 0;
		for (int i = b.length - 27; i >= 0; i--) if (b[i] == 'O' && b[i + 1] == 'g' && b[i + 2] == 'g' && b[i + 3] == 'S') return Math.max(0, little(b, i + 6, 8)) / (double) rate;
		return 0;
	}

	private static long little(byte[] b, int at, int bytes) {
		long v = 0;
		for (int i = bytes - 1; i >= 0; i--) v = v << 8 | b[at + i] & 255;
		return v;
	}
}
