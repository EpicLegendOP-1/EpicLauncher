package com.epicstudios.epiclauncher.client;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.Watermark;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.epicstudios.epiclauncher.client.ui.HudEditor;

/** Runs the mods and draws the HUD. The code for each Minecraft version calls these methods. */
public final class EpicClient {
	public static Key MENU_KEY;
	private static int saveTimer;
	private static boolean inWorld;

	private EpicClient() {}

	/** Game.I must be set before this. */
	public static void init() {
		MENU_KEY = Game.I.key("menu", "Open Epic Client", Game.RSHIFT);
		ClientConfig.load();
		Watermark.nameB = " Client";
	}

	public static void joined() {
		Stats.joined();
		// Minecraft forgets these between worlds
		if (Modules.HITBOXES.enabled()) Modules.HITBOXES.onEnable();
		if (Modules.CHUNK_BORDERS.enabled()) Modules.CHUNK_BORDERS.onEnable();
	}

	/** 20 times a second, also in menus. */
	public static void tick() {
		if (++saveTimer >= 20) {
			saveTimer = 0;
			ClientConfig.saveIfChanged();
		}
		if (Rewind.playing()) return;
		if (!Game.I.inWorld()) {
			if (inWorld) {
				inWorld = false;
				Modules.FREELOOK.leaveWorld();
				Modules.ADAPTIVE.leaveWorld();
				Modules.MEMORY_SAVER.leaveWorld();
			}
			return;
		}
		inWorld = true;
		boolean open = false;
		while (MENU_KEY.clicked()) open = true;
		if (open && Game.I.screen() == null) Game.I.show(new HudEditor(null));
		if (Stats.follow(Game.I)) Modules.DEATH_POINT.died();
		for (Module m : Modules.ALL) if (m.enabled()) m.tick();
	}

	/** Every chat line the server sends, as plain text. */
	public static void chat(String text) {
		if (Rewind.playing()) return;
		Modules.AUTO_GG.chat(text);
		Modules.CHAT_PING.chat(text);
	}

	public static void drawHud(Gfx g) {
		if (!Game.I.inWorld() || Game.I.hudHidden() || Rewind.playing()) return; // replays show the plain game
		if (Game.I.screen() instanceof HudEditor) return;
		Stats.frame();
		if (Rewind.I != null) Modules.REWIND.drawDot(g);
		if (Modules.WAYPOINTS.enabled()) Modules.WAYPOINTS.draw(g);
		if (Modules.CROSSHAIR.enabled()) Modules.CROSSHAIR.draw(g);
		boolean hidden = Modules.AUTO_HIDE.hidden();
		for (Module m : Modules.ALL) {
			if (!m.enabled()) continue;
			if (m.hasOverlay()) m.overlay(g);
			if (!hidden && m instanceof HudModule) ((HudModule) m).render(g, false);
		}
	}
}
