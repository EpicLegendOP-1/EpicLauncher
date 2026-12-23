package com.epicstudios.epiclauncher.client.rewind;

import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.Page;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.GZIPInputStream;

/**
 * Plays a recording back inside the real game. This half keeps the time, reads the file and works
 * out the camera; the other half feeds the saved packets to Minecraft.
 */
public abstract class Playback {
	/** Entry types in data.bin.gz. */
	public static final int PACKET = 0, TICK = 1, ITEM = 2, EVENT = 3;

	private static Playback active;

	public final Recording recording;
	public Project project;
	/** The editor, which stays open while packets try to open other screens. */
	Page editor;
	protected boolean closing;
	private DataInputStream in;
	private boolean ended;
	private final Set<String> warned = new HashSet<String>();

	/** The last tick that was applied, and the two newest samples around the current moment. */
	protected int tick = -1;
	protected Sample prev, cur;
	private int seekTo = -1;
	private float seekPartial;
	private long seekStart;
	private int settle;
	private float partial;
	private long lastFrame = System.nanoTime();

	boolean paused = true;
	float speed = 1;
	/** The camera the player controls; keyframes are made from it. */
	final Project.Pose manual = new Project.Pose();
	/** True: the camera follows the keyframes. */
	boolean director;
	private float chaseYaw, chasePitch;
	private double chaseTime = Double.NaN;

	protected Playback(Recording recording, Project project) {
		this.recording = recording;
		this.project = project;
		manual.fov = ownFov();
	}

	/** The replay that is open in the editor, or null in normal play. */
	public static Playback active() {
		return active;
	}

	/** Must be called once, right after making it. */
	void start(Page editor) throws IOException {
		this.editor = editor;
		active = this;
		try {
			restart();
		} catch (IOException e) {
			close();
			throw e;
		} catch (RuntimeException e) {
			close();
			throw e;
		}
		director = !project.keys.isEmpty();
		Game.I.hitboxes(false);
		Game.I.chunkBorders(false);
		Game.I.actionBar("");
		seek(project.toSource(0));
	}

	// ---- what each Minecraft version does itself ----

	/** Opens a fresh connection that packet() feeds. */
	protected abstract void connect() throws IOException;

	/** Leaves the replayed world. */
	protected abstract void disconnect();

	protected abstract void packet(byte[] data);

	protected abstract void item(int slot, byte[] data) throws IOException;

	protected abstract void event(int type, long pos, int data);

	/** Puts the newest sample into the world. */
	protected abstract void applySample();

	/** Runs one tick of the game. */
	protected abstract void gameTick();

	/** After a jump, messages from the skipped part would all look new. */
	protected abstract void clearChat();

	protected abstract boolean inWorld();

	protected abstract float ownFov();

	protected abstract void view(boolean firstPerson, float yaw, float pitch);

	/** The player's eyes. */
	protected abstract double[] eye(float partial);

	/** How far the camera can go from the eyes to this point before a block is in the way, 0 to 1. */
	protected abstract double room(double[] eye, double[] to, double distance);

	/** Puts back what the replay changed. */
	protected abstract void restore();

	// ---- reading ----

	private void restart() throws IOException {
		in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(recording.data()), 1 << 16), 1 << 16));
		ended = false;
		tick = -1;
		prev = cur = null;
		connect();
	}

	private void closeStream() {
		try {
			if (in != null) in.close();
		} catch (IOException e) {
			// only reading, nothing is lost
		}
	}

	void close() {
		if (closing) return;
		closing = true;
		closeStream();
		disconnect();
		restore();
		active = null;
		if (Modules.HITBOXES.enabled()) Modules.HITBOXES.onEnable();
	}

	protected final void warn(String what, Throwable e) {
		if (warned.add(what)) Game.I.warn("Epic Rewind: \"" + what + "\" could not be replayed", e);
	}

	private byte[] bytes() throws IOException {
		byte[] b = new byte[in.readInt()];
		in.readFully(b);
		return b;
	}

	/** Reads up to and including the next tick. Returns false at the end of the recording. */
	private boolean readTick() {
		if (ended) return false;
		try {
			while (true) {
				int type = in.read();
				if (type == PACKET) packet(bytes());
				else if (type == TICK) {
					prev = cur;
					cur = Sample.read(in);
					if (prev == null) prev = cur;
					tick++;
					applySample();
					return true;
				} else if (type == ITEM) {
					int slot = in.readUnsignedByte();
					byte[] b = bytes();
					if (inWorld()) item(slot, b);
				} else if (type == EVENT) {
					int event = in.readInt();
					long pos = in.readLong();
					int data = in.readInt();
					if (!seeking() && inWorld()) event(event, pos, data);
				} else return end();
			}
		} catch (IOException e) {
			return end(); // the last seconds can be cut off when the game crashed
		} catch (RuntimeException e) {
			warn("tick", e);
			return end();
		}
	}

	private boolean end() {
		ended = true;
		if (tick + 1 < recording.meta.ticks) {
			recording.meta.ticks = Math.max(1, tick + 1);
			project.repair(recording.meta.ticks);
		}
		return false;
	}

	// ---- called by the game ----

	/** Start of a game tick while a replay is open. */
	public final void beginTick() {
		if (seeking() || settle > 0) return;
		readTick();
	}

	/** Called once per frame in place of the normal clock. Returns how many ticks to run. */
	public final int frame(ReplayTimer timer) {
		long now = System.nanoTime();
		float dt = Math.min(0.25f, (now - lastFrame) / 1e9f);
		lastFrame = now;
		if (Game.I.screen() != editor) Game.I.show(editor);
		if (seeking()) {
			long until = now + 60_000_000;
			while (tick < seekTo && System.nanoTime() < until) if (!readTick()) break;
			if (tick >= seekTo || ended) {
				partial = ended ? 0 : seekPartial;
				seekTo = -1;
				settle = 8;
			}
			timer.epic$partial(0);
			return 0;
		}
		if (settle > 0 && inWorld()) {
			// a few ticks without new data let every entity glide to where it belongs
			for (; settle > 0; settle--) gameTick();
			clearChat();
			chaseTime = Double.NaN;
			timer.epic$partial(partial);
		}
		if (Exporter.running() != null || paused || ended) return 0; // the exporter moves the clock itself
		Project.Part part = project.partAt(position());
		float step = dt * 20 * speed * part.speed;
		if (position() + step >= part.end) {
			Project.Part next = project.after(part);
			if (next == null) {
				paused = true;
				step = (float) Math.max(0, Math.min(0.999, part.end - 0.01 - position()));
			} else if (next.start - part.end > 0.01) {
				seek(next.start);
				return 0;
			}
		}
		return advance(timer, step);
	}

	final int advance(ReplayTimer timer, float step) {
		int ticks = timer.epic$advance(step);
		partial = (partial + step) % 1;
		return ticks;
	}

	/** Called right before the world is drawn. */
	public final void beforeDraw(float partial) {
		this.partial = partial;
		if (cur == null || !inWorld()) return;
		// 20 samples a second would look choppy, so the view turns smoothly between them
		view(pose(partial).mode == Project.PLAYER, turn(partial, prev.yaw, cur.yaw), prev.pitch + (cur.pitch - prev.pitch) * partial);
	}

	/** The field of view while a replay is open. */
	public static float fov(float normal) {
		if (active == null || active.cur == null) return normal;
		Project.Pose p = active.pose(active.partial);
		// the player's view keeps sprint and bow zoom, scaled to the chosen angle
		return p.mode == Project.PLAYER ? normal * p.fov / active.ownFov() : p.fov;
	}

	/** True when Minecraft's HUD should not be drawn. */
	public final boolean hidesHud() {
		return !project.hud || pose(partial).mode != Project.PLAYER;
	}

	/** Screens the replayed packets try to open are ignored. */
	public final boolean blocksScreen(Object page) {
		return !closing && page != editor;
	}

	// ---- editor ----

	public final boolean seeking() {
		return seekTo >= 0;
	}

	/** 0 to 1 while jumping. */
	float seekProgress() {
		return seekTo <= 0 ? 1 : Math.max(0, (tick + 1f) / (seekTo + 1f));
	}

	/** True when the jump takes long enough to tell the player. */
	boolean slowSeek() {
		return seeking() && System.nanoTime() - seekStart > 350_000_000;
	}

	protected final boolean settling() {
		return settle > 0;
	}

	boolean ready() {
		return inWorld() && !seeking() && cur != null;
	}

	/** Current moment in ticks of the recording. The picture shows the time between the last two ticks. */
	double position() {
		return seeking() ? seekTo + seekPartial : Math.max(0, tick) + partial;
	}

	void seek(double to) {
		to = Math.max(0, Math.min(to, recording.meta.ticks - 1));
		int t = (int) to;
		if (!seeking()) seekStart = System.nanoTime();
		if (t == tick && !ended) {
			seekTo = -1;
			seekPartial = partial = (float) (to - t);
			settle = 8;
			return;
		}
		if (t < tick || ended) {
			try {
				closeStream();
				disconnect();
				restart();
			} catch (IOException e) {
				warn("seek", e);
				return;
			}
		}
		seekPartial = (float) (to - t);
		seekTo = t;
	}

	protected final Project.Pose pose(float partial) {
		Project.Pose p = director ? project.poseAt(Math.max(0, tick) + partial) : null;
		return p == null ? manual : p;
	}

	/** Position and angles for the game's camera, or null for the player's own view. */
	public final double[] camera(float partial) {
		if (cur == null || !inWorld()) return null;
		Project.Pose p = pose(partial);
		if (p.mode == Project.PLAYER) return null;
		if (p.mode == Project.FREE) return new double[] {p.x, p.y, p.z, p.yaw, p.pitch};
		double[] eye = eye(partial);
		float yaw = p.yaw, pitch = p.pitch;
		if (p.mode == Project.CHASE) {
			// follows the player's direction with a little delay
			double now = Math.max(0, tick) + partial;
			float ty = turn(partial, prev.yaw, cur.yaw), tp = (prev.pitch + (cur.pitch - prev.pitch) * partial) * 0.5f;
			double dt = now - chaseTime;
			if (Double.isNaN(dt) || dt < 0 || dt > 20) {
				chaseYaw = ty;
				chasePitch = tp;
			} else {
				float k = 1 - (float) Math.exp(-dt * 0.35);
				chaseYaw = turn(k, chaseYaw, ty);
				chasePitch += (tp - chasePitch) * k;
			}
			chaseTime = now;
			yaw = chaseYaw + p.yaw;
			pitch = Math.max(-89, Math.min(89, chasePitch + p.pitch));
		}
		double[] d = direction(yaw, pitch);
		double[] at = {eye[0] - d[0] * p.dist, eye[1] - d[1] * p.dist, eye[2] - d[2] * p.dist};
		double room = room(eye, at, p.dist);
		return new double[] {eye[0] - d[0] * p.dist * room, eye[1] - d[1] * p.dist * room, eye[2] - d[2] * p.dist * room, yaw, pitch};
	}

	/** The direction something with these angles looks in. */
	static double[] direction(float yaw, float pitch) {
		double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
		return new double[] {-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p)};
	}

	float yaw() {
		return cur == null ? 0 : cur.yaw;
	}

	float pitch() {
		return cur == null ? 0 : cur.pitch;
	}

	/** Turns the short way round. */
	private static float turn(float t, float a, float b) {
		float d = (b - a) % 360;
		if (d > 180) d -= 360;
		if (d < -180) d += 360;
		return a + d * t;
	}
}
