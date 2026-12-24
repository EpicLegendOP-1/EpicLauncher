package com.epicstudios.epiclauncher.legacy;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.rewind.Exporter;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.mojang.blaze3d.platform.GlStateManager;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.world.World;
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

	/** A part of the HUD is being put into a display list, which can't hold a second one that is still being made. */
	static boolean recording;

	/** A chunk section that knows what is in it: 1 = mobs, players or items, 2 = chests, signs and the like. */
	public interface Holder {
		int epic$holds(World world, int tick);
	}

	private Speed() {}

	public static boolean on() {
		if (allowed == null) allowed = !FabricLoader.getInstance().isModLoaded("optifabric") && !FabricLoader.getInstance().isModLoaded("optifine");
		return allowed && Modules.BOOST.enabled();
	}

	public static boolean wantsRegions() { return on() && GLContext.getCapabilities().OpenGL15; }

	/** Before each frame. */
	public static void frame() {
		Letters.reset();
		MinecraftClient mc = MinecraftClient.getInstance();
		direct = on() && mc.world != null && !Rewind.playing() && Exporter.running() == null && mc.gameRenderer.getShader() == null;
	}

	// ---- parts of the HUD ----

	private static final long REFRESH = 1000000000L / 60;
	private static final int[] LISTS = new int[3];
	private static final long[] DRAWN = new long[3], SIZE = new long[3];

	/** Repeats what `draw` drew a moment ago instead of doing all of it again; it is redone 60 times a second. */
	public static void hud(int part, Runnable draw) { hud(part, draw, GfxImpl::rest); }

	/** The scoreboard at the side. */
	public static void board(Runnable draw) {
		hud(2, draw, () -> {
			GfxImpl.rest();
			GlStateManager.disableBlend(); // its text is almost transparent, but drawn without blending
			GlStateManager.enableDepthTest();
		});
	}

	/** rest: brings the settings of the graphics driver to the same point before and after. */
	private static void hud(int part, Runnable draw, Runnable rest) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (!on() || !Modules.BOOST.hud.on() || mc.currentScreen != null || Rewind.playing()) {
			draw.run();
			return;
		}
		if (LISTS[part] == 0) LISTS[part] = GL11.glGenLists(1);
		long now = System.nanoTime(), size = (long) mc.width << 32 | mc.height << 4 | mc.options.guiScale;
		rest.run();
		if (now - DRAWN[part] >= REFRESH || SIZE[part] != size) {
			DRAWN[part] = now;
			SIZE[part] = size;
			recording = true;
			GL11.glNewList(LISTS[part], GL11.GL_COMPILE);
			try {
				draw.run();
				rest.run();
			} finally {
				GL11.glEndList();
				recording = false;
			}
		}
		GL11.glCallList(LISTS[part]);
	}
}
