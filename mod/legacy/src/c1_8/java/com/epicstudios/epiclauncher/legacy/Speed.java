package com.epicstudios.epiclauncher.legacy;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.rewind.Exporter;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GLContext;

/**
 * The faster ways of drawing that old Minecraft needs; they come with the FPS Boost module.
 * Minecraft 1.12 and older sends far too many small commands to the graphics driver every frame.
 */
public final class Speed {
	private static Boolean allowed;
	/** Chunks share big buffers; fixed until the chunks are loaded again. */
	public static boolean regions;
	/** The world is drawn into the window itself, without a copy of the whole screen per frame. */
	public static boolean direct;

	private Speed() {}

	public static boolean on() {
		if (allowed == null) allowed = !FabricLoader.getInstance().isModLoaded("optifabric") && !FabricLoader.getInstance().isModLoaded("optifine");
		return allowed && Modules.BOOST.enabled();
	}

	public static boolean wantsRegions() { return on() && GLContext.getCapabilities().OpenGL15; }

	/** Before each frame. */
	public static void frame() {
		MinecraftClient mc = MinecraftClient.getInstance();
		direct = on() && mc.world != null && !Rewind.playing() && Exporter.running() == null && mc.gameRenderer.getShader() == null;
	}

	// ---- parts of the HUD ----

	private static final long REFRESH = 1000000000L / 60;
	private static final int[] LISTS = new int[2];
	private static final long[] DRAWN = new long[2], SIZE = new long[2];

	/** Repeats what `draw` drew a moment ago instead of doing all of it again; it is redone 60 times a second. */
	public static void hud(int part, Runnable draw) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (!on() || !Modules.BOOST.hud.on() || mc.currentScreen != null || Rewind.playing()) {
			draw.run();
			return;
		}
		if (LISTS[part] == 0) LISTS[part] = GL11.glGenLists(1);
		long now = System.nanoTime(), size = (long) mc.width << 32 | mc.height << 4 | mc.options.guiScale;
		GfxImpl.rest();
		if (now - DRAWN[part] >= REFRESH || SIZE[part] != size) {
			DRAWN[part] = now;
			SIZE[part] = size;
			GL11.glNewList(LISTS[part], GL11.GL_COMPILE);
			try {
				draw.run();
				GfxImpl.rest();
			} finally {
				GL11.glEndList();
			}
		}
		GL11.glCallList(LISTS[part]);
	}
}
