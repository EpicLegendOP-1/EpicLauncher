package com.epicstudios.epiclauncher.client.rewind;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.Page;
import com.epicstudios.epiclauncher.client.Stats;
import com.epicstudios.epiclauncher.client.ui.HudEditor;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.zip.Deflater;
import java.util.zip.GZIPOutputStream;

/**
 * A recording in progress. No picture is captured while playing, so the frame rate is not touched:
 * the network thread copies bytes, and a background thread compresses and saves them. The code for
 * each Minecraft version adds what it hears and sees.
 */
public abstract class Session implements Rewind.Take {
	private static final long MAX_BYTES = 1_500_000_000L;
	private static final byte[] END = new byte[0], SAVE = new byte[1];

	private static volatile Session current;

	private final Recording recording;
	private final LinkedBlockingQueue<byte[]> queue = new LinkedBlockingQueue<byte[]>();
	private volatile boolean closed, done;
	private long written;
	// only used on the game thread
	private int ticks;
	private int clipStart = -1;
	private final ByteArrayOutputStream scratch = new ByteArrayOutputStream(128);

	/** Makes the folder and begins to write; a session that is still running is closed. */
	protected Session(Recording.Meta meta) throws IOException {
		meta.minecraft = Recording.gameVersion();
		meta.server = Game.I.server();
		meta.started = System.currentTimeMillis();
		String name = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
		Path dir = Recording.root().resolve(name);
		for (int i = 2; Files.exists(dir); i++) dir = Recording.root().resolve(name + "_" + i);
		Files.createDirectories(dir);
		Session old = current;
		if (old != null) old.close();
		recording = new Recording(dir, meta);
		recording.save();
		Thread t = new Thread(new Runnable() {
			@Override public void run() { writeLoop(); }
		}, "Epic Rewind writer");
		t.setDaemon(true);
		t.setPriority(Thread.MIN_PRIORITY);
		t.start();
		current = this;
	}

	/** The recording of the world the player is in, or null. */
	public static Session active() {
		Session s = current;
		return s == null || s.closed ? null : s;
	}

	public final boolean closed() {
		return closed;
	}

	/** An entry with room for a packet of this size, which goes in at PACKET_START. */
	public static byte[] packetEntry(int size) {
		byte[] e = new byte[size + PACKET_START];
		e[0] = Playback.PACKET;
		e[1] = (byte) (size >>> 24);
		e[2] = (byte) (size >>> 16);
		e[3] = (byte) (size >>> 8);
		e[4] = (byte) size;
		return e;
	}

	public static final int PACKET_START = 5;

	/** Any thread, but always the same one, because the order counts. */
	public final void packet(byte[] entry) {
		if (!closed) queue.add(entry);
	}

	// ---- game thread ----

	private DataOutputStream entry(int type) {
		scratch.reset();
		scratch.write(type);
		return new DataOutputStream(scratch);
	}

	protected final void item(int slot, byte[] data) throws IOException {
		DataOutputStream o = entry(Playback.ITEM);
		o.writeByte(slot);
		o.writeInt(data.length);
		o.write(data);
		queue.add(scratch.toByteArray());
	}

	/** Effects the player causes (like breaking a block) are only known on this side. */
	public final void event(int type, long pos, int data) {
		clicking = false; // the event makes its own sound
		try {
			DataOutputStream o = entry(Playback.EVENT);
			o.writeInt(type);
			o.writeLong(pos);
			o.writeInt(data);
			queue.add(scratch.toByteArray());
		} catch (IOException e) {
			// writing to memory can't fail
		}
	}

	/** True while the game handles the player's clicks. */
	private static boolean clicking;

	/** Sounds of clicks, like hitting or placing a block, are only made on this side. The replay makes all others again. */
	public static void clicking(boolean on) {
		clicking = on;
	}

	/** The session that needs to know about a sound that starts now, or null. */
	public static Session listening() {
		return clicking ? active() : null;
	}

	public final void sound(String event, String category, float volume, float pitch, double x, double y, double z) {
		try {
			DataOutputStream o = entry(Playback.SOUND);
			o.writeUTF(event);
			o.writeUTF(category);
			o.writeFloat(volume);
			o.writeFloat(pitch);
			o.writeDouble(x);
			o.writeDouble(y);
			o.writeDouble(z);
			queue.add(scratch.toByteArray());
		} catch (IOException e) {
			// writing to memory can't fail
		}
	}

	protected final void sample(Sample s) throws IOException {
		extras();
		s.write(entry(Playback.TICK));
		queue.add(scratch.toByteArray());
		recording.meta.ticks = ++ticks;
	}

	// ---- what only this side sees: numbers, mods, quick turns and menus ----

	private final float[] numbers = new float[Seen.COUNT], fresh = new float[Seen.COUNT];
	private boolean numbered;
	private long mods = -1;
	private final float[] looks = new float[3 * 16];
	private int lookCount;
	private long sampled = System.nanoTime();
	private String screen = "";
	private float mouseX = -1, mouseY = -1;
	private final ByteArrayOutputStream tape = new ByteArrayOutputStream(4096);
	private byte[] taped = new byte[0];
	private boolean wanted;

	/** Called for every frame: 20 looks a second would smooth out quick turns, so the ones in between are kept too. */
	public final void frame() {
		if (lookCount >= 16) return;
		boolean free = Modules.FREELOOK.active();
		float yaw = free ? Modules.FREELOOK.yaw() : Game.I.yaw(), pitch = free ? Modules.FREELOOK.pitch() : Game.I.pitch();
		int i = lookCount * 3;
		if (i > 0 && looks[i - 2] == yaw && looks[i - 1] == pitch) return;
		looks[i] = Math.min(1, (System.nanoTime() - sampled) / 50e6f);
		looks[i + 1] = yaw;
		looks[i + 2] = pitch;
		lookCount++;
	}

	/** Pages of the client draw through this, so that their picture can be kept. "first" is true for the first call in a frame. */
	public static Gfx tape(Gfx g, boolean first) {
		Session s = active();
		if (s == null || !s.wanted) return g;
		if (first) s.tape.reset();
		return new Tape(g, new DataOutputStream(s.tape));
	}

	private void extras() throws IOException {
		Seen.take(fresh);
		if (ticks % 40 == 0) fresh[Seen.LOW] = Stats.onePercentLow();
		int changed = 0;
		for (int i = 0; i < fresh.length; i++) if (!numbered || fresh[i] != numbers[i]) changed++;
		if (changed > 0) {
			DataOutputStream o = entry(Playback.NUMBERS);
			o.writeByte(changed);
			for (int i = 0; i < fresh.length; i++) if (!numbered || fresh[i] != numbers[i]) {
				o.writeByte(i);
				o.writeFloat(numbers[i] = fresh[i]);
			}
			numbered = true;
			queue.add(scratch.toByteArray());
		}
		long hash = 1;
		for (Module m : Modules.ALL) hash = hash * 31 + (m.enabled() ? 7 : 3);
		if (hash != mods) {
			mods = hash;
			int n = 0;
			for (Module m : Modules.ALL) if (m.enabled()) n++;
			DataOutputStream o = entry(Playback.MODS);
			o.writeShort(n);
			for (Module m : Modules.ALL) if (m.enabled()) o.writeUTF(m.id);
			queue.add(scratch.toByteArray());
		}
		if (lookCount > 1) {
			DataOutputStream o = entry(Playback.LOOKS);
			o.writeByte(lookCount);
			for (int i = 0; i < lookCount * 3; i++) o.writeFloat(looks[i]);
			queue.add(scratch.toByteArray());
		}
		lookCount = 0;
		sampled = System.nanoTime();
		screens();
	}

	private void screens() throws IOException {
		Object open = Game.I.screen();
		Page page = open instanceof Page ? (Page) open : null;
		String now = open == null ? "" : page != null ? "epic:" + (page.clear() ? "clear" : "") + (page instanceof HudEditor ? "hud" : "") : Rewind.I.screenKind(open);
		if (!now.equals(screen)) {
			screen = now;
			taped = new byte[0];
			mouseX = -1;
			entry(Playback.SCREEN).writeUTF(now);
			queue.add(scratch.toByteArray());
		}
		if (open == null) {
			wanted = false;
			return;
		}
		float[] m = Rewind.I.mouse();
		if (m[0] != mouseX || m[1] != mouseY) {
			DataOutputStream o = entry(Playback.MOUSE);
			o.writeFloat(mouseX = m[0]);
			o.writeFloat(mouseY = m[1]);
			queue.add(scratch.toByteArray());
		}
		if (page == null) {
			menuItems(open);
			return;
		}
		if (wanted && tape.size() > 0) {
			byte[] b = tape.toByteArray();
			if (!Arrays.equals(b, taped)) {
				taped = b;
				DataOutputStream o = entry(Playback.TAPE);
				o.writeShort(page.width);
				o.writeShort(page.height);
				o.writeInt(b.length);
				o.write(b);
				queue.add(scratch.toByteArray());
			}
		}
		tape.reset();
		wanted = true;
	}

	/** Calls menuItem() for every slot that changed since the last tick. */
	protected abstract void menuItems(Object screen) throws IOException;

	/** What is in a slot of the open chest, inventory or other container; -1 is the item at the mouse. */
	protected final void menuItem(int slot, byte[] data) throws IOException {
		DataOutputStream o = entry(Playback.MENU_ITEM);
		o.writeShort(slot);
		o.writeInt(data.length);
		o.write(data);
		queue.add(scratch.toByteArray());
	}

	@Override
	public boolean clipping() {
		return clipStart >= 0;
	}

	@Override
	public int clipTicks() {
		return ticks - clipStart;
	}

	@Override
	public void startClip() {
		clipStart = ticks;
	}

	@Override
	public void stopClip() {
		addClip("Recording", clipStart, ticks);
		clipStart = -1;
	}

	@Override
	public int clipLast(int length) {
		int from = Math.max(0, ticks - length);
		addClip("Clip", from, ticks);
		return ticks - from;
	}

	private void addClip(String kind, int from, int to) {
		List<Recording.Clip> clips = recording.meta.clips;
		int n = 1;
		for (Recording.Clip c : clips) if (c.name.startsWith(kind)) n++;
		clips.add(new Recording.Clip(kind + " " + n, from, Math.max(from + 1, to)));
		recording.meta.pinned = true;
		queue.add(SAVE);
	}

	@Override
	public void mark() {
		recording.meta.markers.add(ticks);
		queue.add(SAVE);
	}

	@Override
	public void close() {
		if (closed) return;
		stopped();
		if (clipStart >= 0) {
			recording.meta.clips.add(new Recording.Clip("Recording " + (recording.meta.clips.size() + 1), clipStart, Math.max(clipStart + 1, ticks)));
			recording.meta.pinned = true;
			clipStart = -1;
		}
		queue.add(END);
	}

	private void stopped() {
		closed = true;
		if (current == this) current = null;
	}

	// ---- writer thread ----

	private void writeLoop() {
		Recording.prune(Modules.REWIND.keep.get().intValue(), (long) (Modules.REWIND.disk.get() * 1_000_000_000L), recording.dir);
		try (OutputStream out = new BufferedOutputStream(new FastGzip(Files.newOutputStream(recording.data())), 1 << 16)) {
			long flushed = System.nanoTime();
			while (true) {
				byte[] e = queue.take();
				if (e == END) break;
				if (e == SAVE) {
					recording.save();
					continue;
				}
				out.write(e);
				written += e.length;
				if (written > MAX_BYTES && !closed) {
					Game.I.warn("Epic Rewind: this session reached its size limit, so recording stopped", null);
					stopped();
					break;
				}
				if (System.nanoTime() - flushed > 10_000_000_000L) {
					// keeps what was played so far even if the game crashes
					out.flush();
					recording.save();
					flushed = System.nanoTime();
				}
			}
		} catch (IOException e) {
			Game.I.warn("Epic Rewind could not write the recording (is the disk full?)", e);
			stopped();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		queue.clear();
		if (recording.meta.ticks < 40 && !recording.meta.pinned) recording.delete();
		else recording.save();
		done = true;
	}

	/** Waits (briefly) for the last session to reach the disk, so the list shows it. */
	public static void awaitSaved(Session s) {
		if (s == null) return;
		for (int i = 0; i < 100 && !s.done; i++) {
			try {
				Thread.sleep(10);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				return;
			}
		}
	}

	private static final class FastGzip extends GZIPOutputStream {
		FastGzip(OutputStream out) throws IOException {
			super(out, 1 << 16, true);
			def.setLevel(Deflater.BEST_SPEED);
		}
	}
}
