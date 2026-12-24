package com.epicstudios.epiclauncher.client.rewind;

import com.epicstudios.epiclauncher.client.Game;
import com.google.gson.JsonObject;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** Where exported frames go: the encoder in the launcher, or FFmpeg when it is installed. */
interface VideoSink {
	/** One picture in I420. */
	void frame(byte[] yuv) throws IOException;

	/** True when the video gets a sound track. */
	boolean sound();

	/** One second of sound, made by SoundTrack. */
	void sound(byte[] second) throws IOException;

	/** Writes the end of the file. */
	void finish() throws IOException;

	void abort();

	static VideoSink open(Path file, int width, int height, int fps, int quality, boolean sound) throws IOException {
		if (Rewind.I.launcher()) {
			try {
				return new Launcher(file, width, height, fps, quality, sound);
			} catch (IOException e) {
				if (Ffmpeg.find() == null) throw e;
				Game.I.warn("Epic Rewind uses FFmpeg, because the launcher can't encode", e);
			}
		}
		if (Ffmpeg.find() == null) throw new IOException("Start Minecraft from the Epic Client launcher to export videos.");
		return new Ffmpeg(Ffmpeg.find(), file, width, height, fps, quality);
	}

	/** Uses the video encoder of the launcher's built-in browser, on the graphics card where possible. */
	final class Launcher implements VideoSink {
		private final String id;
		private final boolean sound;

		Launcher(Path file, int width, int height, int fps, int quality, boolean sound) throws IOException {
			JsonObject o = new JsonObject();
			o.addProperty("file", file.toAbsolutePath().toString());
			o.addProperty("width", width);
			o.addProperty("height", height);
			o.addProperty("fps", fps);
			o.addProperty("quality", quality);
			o.addProperty("sound", sound);
			JsonObject r = Rewind.I.send("/video/start", o.toString().getBytes(StandardCharsets.UTF_8), "application/json");
			id = r.get("id").getAsString();
			this.sound = r.has("sound") && r.get("sound").getAsBoolean();
		}

		@Override
		public boolean sound() {
			return sound;
		}

		@Override
		public void sound(byte[] second) throws IOException {
			Rewind.I.send("/video/sound/" + id, second, "application/octet-stream");
		}

		@Override
		public void frame(byte[] yuv) throws IOException {
			Rewind.I.send("/video/frame/" + id, yuv, "application/octet-stream");
		}

		@Override
		public void finish() throws IOException {
			Rewind.I.send("/video/end/" + id, new byte[0], "application/octet-stream");
		}

		@Override
		public void abort() {
			try {
				Rewind.I.send("/video/cancel/" + id, new byte[0], "application/octet-stream");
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

		/** The sound is mixed in the launcher. */
		@Override
		public boolean sound() {
			return false;
		}

		@Override
		public void sound(byte[] second) {}

		static Path find() {
			String path = System.getenv("PATH");
			if (path == null) return null;
			for (String d : path.split(File.pathSeparator)) {
				for (String n : new String[] {"ffmpeg", "ffmpeg.exe"}) {
					if (d.trim().isEmpty()) continue;
					Path f = Paths.get(d.replace("\"", ""), n);
					if (Files.isExecutable(f) && Files.isRegularFile(f)) return f;
				}
			}
			return null;
		}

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
				Game.I.warn("FFmpeg: " + log, null);
				throw new IOException("The video encoder stopped.", e);
			}
		}

		@Override
		public void finish() throws IOException {
			out.close();
			try {
				if (process.waitFor() != 0) {
					Game.I.warn("FFmpeg: " + log, null);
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
