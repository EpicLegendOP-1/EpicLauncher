package com.epicstudios.epiclauncher.client.rewind;

import com.epicstudios.epiclauncher.EpicLauncherMod;
import com.epicstudios.epiclauncher.platform.RewindPlatform;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import org.lwjgl.system.MemoryUtil;

/**
 * Turns the edited recording into an MP4. Every frame is drawn at full quality no matter how long it
 * takes, so the video is smooth even on a PC that can't play the game at that speed.
 */
public final class Exporter {
	private static final Minecraft mc = Minecraft.getInstance();
	public static final int[][] SIZES = {{1280, 720}, {1920, 1080}, {2560, 1440}, {3840, 2160}, {1080, 1920}};
	public static final String[] SIZE_NAMES = {"720p", "1080p", "1440p", "4K", "Vertical"};
	public static final String[] QUALITY = {"Small file", "Good", "Best"};
	private static volatile Exporter running;

	private final Replay replay;
	private final int width, height, fps;
	private boolean levelSized;
	final Path file;
	final int total;
	private final VideoSink sink;
	private final LinkedBlockingQueue<NativeImage> frames = new LinkedBlockingQueue<>();
	private final NativeImage last;
	/** Frames that were drawn but not yet handed to the encoder. */
	private final AtomicInteger waiting = new AtomicInteger();
	private int drawn;
	private volatile int saved;
	private volatile String error;
	private boolean started;
	private boolean drawing;
	/** True once the clock moved on to the frame that is drawn next. */
	private boolean moved;
	private final long startTime = System.nanoTime();

	private Exporter(Replay replay) throws IOException {
		this.replay = replay;
		Project p = replay.project;
		int[] size = SIZES[Math.max(0, Math.min(SIZES.length - 1, p.size))];
		width = size[0];
		height = size[1];
		fps = p.fps;
		total = Math.max(1, (int) Math.round(p.seconds() * fps));
		Path dir = folder();
		Files.createDirectories(dir);
		String name = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
		Path out = dir.resolve("Epic Rewind " + name + ".mp4");
		for (int i = 2; Files.exists(out); i++) out = dir.resolve("Epic Rewind " + name + " (" + i + ").mp4");
		file = out;
		last = new NativeImage(1, 1, false); // marks the end of the queue
		sink = VideoSink.open(file, width, height, fps, Math.max(0, Math.min(2, p.quality)));
		daemon("Epic Rewind encoder", this::writeLoop);
	}

	static Path folder() {
		return Recording.root().resolve("videos");
	}

	private static void daemon(String name, Runnable r) {
		Thread t = new Thread(r, name);
		t.setDaemon(true);
		t.start();
	}

	/** The export in progress, or null. */
	public static Exporter running() {
		return running;
	}

	static Exporter start(Replay replay) throws IOException {
		Exporter e = new Exporter(replay);
		replay.paused = true;
		replay.speed = 1;
		replay.seek(replay.project.in);
		return e;
	}

	/** Called while the replay jumps to the start of the clip; takes over once it is there. */
	boolean begin() {
		if (started || !replay.ready() || replay.settling()) return started;
		started = true;
		running = this;
		return true;
	}

	/** True while a video frame is drawn, so the editor's own controls stay out of the picture. */
	boolean drawing() {
		return drawing;
	}

	/** Draws as many frames as fit in a short time, then lets the window show the progress. */
	public void work() {
		if (error != null || drawn >= total) {
			if (error != null || saved >= total) stop();
			return;
		}
		// video frames are drawn at the video's size, the progress window at the window's own size
		int windowWidth = mc.getWindow().getWidth();
		int windowHeight = mc.getWindow().getHeight();
		RewindPlatform.renderSize(width, height);
		try {
			drawFrames();
		} finally {
			RewindPlatform.renderSize(windowWidth, windowHeight);
		}
	}

	/** The world stays set up for the video's size between frames; setting it up again each time would be slow. */
	public static boolean keepsLevelSize() {
		return running != null && running.levelSized;
	}

	private void drawFrames() {
		long until = System.nanoTime() + 80_000_000;
		ReplayTimer timer = (ReplayTimer) mc.getDeltaTracker();
		do {
			// a few frames may wait for the encoder; more would fill the memory
			if (waiting.get() >= 4) {
				pump();
				if (waiting.get() >= 4) return;
			}
			if (drawn > 0 && !moved) {
				moved = true;
				int ticks = replay.advance(timer, 20f / fps * replay.speedNow());
				for (int i = 0; i < ticks; i++) mc.tick();
			}
			drawing = true;
			try {
				if (!settled(until)) return;
				waiting.incrementAndGet();
				RewindPlatform.renderFrame(mc.getDeltaTracker(), frames::add);
				levelSized = true;
			} catch (RuntimeException e) {
				fail("This frame could not be drawn.", e);
			} finally {
				drawing = false;
			}
			moved = false;
			drawn++;
		} while (System.nanoTime() < until && drawn < total && error == null);
	}

	private int tries;
	private double[] lastCamera;

	/** Draws without saving until the world around the camera is complete, so nothing pops in on video. */
	private boolean settled(long until) {
		double[] c = replay.camera(mc.getDeltaTracker().getGameTimeDeltaPartialTick(true));
		if (c == null) c = new double[] {mc.player.getX(), mc.player.getY(), mc.player.getZ()};
		boolean jump = lastCamera == null || Math.abs(c[0] - lastCamera[0]) + Math.abs(c[1] - lastCamera[1]) + Math.abs(c[2] - lastCamera[2]) > 6;
		int most = jump ? 600 : 4;
		while (tries < most) {
			if (tries > 0 || jump) {
				RewindPlatform.renderFrame(mc.getDeltaTracker(), null);
				levelSized = true;
			}
			// a few more frames after a jump, because the first look around finds new parts to build
			if (RewindPlatform.worldReady() && (!jump || tries >= 5)) break;
			tries++;
			if (jump && System.nanoTime() > until) return false;
		}
		tries = 0;
		lastCamera = c;
		return true;
	}

	private static void pump() {
		// finished pictures are handed over by the renderer's task queue
		com.mojang.blaze3d.systems.RenderSystem.executePendingTasks();
		try {
			Thread.sleep(2);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private void writeLoop() {
		byte[] yuv = new byte[width * height * 3 / 2];
		try {
			while (true) {
				NativeImage img = frames.take();
				if (img == last) break;
				try {
					if (img.getWidth() != width || img.getHeight() != height) throw new IOException("wrong frame size " + img.getWidth() + "x" + img.getHeight());
					toYuv(img.getPointer(), yuv);
				} finally {
					img.close();
					waiting.decrementAndGet();
				}
				if (error != null) continue;
				sink.frame(yuv);
				if (saved + 1 == total) sink.finish();
				saved++;
			}
		} catch (IOException e) {
			fail(e.getMessage() == null ? "The video encoder stopped." : e.getMessage(), e);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	/** RGBA to the format video encoders use (I420, BT.709): a third of the size to hand over. */
	private void toYuv(long rgba, byte[] out) {
		int w = width, h = height, u = w * h, v = u + u / 4;
		for (int y = 0; y < h; y++) {
			long row = rgba + (long) y * w * 4;
			int o = y * w;
			for (int x = 0; x < w; x++) {
				int c = MemoryUtil.memGetInt(row + x * 4L), r = c & 255, g = c >> 8 & 255, b = c >> 16 & 255;
				out[o + x] = (byte) ((11966 * r + 40254 * g + 4064 * b + (16 << 16) + 32768) >> 16);
			}
			if ((y & 1) != 0) continue;
			for (int x = 0; x < w; x += 2) {
				// the colour of each 2 x 2 block
				int r = 0, g = 0, b = 0;
				for (int k = 0; k < 4; k++) {
					int c = MemoryUtil.memGetInt(row + (x + (k & 1)) * 4L + (long) (k >> 1) * w * 4);
					r += c & 255;
					g += c >> 8 & 255;
					b += c >> 16 & 255;
				}
				out[u++] = (byte) ((-6596 * r - 22189 * g + 28784 * b + (128 << 18) + 131072) >> 18);
				out[v++] = (byte) ((28784 * r - 26145 * g - 2639 * b + (128 << 18) + 131072) >> 18);
			}
		}
	}

	private void fail(String text, Exception e) {
		if (error != null) return;
		error = text;
		EpicLauncherMod.LOG.warn("Epic Rewind export failed: {}", text, e);
	}

	void cancel() {
		if (error == null) error = "Export cancelled.";
		if (!started) stop();
	}

	private void stop() {
		boolean ok = error == null;
		running = null;
		if (started) mc.levelRenderer.resize(mc.getWindow().getWidth(), mc.getWindow().getHeight());
		frames.add(last);
		if (!ok) {
			sink.abort();
			try {
				Files.deleteIfExists(file);
			} catch (IOException e) {
				// an unfinished file may stay behind
			}
		}
		last.close();
		finished = true;
	}

	private boolean finished;

	boolean finished() {
		return finished;
	}

	String error() {
		return error;
	}

	float progress() {
		return saved / (float) total;
	}

	/** Seconds left, or -1 while it is too early to say. */
	int secondsLeft() {
		if (saved < 10) return -1;
		return (int) ((System.nanoTime() - startTime) / 1e9 / saved * (total - saved));
	}

	static List<String> sizes() {
		return List.of(SIZE_NAMES);
	}
}
