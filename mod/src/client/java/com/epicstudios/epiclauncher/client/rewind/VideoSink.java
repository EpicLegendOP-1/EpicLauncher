package com.epicstudios.epiclauncher.client.rewind;

import com.epicstudios.epiclauncher.Bridge;
import com.epicstudios.epiclauncher.EpicLauncherMod;
import com.google.gson.JsonObject;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Where exported frames go: the encoder in Epic Launcher, or FFmpeg when it is installed. */
interface VideoSink {
	/** One picture in I420. */
	void frame(byte[] yuv) throws IOException;

	/** Writes the end of the file. */
	void finish() throws IOException;

	void abort();

	static VideoSink open(Path file, int width, int height, int fps, int quality) throws IOException {
		if (Bridge.available()) {
			try {
				return new Launcher(file, width, height, fps, quality);
			} catch (IOException e) {
				if (ffmpeg() == null) throw e;
				EpicLauncherMod.LOG.info("Epic Rewind: using FFmpeg, because the launcher can't encode ({})", e.getMessage());
			}
		}
		if (ffmpeg() == null) throw new IOException("Start Minecraft from Epic Launcher to export videos.");
		return new Ffmpeg(ffmpeg(), file, width, height, fps, quality);
	}

	private static Path ffmpeg() {
		String path = System.getenv("PATH");
		if (path == null) return null;
		for (String d : path.split(File.pathSeparator)) {
			for (String n : new String[] {"ffmpeg", "ffmpeg.exe"}) {
				if (d.isBlank()) continue;
				Path f = Path.of(d.replace("\"", ""), n);
				if (Files.isExecutable(f) && Files.isRegularFile(f)) return f;
			}
		}
		return null;
	}

	/** Uses the video encoder of the launcher's built-in browser, on the graphics card where possible. */
	final class Launcher implements VideoSink {
		private final String id;

		Launcher(Path file, int width, int height, int fps, int quality) throws IOException {
			JsonObject o = new JsonObject();
			o.addProperty("file", file.toAbsolutePath().toString());
			o.addProperty("width", width);
			o.addProperty("height", height);
			o.addProperty("fps", fps);
			o.addProperty("quality", quality);
			id = Bridge.send("/video/start", o.toString().getBytes(StandardCharsets.UTF_8), "application/json").getAsJsonObject().get("id").getAsString();
		}

		@Override
		public void frame(byte[] yuv) throws IOException {
			Bridge.send("/video/frame/" + id, yuv, "application/octet-stream");
		}

		@Override
		public void finish() throws IOException {
			Bridge.send("/video/end/" + id, new byte[0], "application/octet-stream");
		}

		@Override
		public void abort() {
			try {
				Bridge.send("/video/cancel/" + id, new byte[0], "application/octet-stream");
			} catch (IOException e) {
				// the launcher drops it on its own after a while
			}
		}
	}

	final class Ffmpeg implements VideoSink {
		private static final String[] CRF = {"26", "20", "16"};
		private final Process process;
		private final OutputStream out;
		private final StringBuffer log = new StringBuffer();

		Ffmpeg(Path ffmpeg, Path file, int width, int height, int fps, int quality) throws IOException {
			process = new ProcessBuilder(ffmpeg.toString(), "-hide_banner", "-loglevel", "error", "-y",
				"-f", "rawvideo", "-pix_fmt", "yuv420p", "-color_range", "tv", "-colorspace", "bt709", "-s", width + "x" + height, "-r", String.valueOf(fps), "-i", "-",
				"-c:v", "libx264", "-preset", "veryfast", "-crf", CRF[quality], "-pix_fmt", "yuv420p", "-color_range", "tv", "-colorspace", "bt709",
				"-color_primaries", "bt709", "-color_trc", "bt709", "-movflags", "+faststart", file.toString()).redirectErrorStream(true).start();
			out = process.getOutputStream();
			Thread t = new Thread(() -> {
				try (InputStream in = process.getInputStream()) {
					byte[] b = new byte[2048];
					for (int n; (n = in.read(b)) > 0;) if (log.length() < 4000) log.append(new String(b, 0, n, StandardCharsets.UTF_8));
				} catch (IOException e) {
					// the encoder is gone
				}
			}, "Epic Rewind encoder log");
			t.setDaemon(true);
			t.start();
		}

		@Override
		public void frame(byte[] yuv) throws IOException {
			try {
				out.write(yuv);
			} catch (IOException e) {
				EpicLauncherMod.LOG.warn("FFmpeg: {}", log);
				throw new IOException("The video encoder stopped.", e);
			}
		}

		@Override
		public void finish() throws IOException {
			out.close();
			try {
				if (process.waitFor() != 0) {
					EpicLauncherMod.LOG.warn("FFmpeg: {}", log);
					throw new IOException("The video encoder stopped.");
				}
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}

		@Override
		public void abort() {
			process.destroyForcibly();
			try {
				process.waitFor();
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}
	}
}
