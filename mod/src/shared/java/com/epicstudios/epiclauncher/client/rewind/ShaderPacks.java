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

	private static Object call(Object on, String method, Object... args) throws ReflectiveOperationException {
		Class<?> c = on instanceof Class ? (Class<?>) on : on.getClass();
		Class<?>[] types = new Class<?>[args.length];
		for (int i = 0; i < args.length; i++) types[i] = args[i] instanceof Boolean ? boolean.class : String.class;
		return c.getMethod(method, types).invoke(on instanceof Class ? null : on, args);
	}

	/** The packs in the shaderpacks folder. */
	public static List<String> list() {
		List<String> out = new ArrayList<String>();
		if (!available()) return out;
		try {
			File[] all = ((Path) call(iris(), "getShaderpacksDirectory")).toFile().listFiles();
			if (all != null) for (File f : all) if (f.getName().endsWith(".zip") || f.isDirectory() && new File(f, "shaders").isDirectory()) out.add(f.getName());
		} catch (ReflectiveOperationException e) {
			Game.I.warn("Could not list the shader packs", e);
		}
		Collections.sort(out, String.CASE_INSENSITIVE_ORDER);
		return out;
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
			set(config, pack.isEmpty() ? oldPack : pack, !pack.isEmpty());
		} catch (ReflectiveOperationException e) {
			Game.I.warn("Could not change the shader pack", e);
		}
	}

	private static void set(Object config, String pack, boolean on) throws ReflectiveOperationException {
		call(config, "setShaderPackName", (Object) pack); // null: none was ever picked
		call(config, "setShadersEnabled", on);
		call(config, "save");
		call(iris(), "reload");
	}

	/** Back to how the player had it. */
	static void restore() {
		if (!changed) return;
		changed = false;
		try {
			set(call(iris(), "getIrisConfig"), oldPack, oldOn);
		} catch (ReflectiveOperationException e) {
			Game.I.warn("Could not put the shader pack back", e);
		}
	}
}
