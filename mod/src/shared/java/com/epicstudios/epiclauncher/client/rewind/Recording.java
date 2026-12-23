package com.epicstudios.epiclauncher.client.rewind;

import com.epicstudios.epiclauncher.client.Game;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** One recorded play session: a folder with meta.json, data.bin.gz and, once edited, project.json. */
public final class Recording {
	static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	public static final int FORMAT = 1;

	/** A part the player recorded with the record or clip key, in ticks. */
	public static final class Clip {
		public String name;
		public int start, end;

		public Clip() {}

		public Clip(String name, int start, int end) {
			this.name = name;
			this.start = start;
			this.end = end;
		}
	}

	public static final class Meta {
		public int format = FORMAT;
		public String minecraft, world, player, uuid;
		/** The address of the server; null in singleplayer. */
		public String server;
		public long started;
		public int ticks;
		public boolean pinned;
		public List<Clip> clips = new ArrayList<Clip>();
		public List<Integer> markers = new ArrayList<Integer>();
	}

	public final Path dir;
	public final Meta meta;
	private long size = -1;

	public Recording(Path dir, Meta meta) {
		this.dir = dir;
		this.meta = meta;
	}

	public static Path root() {
		return Rewind.I.gameDir().resolve("epic-rewind");
	}

	public static String gameVersion() {
		return Rewind.I.gameVersion();
	}

	public Path data() {
		return dir.resolve("data.bin.gz");
	}

	Path projectFile() {
		return dir.resolve("project.json");
	}

	/** Recordings hold the network data of one Minecraft version and only play in that version. */
	public boolean playable() {
		return meta.format == FORMAT && gameVersion().equals(meta.minecraft);
	}

	public long size() {
		if (size < 0) {
			try {
				size = Files.size(data());
			} catch (IOException e) {
				size = 0;
			}
		}
		return size;
	}

	public synchronized void save() {
		write(dir.resolve("meta.json"), GSON.toJson(meta));
	}

	/** Writes through a temporary file, so a crash can't leave a half-written one. */
	static void write(Path file, String text) {
		try {
			Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
			Files.write(tmp, text.getBytes(StandardCharsets.UTF_8));
			Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			Game.I.warn("Epic Rewind could not save " + file, e);
		}
	}

	public void delete() {
		try (DirectoryStream<Path> files = Files.newDirectoryStream(dir)) {
			for (Path f : files) {
				String n = f.getFileName().toString();
				if (n.startsWith("data.bin.gz") || n.startsWith("meta.json") || n.startsWith("project")) Files.deleteIfExists(f);
			}
		} catch (IOException e) {
			Game.I.warn("Epic Rewind could not delete a recording", e);
		}
		try {
			Files.deleteIfExists(dir);
		} catch (IOException e) {
			// something else is in the folder, so it stays
		}
	}

	/** All recordings, newest first. */
	public static List<Recording> list() {
		List<Recording> out = new ArrayList<Recording>();
		if (!Files.isDirectory(root())) return out;
		try (DirectoryStream<Path> dirs = Files.newDirectoryStream(root())) {
			for (Path d : dirs) {
				Path m = d.resolve("meta.json");
				if (!Files.exists(m) || !Files.exists(d.resolve("data.bin.gz"))) continue;
				try {
					Meta meta = GSON.fromJson(new String(Files.readAllBytes(m), StandardCharsets.UTF_8), Meta.class);
					if (meta != null) out.add(new Recording(d, meta));
				} catch (IOException | RuntimeException e) {
					Game.I.warn("Epic Rewind skipped a damaged recording: " + d, null);
				}
			}
		} catch (IOException e) {
			Game.I.warn("Epic Rewind could not list recordings", e);
		}
		Collections.sort(out, new Comparator<Recording>() {
			@Override public int compare(Recording a, Recording b) { return Long.compare(b.meta.started, a.meta.started); }
		});
		return out;
	}

	/** Removes the oldest recordings nobody saved a clip of. */
	public static void prune(int keep, long maxBytes, Path current) {
		long total = 0;
		int loose = 0;
		for (Recording r : list()) {
			if (r.dir.equals(current)) continue;
			total += r.size();
			if (r.meta.pinned) continue;
			if (++loose > keep || total > maxBytes) {
				total -= r.size();
				r.delete();
			}
		}
	}

	static String time(int ticks) {
		int s = Math.max(0, ticks) / 20;
		return s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format("%d:%02d", s / 60, s % 60);
	}
}
