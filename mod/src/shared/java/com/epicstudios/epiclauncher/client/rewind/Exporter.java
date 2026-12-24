package com.epicstudios.epiclauncher.client.rewind;

import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Page;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Turns the edited recording into an MP4. Every frame is drawn at full quality no matter how long it
 * takes, so the video is smooth even on a PC that can't play the game at that speed.
 *
 * Drawing, converting and encoding happen at the same time: the game thread draws, several threads
 * convert the picture for the encoder, and one more hands the pictures over.
 */
public final class Exporter {
	public static final int[][] SIZES = {{1280, 720}, {1920, 1080}, {2560, 1440}, {3840, 2160}, {1080, 1920}};
	public static final String[] SIZE_NAMES = {"720p", "1080p", "1440p", "4K", "Vertical"};
	public static final String[] QUALITY = {"Small file", "Good", "Best"};
	/** Bits per pixel for each quality. The same numbers are in the launcher's video.js. */
	private static final double[] BITS = {0.08, 0.15, 0.28};
	private static final int SOUND_BITS = 192_000;
	private static final byte[] END = new byte[0];
	private static volatile Exporter running;

	private final Playback replay;
	private final Page editor;
	private final int width, height, fps;
	final Path file;
	final int total;
	private final VideoSink sink;
	private final SoundTrack sounds;
	private final LinkedBlockingQueue<Rewind.Pixels> frames = new LinkedBlockingQueue<Rewind.Pixels>();
	private final LinkedBlockingQueue<byte[]> ready = new LinkedBlockingQueue<byte[]>(), free = new LinkedBlockingQueue<byte[]>();
	private final ExecutorService workers;
	private final int threads = Math.max(1, Math.min(8, Runtime.getRuntime().availableProcessors() - 2));
	private final Rewind.Pixels last = new Rewind.Pixels() {
		@Override public void read(int first, int[] into, int count) {}

		@Override public boolean upsideDown() { return false; }

		@Override public void close() {}
	};
	/** Frames that were drawn but not yet converted. */
	private final AtomicInteger waiting = new AtomicInteger();
	private int drawn;
	private volatile int saved;
	private volatile String error;
	private boolean started, drawing, sized, finished;
	/** True once the clock moved on to the frame that is drawn next. */
	private boolean moved = true;
	private Project.Part part;
	private final long startTime = System.nanoTime();
	private long endTime;

	private Exporter(Playback replay, Page editor) throws IOException {
		this.replay = replay;
		this.editor = editor;
		Project p = replay.project;
		width = SIZES[p.size][0];
		height = SIZES[p.size][1];
		fps = p.fps;
		total = Math.max(1, (int) Math.round(p.seconds() * fps));
		VideoFolder.refresh();
		Path dir = folder();
		Files.createDirectories(dir);
		String name = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
		Path out = dir.resolve("Epic Rewind " + name + ".mp4");
		for (int i = 2; Files.exists(out); i++) out = dir.resolve("Epic Rewind " + name + " (" + i + ").mp4");
		file = out;
		sink = VideoSink.open(file, width, height, fps, p.quality, p.sound);
		for (int i = 0; i < 5; i++) free.add(new byte[width * height * 3 / 2]);
		workers = Executors.newFixedThreadPool(threads, new ThreadFactory() {
			@Override public Thread newThread(Runnable r) { return thread("Epic Rewind converter", r); }
		});
		sounds = SoundTrack.start(fps, p.sound && sink.sound());
		thread("Epic Rewind frames", this::convertLoop).start();
		thread("Epic Rewind encoder", this::sendLoop).start();
	}

	/** How large the video gets with a lot of movement, in bytes. Calm scenes stay well below that. */
	static long size(Project p) {
		double bits = (double) SIZES[p.size][0] * SIZES[p.size][1] * p.fps * BITS[p.quality] + (p.sound ? SOUND_BITS : 0);
		return Math.round(bits / 8 * p.seconds());
	}

	static Path folder() {
		return VideoFolder.get();
	}

	private static Thread thread(String name, Runnable r) {
		Thread t = new Thread(r, name);
		t.setDaemon(true);
		return t;
	}

	/** The export in progress, or null. */
	public static Exporter running() {
		return running;
	}

	/** True while the window doesn't need the world, because the export draws it on its own. */
	public static boolean skipsWorld() {
		Exporter e = running;
		return e != null && !e.drawing;
	}

	/** The world stays set up for the video's size between frames; setting it up again each time would be slow. */
	public static boolean keepsLevelSize() {
		Exporter e = running;
		return e != null && e.sized;
	}

	static Exporter start(Playback replay, Page editor) throws IOException {
		Exporter e = new Exporter(replay, editor);
		replay.paused = true;
		replay.speed = 1;
		replay.seek(replay.project.toSource(0));
		e.part = replay.project.parts.get(0);
		return e;
	}

	/** Called while the replay jumps to the start; takes over once it is there. */
	void begin() {
		if (started || !replay.ready() || replay.settling()) return;
		started = true;
		running = this;
	}

	/** True while a video frame is drawn, so the editor's own controls stay out of the picture. */
	boolean drawing() {
		return drawing;
	}

	/** Called once per window frame. Draws as many video frames as fit in a short time. */
	public void work() {
		if (error != null || drawn >= total) {
			if (error != null || saved >= total) stop();
			else Rewind.I.pump();
			return;
		}
		if (replay.seeking() || replay.settling()) return; // on the way to the next part
		// video frames are drawn at the video's size, the progress window at the window's own size
		int w = editor.windowW, h = editor.windowH;
		Rewind.I.renderSize(width, height);
		try {
			drawFrames();
		} catch (RuntimeException e) {
			fail("This frame could not be drawn.", e);
		} finally {
			drawing = false;
			Rewind.I.renderSize(w, h);
		}
	}

	/** Moves the clock to the next frame. False when the replay has to jump over a cut first. */
	private boolean move() {
		Project p = replay.project;
		double to = p.toSource(drawn * 20.0 / fps);
		Project.Part now = p.partAt(to);
		boolean jump = now != part && now.start - part.end > 0.01;
		part = now;
		moved = true;
		if (jump) {
			sounds.cut();
			replay.seek(to);
			return !replay.seeking() && !replay.settling();
		}
		int ticks = replay.advance(timer(), (float) Math.max(0, to - replay.position()));
		sounds.open(true);
		try {
			for (int i = 0; i < ticks; i++) replay.gameTick();
		} finally {
			sounds.open(false);
		}
		return true;
	}

	private static ReplayTimer timer;

	/** The game's clock, handed over by the code for each Minecraft version. */
	public static void timer(ReplayTimer t) {
		timer = t;
	}

	private static ReplayTimer timer() {
		return timer;
	}

	private void drawFrames() {
		long until = System.nanoTime() + 90_000_000;
		do {
			// a few frames may wait for the encoder; more would fill the memory
			while (waiting.get() >= 4) {
				Rewind.I.pump();
				if (waiting.get() < 4) break;
				if (System.nanoTime() > until || error != null) return;
				try {
					Thread.sleep(1);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					return;
				}
			}
			if (!moved && !move()) return;
			drawing = true;
			if (!settled(until)) return;
			sounds.frame(replay.ear(), drawn + 1 == total);
			waiting.incrementAndGet();
			Rewind.I.renderFrame(frames::add);
			sized = true;
			drawing = false;
			moved = false;
			drawn++;
		} while (System.nanoTime() < until && drawn < total && error == null);
	}

	private int tries;
	private double[] lastCamera;

	/** Draws without saving until the world around the camera is complete, so nothing pops in on video. */
	private boolean settled(long until) {
		double[] c = replay.camera((float) (replay.position() % 1));
		if (c == null) c = new double[] {Game.I.x(), Game.I.y(), Game.I.z()};
		boolean jump = lastCamera == null || Math.abs(c[0] - lastCamera[0]) + Math.abs(c[1] - lastCamera[1]) + Math.abs(c[2] - lastCamera[2]) > 6;
		int most = jump ? 600 : 4;
		while (tries < most) {
			if (tries > 0 || jump) {
				Rewind.I.renderFrame(null);
				sized = true;
			}
			// a few more frames after a jump, because the first look around finds new parts to build
			if (Rewind.I.worldReady() && (!jump || tries >= 5)) break;
			tries++;
			if (jump && System.nanoTime() > until) return false;
		}
		tries = 0;
		lastCamera = c;
		return true;
	}

	// ---- other threads ----

	private void convertLoop() {
		long shown = 0;
		try {
			while (true) {
				Rewind.Pixels p = frames.take();
				if (p == last) break;
				byte[] yuv = null;
				try {
					while (error == null && yuv == null) yuv = free.poll(200, java.util.concurrent.TimeUnit.MILLISECONDS);
					if (yuv != null) convert(p, yuv);
				} finally {
					p.close();
					waiting.decrementAndGet();
				}
				if (yuv == null) continue;
				long now = System.nanoTime();
				if (now - shown > 90_000_000) {
					shown = now;
					preview(yuv);
				}
				ready.add(yuv);
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (ExecutionException e) {
			fail("A frame could not be converted.", e);
		}
		ready.add(END);
		workers.shutdown();
	}

	private void convert(final Rewind.Pixels p, final byte[] yuv) throws InterruptedException, ExecutionException {
		// an even number of rows each, because colour is stored per 2 x 2 block
		int step = (height / threads / 2 + 1) * 2;
		List<Future<?>> jobs = new ArrayList<Future<?>>();
		for (int y = 0; y < height; y += step) {
			final int from = y, to = Math.min(height, y + step);
			jobs.add(workers.submit(new Runnable() {
				@Override public void run() { toYuv(p, yuv, from, to); }
			}));
		}
		for (Future<?> f : jobs) f.get();
	}

	private static final ThreadLocal<int[][]> ROWS = new ThreadLocal<int[][]>();

	/** RGBA to the format video encoders use (I420, BT.709): a third of the size to hand over. */
	private void toYuv(Rewind.Pixels p, byte[] out, int from, int to) {
		int w = width, h = height, half = w / 2;
		int[][] rows = ROWS.get();
		if (rows == null || rows[0].length != w) ROWS.set(rows = new int[2][w]);
		for (int y = from; y < to; y += 2) {
			for (int k = 0; k < 2; k++) {
				int[] row = rows[k];
				p.read((p.upsideDown() ? h - 1 - y - k : y + k) * w, row, w);
				int o = (y + k) * w;
				for (int x = 0; x < w; x++) {
					int c = row[x];
					out[o + x] = (byte) ((11966 * (c & 255) + 40254 * (c >> 8 & 255) + 4064 * (c >> 16 & 255) + (16 << 16) + 32768) >> 16);
				}
			}
			int u = w * h + y / 2 * half, v = u + half * (h / 2);
			int[] a = rows[0], b = rows[1];
			for (int x = 0; x < w; x += 2) {
				// red and blue of the four pixels fit into one sum
				int c0 = a[x], c1 = a[x + 1], c2 = b[x], c3 = b[x + 1];
				int rb = (c0 & 0xFF00FF) + (c1 & 0xFF00FF) + (c2 & 0xFF00FF) + (c3 & 0xFF00FF);
				int r = rb & 0xFFFF, bl = rb >>> 16, g = (c0 >> 8 & 255) + (c1 >> 8 & 255) + (c2 >> 8 & 255) + (c3 >> 8 & 255);
				out[u++] = (byte) ((-6596 * r - 22189 * g + 28784 * bl + (128 << 18) + 131072) >> 18);
				out[v++] = (byte) ((28784 * r - 26145 * g - 2639 * bl + (128 << 18) + 131072) >> 18);
			}
		}
	}

	private int[] picture, spare;
	private boolean fresh;

	/** Size of the preview picture. */
	int previewW() { return Math.max(2, width * previewH() / height); }

	int previewH() { return Math.min(360, height); }

	/** Makes a small picture of the frame that was just finished, for the progress window. */
	private void preview(byte[] yuv) {
		int pw = previewW(), ph = previewH();
		int[] out;
		synchronized (this) {
			out = spare == null ? new int[pw * ph] : spare;
			spare = null;
		}
		for (int y = 0; y < ph; y++) {
			int sy = y * height / ph, row = sy * width, uv = width * height + sy / 2 * (width / 2);
			for (int x = 0; x < pw; x++) {
				int sx = x * width / pw;
				int l = ((yuv[row + sx] & 255) - 16) * 298, u = (yuv[uv + sx / 2] & 255) - 128, v = (yuv[uv + width * height / 4 + sx / 2] & 255) - 128;
				out[y * pw + x] = 0xFF000000 | clamp(l + 459 * v) << 16 | clamp(l - 55 * u - 136 * v) << 8 | clamp(l + 541 * u);
			}
		}
		synchronized (this) {
			spare = picture;
			picture = out;
			fresh = true;
		}
	}

	private static int clamp(int v) {
		v = v + 128 >> 8;
		return v < 0 ? 0 : v > 255 ? 255 : v;
	}

	/** Gives the newest picture to the graphics card. False before the first one. */
	boolean showPreview() {
		synchronized (this) {
			if (picture == null) return false;
			if (fresh) {
				fresh = false;
				Rewind.I.preview(picture, previewW(), previewH());
			}
			return true;
		}
	}

	private void sendLoop() {
		try {
			while (true) {
				byte[] b = ready.take();
				if (b == END) break;
				if (error == null) {
					sink.frame(b);
					if ((saved + 1) % fps == 0 || saved + 1 == total) {
						byte[] s = sounds.next();
						if (s != null) sink.sound(s);
					}
					if (saved + 1 == total) {
						sink.finish();
						endTime = System.nanoTime();
					}
					saved++;
				}
				free.add(b);
			}
		} catch (IOException e) {
			fail(e.getMessage() == null ? "The video encoder stopped." : e.getMessage(), e);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private void fail(String text, Exception e) {
		if (error != null) return;
		error = text;
		Game.I.warn("Epic Rewind export failed: " + text, e);
	}

	void cancel() {
		if (error == null) error = "Export cancelled.";
		if (!started) stop();
	}

	/** Where the frame that is drawn now is in the video, in nanoseconds. */
	public long time() {
		return 1_000_000_000L * drawn / fps;
	}

	/** Ends the export because the replay is over. */
	static void drop() {
		Exporter e = running;
		if (e == null) return;
		if (e.error == null) e.error = "The replay stopped.";
		e.stop();
	}

	private void stop() {
		boolean ok = error == null;
		running = null;
		sounds.end();
		if (started) Rewind.I.exportEnded();
		frames.add(last);
		if (endTime == 0) endTime = System.nanoTime();
		if (!ok) {
			sink.abort();
			try {
				Files.deleteIfExists(file);
			} catch (IOException e) {
				// an unfinished file may stay behind
			}
		}
		finished = true;
	}

	// ---- for the progress window ----

	boolean finished() {
		return finished;
	}

	/** True when the video should have sound but this PC can't save it. */
	boolean silent() {
		return replay.project.sound && !sink.sound();
	}

	String error() {
		return error;
	}

	float progress() {
		return saved / (float) total;
	}

	/** Seconds since the start. */
	double elapsed() {
		return ((endTime == 0 ? System.nanoTime() : endTime) - startTime) / 1e9;
	}

	/** Seconds of video that are done. */
	double doneSeconds() {
		return saved / (double) fps;
	}

	double totalSeconds() {
		return total / (double) fps;
	}

	/** Pictures per second. */
	double rate() {
		return saved / Math.max(0.1, elapsed());
	}

	/** 2 means that a second of video takes half a second. */
	double speed() {
		return rate() / fps;
	}

	String describe() {
		return SIZE_NAMES[replay.project.size] + ", " + fps + " FPS";
	}

	/** Seconds left, or -1 while it is too early to say. */
	int secondsLeft() {
		return saved < 10 ? -1 : (int) Math.ceil((total - saved) / rate());
	}
}
