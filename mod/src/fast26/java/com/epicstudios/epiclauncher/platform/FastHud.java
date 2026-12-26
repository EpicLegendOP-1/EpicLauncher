package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.client.EpicClient;
import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.mixin.fast.GuiDrawAccessor;
import com.epicstudios.epiclauncher.client.rewind.Exporter;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.mojang.blaze3d.platform.Window;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.TextureSetup;

/**
 * Minecraft works out the whole HUD again for every frame: every text, icon and box, and all their corners. That is
 * about a third of the processor time of a simple frame. With FPS Boost on, the finished HUD stays on the graphics
 * card and is drawn again as it is; it is worked out 60 times a second. Nothing is copied, so it costs no picture memory.
 */
public final class FastHud {
	private static final long REFRESH = 1_000_000_000L / 60;
	/** These pin things to places in the world, which must move with the camera in every frame. */
	private static final boolean MAPS = List.of("xaerominimap", "xaerominimapfair", "journeymap", "voxelmap").stream().anyMatch(FabricLoader.getInstance()::isModLoaded);

	private static long made, size;
	private static Object level;
	/** This frame uses the HUD of an earlier one. */
	private static boolean repeating;
	/** The HUD that is being made now may be used again. */
	private static boolean keeping;
	/** What the renderer still holds of the last HUD, or null. */
	private static List<?> kept;

	private FastHud() {}

	/** Before the HUD is worked out. True when that can be left out. */
	public static boolean begin(boolean world, Object overlay) {
		Minecraft mc = Minecraft.getInstance();
		Window w = mc.getWindow();
		long now = System.nanoTime(), s = ((long) w.getWidth() << 32 | w.getHeight()) * 31 + w.getGuiScale();
		keeping = world && overlay == null && !MAPS && Platform.screen() == null && Modules.BOOST.enabled() && Modules.BOOST.hud.on()
			&& !Rewind.playing() && Exporter.running() == null && !pinned();
		repeating = keeping && kept != null && now - made < REFRESH && s == size && level == mc.level && complete(kept);
		if (repeating) EpicClient.frame();
		else {
			made = now;
			size = s;
			level = mc.level;
		}
		return repeating;
	}

	private static boolean pinned() {
		for (Module m : Modules.PINNED) if (m != null && m.enabled() && (m != Modules.WAYPOINTS || Modules.WAYPOINTS.near)) return true;
		return false;
	}

	/** A texture can be gone, for example when a player left. */
	private static boolean complete(List<?> draws) {
		for (Object d : draws) {
			TextureSetup t = ((GuiDrawAccessor) d).epic$textures();
			// no class names here: they moved between 26.2 and 26.3
			var a = t.texure0();
			var b = t.texure1();
			var c = t.texure2();
			if (a != null && a.isClosed() || b != null && b.isClosed() || c != null && c.isClosed()) return false;
		}
		return true;
	}

	public static boolean repeating() { return repeating; }

	/** Asked when the HUD was drawn: should its buffers stay? */
	public static boolean keeping() { return keeping; }

	public static void keep(List<?> draws) { kept = draws; }

	/** A finished HUD is waiting to be drawn again, so everything it shows must stay. */
	public static boolean holding() { return kept != null; }

	/** True once, when the renderer has to let go of an earlier HUD. */
	public static boolean release() {
		boolean had = kept != null;
		kept = null;
		return had;
	}
}
