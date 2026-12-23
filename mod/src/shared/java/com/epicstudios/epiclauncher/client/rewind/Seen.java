package com.epicstudios.epiclauncher.client.rewind;

import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.Stats;

/** Numbers only the player's own game knows (FPS, clicks, zoom...), kept with every tick so the HUD of a replay is right. */
public final class Seen {
	public static final int FPS = 0, PING = 1, CPS_LEFT = 2, CPS_RIGHT = 3, LEFT = 4, RIGHT = 5, JUMPS = 6, DEATHS = 7, DISTANCE = 8, SESSION = 9, COMBO = 10,
		COMBO_AGE = 11, REACH = 12, REACH_AGE = 13, TPS = 14, HIT_AGE = 15, PLAYERS = 16, PERSPECTIVE = 17, ZOOM = 18, BUTTONS = 19, LOW = 20, FREELOOK = 21, HIDDEN = 22, COUNT = 23;

	/** The numbers of the moment a replay shows; null in normal play and in recordings from before 1.4.2. */
	public static float[] now;

	private Seen() {}

	/** True in a replay whose recording has no such numbers: the ones of the replay itself would be wrong. */
	public static boolean unknown() { return now == null && Playback.active() != null; }

	/** The recorded number in a replay, the real one otherwise. */
	public static int or(int what, int real) { return now == null ? real : Math.round(now[what]); }

	/** Seconds since then, in steps of a tenth; it stops at ten so it doesn't change all the time. */
	private static float age(long ms) { return Math.min(100, (System.currentTimeMillis() - ms) / 100) / 10f; }

	static void take(float[] v) {
		Game g = Game.I;
		v[FPS] = g.fps();
		v[PING] = g.ping();
		v[CPS_LEFT] = Stats.cps(false);
		v[CPS_RIGHT] = Stats.cps(true);
		v[LEFT] = Stats.leftClicks;
		v[RIGHT] = Stats.rightClicks;
		v[JUMPS] = Stats.jumps;
		v[DEATHS] = Stats.deaths;
		v[DISTANCE] = Math.round(Stats.distance * 2) / 2f;
		v[SESSION] = (System.currentTimeMillis() - Stats.sessionStart) / 1000;
		v[COMBO] = Stats.combo;
		v[COMBO_AGE] = age(Stats.lastComboMs);
		v[REACH] = (float) Stats.lastReach;
		v[REACH_AGE] = age(Stats.lastReachMs);
		v[TPS] = Math.round(Stats.tps() * 10) / 10f;
		v[HIT_AGE] = age(Stats.lastHitMs);
		v[PLAYERS] = g.players();
		v[PERSPECTIVE] = g.perspective();
		v[ZOOM] = Modules.ZOOM.factor();
		v[BUTTONS] = (g.attack().down() ? 1 : 0) | (g.use().down() ? 2 : 0);
		v[FREELOOK] = Modules.FREELOOK.active() ? 1 : 0;
		v[HIDDEN] = g.hudHidden() ? 1 : 0;
	}

	/** Puts the recorded numbers where the mods look for them. */
	static void show(float[] v) {
		now = v;
		if (v == null) return;
		long ms = System.currentTimeMillis();
		Stats.leftClicks = (int) v[LEFT];
		Stats.rightClicks = (int) v[RIGHT];
		Stats.jumps = (int) v[JUMPS];
		Stats.deaths = (int) v[DEATHS];
		Stats.distance = v[DISTANCE];
		Stats.sessionStart = ms - (long) v[SESSION] * 1000;
		Stats.combo = (int) v[COMBO];
		Stats.lastComboMs = ms - (long) (v[COMBO_AGE] * 1000);
		Stats.lastReach = v[REACH];
		Stats.lastReachMs = ms - (long) (v[REACH_AGE] * 1000);
		Stats.lastHitMs = ms - (long) (v[HIT_AGE] * 1000);
	}
}
