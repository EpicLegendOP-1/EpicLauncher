package com.epicstudios.epiclauncher.client.rewind;

import com.epicstudios.epiclauncher.EpicLauncherMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;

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
		public long started;
		public int ticks;
		public boolean pinned;
		public List<Clip> clips = new ArrayList<>();
		public List<Integer> markers = new ArrayList<>();
	}

	public final Path dir;
	public final Meta meta;
	private long size = -1;

	Recording(Path dir, Meta meta) {
		this.dir = dir;
		this.meta = meta;
	}

	public static Path root() {
		return FabricLoader.getInstance().getGameDir().resolve("epic-rewind");
	}

	static String gameVersion() {
		return SharedConstants.getCurrentVersion().name();
	}

	Path data() {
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

	synchronized void save() {
		write(dir.resolve("meta.json"), GSON.toJson(meta));
	}

	/** Writes through a temporary file, so a crash can't leave a half-written one. */
	static void write(Path file, String text) {
		try {
			Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
			Files.writeString(tmp, text);
			Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			EpicLauncherMod.LOG.warn("Epic Rewind could not save {}", file, e);
		}
	}

	public void delete() {
		for (String f : new String[] {"data.bin.gz", "meta.json", "meta.json.tmp", "project.json", "project.json.tmp"}) {
			try {
				Files.deleteIfExists(dir.resolve(f));
			} catch (IOException e) {
				EpicLauncherMod.LOG.warn("Epic Rewind could not delete {}", f, e);
			}
		}
		try {
			Files.deleteIfExists(dir);
		} catch (IOException e) {
			// something else is in the folder, so it stays
		}
	}

	/** All recordings, newest first. */
	public static List<Recording> list() {
		List<Recording> out = new ArrayList<>();
		if (!Files.isDirectory(root())) return out;
		try (Stream<Path> dirs = Files.list(root())) {
			for (Path d : dirs.toList()) {
				Path m = d.resolve("meta.json");
				if (!Files.exists(m) || !Files.exists(d.resolve("data.bin.gz"))) continue;
				try {
					Meta meta = GSON.fromJson(Files.readString(m), Meta.class);
					if (meta != null) out.add(new Recording(d, meta));
				} catch (IOException | RuntimeException e) {
					EpicLauncherMod.LOG.warn("Epic Rewind skipped a damaged recording: {}", d);
				}
			}
		} catch (IOException e) {
			EpicLauncherMod.LOG.warn("Epic Rewind could not list recordings", e);
		}
		out.sort(Comparator.comparingLong((Recording r) -> r.meta.started).reversed());
		return out;
	}

	/** Removes the oldest recordings nobody saved a clip of. */
	static void prune(int keep, long maxBytes, Path current) {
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
