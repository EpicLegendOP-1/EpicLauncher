package com.epicstudios.epiclauncher.client.rewind;

import com.epicstudios.epiclauncher.client.Game;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Shader packs and resource packs that were dropped on the editor. They are recognized by what is in them, not by
 * where they were dropped, and copied into the folder where Minecraft looks for them.
 */
final class PackFiles {
	private PackFiles() {}

	/** Files with this name are only half there. */
	private static final String PART = ".epic-part";

	/** What came out of one drop. Names are the names in Minecraft's folders. */
	static final class Added {
		final List<String> shaders = new ArrayList<String>(), packs = new ArrayList<String>();
		/** Why something was left out, or null. */
		String problem;
	}

	static Path shaderFolder() {
		return ShaderPacks.folder();
	}

	static Path packFolder() {
		return Rewind.I.gameDir().resolve("resourcepacks");
	}

	/** The resource packs in Minecraft's folder. */
	static List<String> list() {
		List<String> out = new ArrayList<String>();
		File[] all = packFolder().toFile().listFiles();
		if (all != null) for (File f : all) if (f.isFile() ? f.getName().endsWith(".zip") : new File(f, "pack.mcmeta").isFile()) out.add(f.getName());
		Collections.sort(out, String.CASE_INSENSITIVE_ORDER);
		return out;
	}

	/** Copies the packs. Big ones take a moment, so this is not for the game's own thread. */
	static Added add(List<Path> files, boolean shaders) {
		Added out = new Added();
		for (Path f : files) {
			String name = f.getFileName() == null ? f.toString() : f.getFileName().toString();
			try {
				Kind k = kind(f);
				if (k.problem != null) out.problem = name + " " + k.problem;
				else if (k.shader && !shaders) out.problem = "Shader packs need Minecraft 1.16.5 or newer.";
				else if (k.shader) out.shaders.add(copy(f, shaderFolder(), ""));
				else out.packs.add(copy(f, packFolder(), k.inside));
			} catch (IOException e) {
				Game.I.warn("Could not add " + f, e);
				out.problem = name + " could not be added. The file may be damaged.";
			} catch (RuntimeException e) { // names in a zip that Java can't read
				Game.I.warn("Could not add " + f, e);
				out.problem = name + " could not be added. The file may be damaged.";
			}
		}
		return out;
	}

	private static final class Kind {
		boolean shader;
		/** The folder in the zip that holds the pack, with a slash, when the pack was zipped one folder too deep. */
		String inside = "";
		String problem;
	}

	private static Kind kind(Path f) throws IOException {
		final List<String> names = new ArrayList<String>();
		String file = f.getFileName().toString().toLowerCase(Locale.ROOT);
		Kind k = new Kind();
		if (Files.isDirectory(f)) {
			File[] all = f.toFile().listFiles();
			if (all != null) for (File x : all) names.add(x.getName() + (x.isDirectory() ? "/" : ""));
		} else if (file.endsWith(".zip")) {
			ZipFile z = new ZipFile(f.toFile());
			try {
				for (Enumeration<? extends ZipEntry> e = z.entries(); e.hasMoreElements();) names.add(e.nextElement().getName().replace('\\', '/'));
			} finally {
				z.close();
			}
		} else {
			k.problem = file.endsWith(".rar") || file.endsWith(".7z") ? "has to be a .zip file. Extract it and drop the folder." : "is not a shader pack or a resource pack.";
			return k;
		}
		boolean shaders = false, meta = false, assets = false, data = false;
		String deepShaders = null, deepMeta = null;
		for (String n : names) {
			int a = n.indexOf('/'), b = a < 0 ? -1 : n.indexOf('/', a + 1);
			String top = a < 0 ? "" : n.substring(0, a), rest = n.substring(a + 1);
			shaders |= top.equals("shaders");
			assets |= top.equals("assets");
			data |= top.equals("data");
			meta |= n.equals("pack.mcmeta");
			if (b > 0 && rest.startsWith("shaders/") && !top.equals("assets") && !top.equals("data")) deepShaders = top;
			if (a > 0 && rest.equals("pack.mcmeta")) deepMeta = top;
		}
		if (shaders) k.shader = true;
		else if (meta && (assets || !data)) k.inside = "";
		else if (meta) k.problem = "is a data pack, not a resource pack.";
		else if (deepShaders != null) k.shader = true; // Iris finds it there
		else if (deepMeta != null) k.inside = deepMeta + "/";
		else k.problem = "is not a shader pack or a resource pack.";
		return k;
	}

	/** Returns the name it got in the folder. */
	private static String copy(Path from, Path folder, String inside) throws IOException {
		Files.createDirectories(folder);
		String name = from.getFileName().toString();
		boolean dir = Files.isDirectory(from);
		if (from.toAbsolutePath().getParent() != null && Files.isSameFile(from.toAbsolutePath().getParent(), folder) && inside.isEmpty()) return name;
		String base = dir ? name : name.substring(0, name.length() - 4), end = dir ? "" : ".zip";
		Path part = folder.resolve(base + PART);
		delete(part);
		try {
			if (dir) copyFolder(from, part);
			else if (inside.isEmpty()) Files.copy(from, part);
			else unwrap(from, part, inside);
			for (int i = 1; ; i++) {
				Path to = folder.resolve((i == 1 ? base : base + " (" + i + ")") + end);
				if (Files.exists(to)) {
					// dropped again: the one that is there will do
					if (!dir && Files.isRegularFile(to) && same(part, to)) return to.getFileName().toString();
					continue;
				}
				Files.move(part, to);
				return to.getFileName().toString();
			}
		} finally {
			delete(part);
		}
	}

	private static void copyFolder(final Path from, final Path to) throws IOException {
		Files.walkFileTree(from, new SimpleFileVisitor<Path>() {
			@Override public FileVisitResult preVisitDirectory(Path d, BasicFileAttributes a) throws IOException {
				Files.createDirectories(to.resolve(from.relativize(d).toString()));
				return FileVisitResult.CONTINUE;
			}

			@Override public FileVisitResult visitFile(Path f, BasicFileAttributes a) throws IOException {
				if (a.isRegularFile()) Files.copy(f, to.resolve(from.relativize(f).toString()));
				return FileVisitResult.CONTINUE;
			}
		});
	}

	/** Only ever used on our own half-made copies. */
	private static void delete(Path p) throws IOException {
		if (!Files.exists(p)) return;
		Files.walkFileTree(p, new SimpleFileVisitor<Path>() {
			@Override public FileVisitResult visitFile(Path f, BasicFileAttributes a) throws IOException {
				Files.delete(f);
				return FileVisitResult.CONTINUE;
			}

			@Override public FileVisitResult postVisitDirectory(Path d, IOException e) throws IOException {
				Files.delete(d);
				return FileVisitResult.CONTINUE;
			}
		});
	}

	/** Minecraft only finds a pack at the top of its zip, so the folder around it is left out. */
	private static void unwrap(Path from, Path to, String inside) throws IOException {
		ZipFile z = new ZipFile(from.toFile());
		try {
			OutputStream file = new BufferedOutputStream(Files.newOutputStream(to));
			try {
				ZipOutputStream out = new ZipOutputStream(file);
				byte[] buf = new byte[1 << 16];
				for (Enumeration<? extends ZipEntry> i = z.entries(); i.hasMoreElements();) {
					ZipEntry e = i.nextElement();
					String n = e.getName().replace('\\', '/');
					if (!n.startsWith(inside) || n.length() == inside.length() || e.isDirectory()) continue;
					ZipEntry copy = new ZipEntry(n.substring(inside.length()));
					copy.setTime(0); // so the same pack gives the same file
					out.putNextEntry(copy);
					InputStream in = z.getInputStream(e);
					try {
						for (int n2; (n2 = in.read(buf)) > 0;) out.write(buf, 0, n2);
					} finally {
						in.close();
					}
					out.closeEntry();
				}
				out.finish();
			} finally {
				file.close();
			}
		} finally {
			z.close();
		}
	}

	private static boolean same(Path a, Path b) throws IOException {
		if (Files.size(a) != Files.size(b)) return false;
		InputStream x = new BufferedInputStream(Files.newInputStream(a), 1 << 16);
		try {
			InputStream y = new BufferedInputStream(Files.newInputStream(b), 1 << 16);
			try {
				for (int v; (v = x.read()) >= 0;) if (v != y.read()) return false;
				return true;
			} finally {
				y.close();
			}
		} finally {
			x.close();
		}
	}
}
