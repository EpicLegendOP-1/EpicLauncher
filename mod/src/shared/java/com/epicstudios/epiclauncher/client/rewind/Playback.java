package com.epicstudios.epiclauncher.client.rewind;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.Page;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.GZIPInputStream;

/**
 * Plays a recording back inside the real game. This half keeps the time, reads the file and works
 * out the camera; the other half feeds the saved packets to Minecraft.
 */
public abstract class Playback {
	/** Entry types in data.bin.gz. */
	public static final int PACKET = 0, TICK = 1, ITEM = 2, EVENT = 3, NUMBERS = 4, MODS = 5, LOOKS = 6, SCREEN = 7, MOUSE = 8, TAPE = 9, MENU_ITEM = 10, SOUND = 11;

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
	/** So many ticks from the start the ground may be missing. */
	private static final int GROUND = 400;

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

	/**
	 * Called when the game would crash. A replay that can't go on is closed and its editor says why; true means
	 * that the game can go on.
	 */
	public static boolean survive(Throwable e) {
		Playback p = active;
		if (p == null || p.closing) return false;
		Game.I.warn("Epic Rewind had to stop the replay of " + p.recording.dir, e);
		Page editor = p.editor;
		try {
			Exporter.drop();
			p.close();
		} catch (RuntimeException again) {
			Game.I.warn("Epic Rewind could not tidy up", again);
		} finally {
			active = null;
			Seen.now = null;
		}
		if (editor instanceof EditorPage) ((EditorPage) editor).fail(reason(e));
		Game.I.show(editor);
		return true;
	}

	/** What to tell the player. */
	static String reason(Throwable e) {
		for (Throwable t = e; t != null; t = t.getCause()) if (t instanceof OutOfMemoryError) return "Not enough memory for this replay. Give Minecraft more memory in Epic Client.";
		return "This recording can't be played. The reason is in the game's log.";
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
		} catch (Error e) {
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

	/** Plays a sound of the game at a place in the world. */
	protected abstract void sound(String event, String category, float volume, float pitch, double x, double y, double z);

	/** Puts the newest sample into the world. */
	protected abstract void applySample();

	/** Runs one tick of the game. */
	protected abstract void gameTick();

	/** After a jump, messages from the skipped part would all look new. */
	protected abstract void clearChat();

	protected abstract boolean inWorld();

	protected abstract float ownFov();

	/** 0 first person, 1 from behind, 2 from the front. */
	protected abstract void view(int perspective, float yaw, float pitch);

	/** The player's eyes. */
	protected abstract double[] eye(float partial);

	/** How far the camera can go from the eyes to this point before a block is in the way, 0 to 1. */
	protected abstract double room(double[] eye, double[] to, double distance);

	/** Opens a Minecraft screen of this kind (see Rewind.screenKind) for drawScreen, or closes it when "kind" is empty. */
	protected abstract void showScreen(String kind);

	/** Puts an item into a slot of the open container; -1 is the mouse. */
	protected abstract void menuItem(int slot, byte[] data) throws IOException;

	/** Draws the screen opened by showScreen. Returns false when it could not be made. */
	protected abstract boolean drawScreen(Gfx g, int mouseX, int mouseY);

	/** Lets Minecraft's own post effect "epiclauncher:(name)" change the picture of the world, or none when it is empty. Called every frame. */
	protected abstract void look(String name);

	private String pack;

	/** Loading a pack takes a moment and must not happen while the world is being drawn. */
	private void shaderPack() {
		String want = project.shader.startsWith("pack:") ? project.shader.substring(5) : "";
		if (want.equals(pack)) return;
		pack = want;
		ShaderPacks.use(want);
		if (!want.isEmpty() && !ShaderPacks.loaded()) notice = "Iris could not load this shader pack.";
	}

	/** Something the editor should tell the player, or null. */
	String notice;
	private List<String> packs;
	private boolean packsLoading, newFiles;

	/** A pack of the edit that was missing may be there now. */
	void newFiles(boolean shaders) {
		if (shaders) pack = null;
		else newFiles = true;
	}

	/** The resource packs of the edit. Minecraft shows its loading screen for a few seconds after a change. */
	private void resourcePacks() {
		List<String> want = project.packs;
		if (want == null ? packs != null : newFiles || !want.equals(packs)) {
			newFiles = false;
			packs = want == null ? null : new ArrayList<String>(want);
			Rewind.I.packs(packs);
			packsLoading = packs != null;
		} else if (packsLoading && !Rewind.I.loading()) {
			packsLoading = false;
			List<String> on = Rewind.I.packs();
			for (String p : packs) if (!on.contains(p)) notice = "Minecraft could not load " + p + ".";
		}
	}

	/** Puts back what the replay changed. */
	protected abstract void restore();

	// ---- reading ----

	private void restart() throws IOException {
		in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(recording.data()), 1 << 16), 1 << 16));
		ended = false;
		tick = -1;
		prev = cur = null;
		numbers = null;
		Seen.now = null;
		mods = null;
		looks = nextLooks = null;
		screen = "";
		tape = null;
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
		look("");
		ShaderPacks.restore();
		disconnect();
		if (packs != null) Rewind.I.packs(null);
		restore();
		active = null;
		Seen.now = null;
		Modules.FREELOOK.replay(false, 0, 0);
		if (Modules.HITBOXES.enabled()) Modules.HITBOXES.onEnable();
	}

	protected final void warn(String what, Throwable e) {
		if (warned.add(what)) Game.I.warn("Epic Rewind: \"" + what + "\" could not be replayed", e);
	}

	private byte[] bytes() throws IOException {
		int n = in.readInt();
		if (n < 0 || n > 64 << 20) throw new IOException("The recording is damaged"); // packets are at most 8 MB
		byte[] b = new byte[n];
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
					looks = nextLooks;
					nextLooks = null;
					Seen.show(numbers);
					lastX = mouseX;
					lastY = mouseY;
					mouseX = nextX;
					mouseY = nextY;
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
				} else if (type == SOUND) {
					String event = in.readUTF(), category = in.readUTF();
					float volume = in.readFloat(), pitch = in.readFloat();
					double x = in.readDouble(), y = in.readDouble(), z = in.readDouble();
					if (!seeking() && inWorld()) sound(event, category, volume, pitch, x, y, z);
				} else if (type == NUMBERS) {
					if (numbers == null) numbers = new float[Seen.COUNT];
					for (int n = in.readUnsignedByte(); n > 0; n--) {
						int i = in.readUnsignedByte();
						float v = in.readFloat();
						if (i < numbers.length) numbers[i] = v;
					}
				} else if (type == MODS) {
					mods = new HashSet<String>();
					for (int n = in.readUnsignedShort(); n > 0; n--) mods.add(in.readUTF());
				} else if (type == LOOKS) {
					nextLooks = new float[in.readUnsignedByte() * 3];
					for (int i = 0; i < nextLooks.length; i++) nextLooks[i] = in.readFloat();
				} else if (type == SCREEN) {
					screen = in.readUTF();
					tape = null;
					nextX = -1;
					if (inWorld()) showScreen(screen.startsWith("epic:") ? "" : screen);
				} else if (type == MOUSE) {
					nextX = in.readFloat();
					nextY = in.readFloat();
					if (mouseX < 0) {
						mouseX = nextX;
						mouseY = nextY;
					}
				} else if (type == TAPE) {
					tapeW = in.readUnsignedShort();
					tapeH = in.readUnsignedShort();
					tape = bytes();
				} else if (type == MENU_ITEM) {
					int slot = in.readShort();
					byte[] b = bytes();
					if (inWorld()) menuItem(slot, b);
				} else return end();
			}
		} catch (IOException e) {
			return end(); // the last seconds can be cut off when the game crashed
		} catch (RuntimeException e) {
			warn("tick", e);
			return end();
		}
	}

	/**
	 * A recording that begins with joining a world has no ground for the first moments, which looks like a replay
	 * that doesn't load. A new edit starts where the ground is there. False while it is still looking.
	 */
	private boolean startAtGround() {
		if (!ended && tick < Math.min(GROUND, recording.meta.ticks / 2)) {
			if (!inWorld() || !Game.I.ground()) {
				seekTo = tick + 1;
				return false;
			}
		} else if (tick > 0) { // it never came, so nothing is left out
			project.fresh = false;
			seek(0);
			return false;
		}
		project.fresh = false;
		if (tick > 0) {
			project.parts.get(0).start = tick;
			if (editor instanceof EditorPage) ((EditorPage) editor).trimmed();
		}
		return true;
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
		if (inWorld()) {
			shaderPack();
			resourcePacks();
		}
		if (seeking()) {
			long until = now + 60_000_000;
			while (tick < seekTo && System.nanoTime() < until) if (!readTick()) break;
			if (tick >= seekTo || ended) {
				if (project.fresh && !startAtGround()) {
					timer.epic$partial(0);
					return 0;
				}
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
		if (Rewind.I.loading()) {
			Rewind.I.tickLoading();
			return 0;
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
		float yaw = turn(partial, prev.yaw, cur.yaw), pitch = prev.pitch + (cur.pitch - prev.pitch) * partial;
		boolean own = pose(partial).mode == Project.PLAYER, free = own && Seen.now != null && Seen.now[Seen.FREELOOK] > 0;
		float[] l = own ? look(partial, yaw, pitch, free) : null;
		Modules.FREELOOK.replay(free, l == null ? yaw : l[0], l == null ? pitch : l[1]);
		if (l != null && !free) {
			yaw = l[0];
			pitch = l[1];
		}
		view(own ? Seen.or(Seen.PERSPECTIVE, 0) : 1, yaw, pitch);
		look(project.shader.startsWith("pack:") ? "" : project.shader);
	}

	/** Where the camera looked at this moment between two ticks: the frames of the recording say more than the ticks. */
	private float[] look(float t, float yaw, float pitch, boolean free) {
		float[] l = looks;
		if (l == null || l.length < 3) return free ? new float[] {Modules.FREELOOK.yaw(), Modules.FREELOOK.pitch()} : null;
		float t0 = 0, y0 = free ? l[1] : prev.yaw, p0 = free ? l[2] : prev.pitch;
		for (int i = 0; i <= l.length; i += 3) {
			boolean last = i == l.length;
			float t1 = last ? 1 : l[i], y1 = last ? free ? y0 : cur.yaw : l[i + 1], p1 = last ? free ? p0 : cur.pitch : l[i + 2];
			if (t <= t1 || last) {
				float k = t1 - t0 < 0.001f ? 1 : Math.min(1, (t - t0) / (t1 - t0));
				return new float[] {turn(k, y0, y1), p0 + (p1 - p0) * k};
			}
			t0 = t1;
			y0 = y1;
			p0 = p1;
		}
		return null;
	}

	// ---- the HUD of the recording ----

	private float[] numbers;
	/** Ids of the mods that were on; null in recordings from before 1.4.2. */
	private Set<String> mods;
	private float[] looks, nextLooks;
	private String screen = "";
	private byte[] tape;
	private int tapeW, tapeH;
	private float mouseX = -1, mouseY, lastX = -1, lastY, nextX = -1, nextY;

	/** Mods that can be seen in a video; the others keep the player's own setting. */
	static boolean visible(Module m) {
		return m != Modules.ZOOM && m != Modules.FREELOOK && (m.category == Module.Category.HUD || m.category == Module.Category.VISUAL);
	}

	public final boolean shows(Module m) {
		if (!visible(m)) return m.switchedOn();
		Boolean own = project.mods.get(m.id);
		return own != null ? own : mods == null ? m.switchedOn() : mods.contains(m.id);
	}

	/** False while the HUD editor is open in the recording, because its own picture has all boxes. */
	public final boolean showsMods() {
		return !project.menus || !screen.startsWith("epic:") || !screen.endsWith("hud") || tape == null;
	}

	/** See Stats.held. */
	public final boolean held(int bit) {
		if (cur == null) return false;
		return bit < 16 ? cur.has(1 << bit) : (Seen.or(Seen.BUTTONS, 0) >> bit - 16 & 1) != 0;
	}

	/** The menu that was open, with the mouse. */
	public final void drawScreen(Gfx g) {
		if (!project.menus || screen.isEmpty()) return;
		float x = lastX < 0 || mouseX < 0 ? mouseX : lastX + (mouseX - lastX) * partial, y = lastX < 0 ? mouseY : lastY + (mouseY - lastY) * partial;
		x *= g.width();
		y *= g.height();
		g.layer();
		if (screen.startsWith("epic:")) {
			if (tape == null) return;
			if (!screen.contains("clear")) g.gradient(0, 0, g.width(), g.height(), 0x90101010, 0xB0101010);
			g.push(0, 0, g.width() / (float) Math.max(1, tapeW));
			try {
				Tape.play(tape, g);
			} catch (IOException e) {
				warn("menu", e);
			}
			g.pop();
		} else {
			try {
				if (!drawScreen(g, (int) x, (int) y)) {
					g.gradient(0, 0, g.width(), g.height(), 0xC0101010, 0xD0101010);
					String title = screen.substring(screen.indexOf(':') + 1);
					g.centeredText(title, g.width() / 2, g.height() / 2 - 4, 0xFFFFFFFF);
				}
			} catch (RuntimeException e) {
				warn("screen " + screen, e);
			}
		}
		if (mouseX < 0) return;
		g.layer();
		g.push(x, y, 0.75f);
		for (int i = 0; i < 10; i++) {
			g.fill(0, i, i + 2, i + 1, 0xFF000000);
			if (i > 0 && i < 9) g.fill(1, i, i + 1, i + 1, 0xFFFFFFFF);
		}
		g.fill(0, 10, 4, 12, 0xFF000000);
		g.fill(1, 9, 3, 11, 0xFFFFFFFF);
		g.pop();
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
		return !project.hud || pose(partial).mode != Project.PLAYER || Seen.or(Seen.HIDDEN, 0) != 0;
	}

	/** Screens the replayed packets try to open are ignored. */
	public final boolean blocksScreen(Object page) {
		return !closing && page != editor;
	}

	// ---- editor ----

	public final boolean seeking() {
		return seekTo >= 0;
	}

	/** True while the picture changes. */
	public final boolean moving() {
		return !paused && !ended && !seeking();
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

	/** Where sounds are heard: the camera's place and its direction. */
	final double[] ear() {
		double[] c = camera(partial);
		if (c != null) return c;
		double[] e = eye(partial);
		// seen from the front, left and right change places
		return new double[] {e[0], e[1], e[2], turn(partial, prev.yaw, cur.yaw) + (Seen.or(Seen.PERSPECTIVE, 0) == 2 ? 180 : 0)};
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
