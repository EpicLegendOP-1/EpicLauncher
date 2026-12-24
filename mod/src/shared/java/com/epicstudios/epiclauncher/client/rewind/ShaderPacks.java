package com.epicstudios.epiclauncher.client.rewind;

import com.epicstudios.epiclauncher.client.Game;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The player's own shader packs, when Iris is installed. A pack picked in the editor is only on while the
 * replay is open, so playing and recording stay as fast as they are. Reflection, because Iris is optional.
 */
public final class ShaderPacks {
	private ShaderPacks() {}

	private static Class<?> iris;
	private static boolean looked;
	private static Object api;
	private static java.lang.reflect.Method inUse;
	/** What was set before the replay was opened. */
	private static String oldPack;
	private static boolean oldOn, changed;

	private static Class<?> iris() {
		if (!looked) {
			looked = true;
			for (String n : new String[] {"net.irisshaders.iris.Iris", "net.coderbot.iris.Iris"}) {
				try {
					if (iris == null) iris = Class.forName(n);
				} catch (ClassNotFoundException | LinkageError e) {
					// not installed
				}
			}
		}
		return iris;
	}

	public static boolean available() { return iris() != null; }

	/** True while a shader pack is drawing the world. */
	public static boolean inUse() {
		if (!available()) return false;
		try {
			if (api == null) {
				Class<?> c = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
				api = c.getMethod("getInstance").invoke(null);
				inUse = c.getMethod("isShaderPackInUse");
			}
			return (Boolean) inUse.invoke(api);
		} catch (ReflectiveOperationException | LinkageError e) {
			return true; // unknown Iris: leave its picture alone
		}
	}

	/** False when Iris converts the finished picture for another kind of screen, which needs its full size. */
	public static boolean plainColors() {
		try {
			return String.valueOf(Class.forName("net.irisshaders.iris.gui.option.IrisVideoSettings").getField("colorSpace").get(null)).equals("SRGB");
		} catch (ReflectiveOperationException | LinkageError e) {
			return false;
		}
	}

	private static Object call(Object on, String method, Object... args) throws ReflectiveOperationException {
		Class<?> c = on instanceof Class ? (Class<?>) on : on.getClass();
		Class<?>[] types = new Class<?>[args.length];
		for (int i = 0; i < args.length; i++) types[i] = args[i] instanceof Boolean ? boolean.class : String.class;
		return c.getMethod(method, types).invoke(on instanceof Class ? null : on, args);
	}

	/** Where Iris looks for packs, also before Iris is there. */
	static Path folder() {
		if (available()) try {
			return (Path) call(iris(), "getShaderpacksDirectory");
		} catch (ReflectiveOperationException e) {
			Game.I.warn("Could not find the shaderpacks folder", e);
		}
		return Rewind.I.gameDir().resolve("shaderpacks");
	}

	/** The packs in the shaderpacks folder. */
	public static List<String> list() {
		List<String> out = new ArrayList<String>();
		File[] all = folder().toFile().listFiles();
		if (all != null) for (File f : all) if (f.getName().endsWith(".zip") || f.isDirectory() && new File(f, "shaders").isDirectory()) out.add(f.getName());
		Collections.sort(out, String.CASE_INSENSITIVE_ORDER);
		return out;
	}

	/** False when Iris could not read the pack that should be on. */
	static boolean loaded() {
		try {
			return !available() || ((java.util.Optional<?>) call(iris(), "getCurrentPack")).isPresent();
		} catch (ReflectiveOperationException e) {
			return true; // unknown Iris
		}
	}

	/** Turns on this pack, or none when it is empty. */
	static void use(String pack) {
		if (!available()) return;
		try {
			Object config = call(iris(), "getIrisConfig");
			if (!changed) {
				oldPack = (String) ((java.util.Optional<?>) call(config, "getShaderPackName")).orElse(null);
				oldOn = (Boolean) call(config, "areShadersEnabled");
			}
			if (!changed && (pack.isEmpty() ? !oldOn : oldOn && pack.equals(oldPack))) return;
			changed = true;
			String name = pack.isEmpty() ? oldPack : pack;
			set(config, name, !pack.isEmpty());
			call(config, "save"); // Iris reads its file when it reloads
			call(iris(), "reload");
			// the file gets the player's choice back right away, in case the game is closed in the editor
			set(config, oldPack, oldOn);
			call(config, "save");
			set(config, name, !pack.isEmpty());
		} catch (ReflectiveOperationException e) {
			Game.I.warn("Could not change the shader pack", e);
		}
	}

	private static void set(Object config, String pack, boolean on) throws ReflectiveOperationException {
		call(config, "setShaderPackName", (Object) pack); // null: none was ever picked
		call(config, "setShadersEnabled", on);
	}

	/** Back to how the player had it. */
	static void restore() {
		if (!changed) return;
		changed = false;
		try {
			Object config = call(iris(), "getIrisConfig");
			set(config, oldPack, oldOn);
			call(config, "save");
			call(iris(), "reload");
		} catch (ReflectiveOperationException e) {
			Game.I.warn("Could not put the shader pack back", e);
		}
	}
}
