package com.epicstudios.epiclauncher.client.rewind;

import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Modules;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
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

	protected final void sample(Sample s) throws IOException {
		s.write(entry(Playback.TICK));
		queue.add(scratch.toByteArray());
		recording.meta.ticks = ++ticks;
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
