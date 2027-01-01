package com.epicstudios.epiclauncher.client;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.Watermark;
import com.epicstudios.epiclauncher.client.rewind.Playback;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.epicstudios.epiclauncher.client.rewind.Session;
import com.epicstudios.epiclauncher.client.ui.HudEditor;

/** Runs the mods and draws the HUD. The code for each Minecraft version calls these methods. */
public final class EpicClient {
	public static Key MENU_KEY;
	/** Goes up 20 times a second, for things that stay the same until the next step of the game. */
	public static int ticks;
	private static int saveTimer;
	private static boolean inWorld;

	private EpicClient() {}

	/** Game.I must be set before this. */
	public static void init() {
		MENU_KEY = Game.I.key("menu", "Open Epic Client", Game.RSHIFT);
		Friends.init();
		ClientConfig.load();
		Epyc.update();
		Modules.CAPES.update();
		FastVideo.init();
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
		ticks++;
		Style.nextTick();
		FastVideo.tick();
		if (++saveTimer >= 20) {
			saveTimer = 0;
			AppMods.update();
			ServerFile.update();
			ClientConfig.saveIfChanged();
		}
		Modules.CAPES.clock();
		Friends.tick();
		AdminMessages.tick();
		if (Game.I.inWorld()) Game.I.glint(Modules.GLINT); // also when it is off, and in replays with their own mods
		if (Rewind.playing()) {
			// only what the HUD needs; nothing may chat, beep or press keys in a replay
			if (Game.I.inWorld()) for (Module m : Modules.ALL) if (m instanceof HudModule && m.keys.isEmpty() && m.enabled()) m.tick();
			return;
		}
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
		FastVideo.playing();
		for (Module m : Modules.ALL) if (m.enabled()) m.tick();
	}

	/** The mods and menus the player saw when this was recorded. */
	private static void drawReplay(Gfx g, Playback r) {
		if (r.hidesHud()) return;
		if (r.showsMods()) {
			if (Modules.WAYPOINTS.enabled()) Modules.WAYPOINTS.draw(g);
			if (Modules.CROSSHAIR.enabled()) Modules.CROSSHAIR.draw(g);
			for (Module m : Modules.ALL) {
				if (m == Modules.REWIND || !m.enabled()) continue;
				if (m.hasOverlay()) m.overlay(g);
				if (m instanceof HudModule) ((HudModule) m).render(g, false);
			}
		}
		r.drawScreen(g);
	}

	/** Every chat line the server sends, as plain text. */
	public static void chat(String text) {
		if (Rewind.playing()) return;
		Modules.AUTO_GG.chat(text);
		Modules.CHAT_PING.chat(text);
	}

	/** Once per frame in a world, also in frames that repeat the HUD of an earlier one. */
	public static void frame() {
		Session s = Session.active();
		if (s != null) s.frame();
		if (!Game.I.hudHidden() && !(Game.I.screen() instanceof HudEditor)) Stats.frame();
	}

	public static void drawHud(Gfx g) {
		if (!Game.I.inWorld()) return;
		Style.frame();
		if (Rewind.playing()) {
			drawReplay(g, Playback.active());
			return;
		}
		frame();
		if (Game.I.hudHidden()) return;
		if (Game.I.screen() instanceof HudEditor) return;
		if (Modules.WAYPOINTS.enabled()) Modules.WAYPOINTS.draw(g);
		if (Modules.CROSSHAIR.enabled()) Modules.CROSSHAIR.draw(g);
		Game.I.drawHud(() -> {
			boolean hidden = Modules.AUTO_HIDE.hidden();
			for (Module m : Modules.ALL) {
				if (!m.enabled()) continue;
				if (m.hasOverlay()) m.overlay(g);
				if ((!hidden || m == Modules.REWIND) && m instanceof HudModule) ((HudModule) m).render(g, false);
			}
			Friends.popups(g, g.width());
			AdminMessages.draw(g);
		});
	}
}
