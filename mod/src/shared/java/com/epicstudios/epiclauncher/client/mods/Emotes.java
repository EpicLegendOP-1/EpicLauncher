package com.epicstudios.epiclauncher.client.mods;

import com.epicstudios.epiclauncher.client.ClientConfig;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Key;
import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.Setting;
import com.epicstudios.epiclauncher.client.rewind.Playback;
import com.epicstudios.epiclauncher.client.ui.EmotePage;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Emotes: short dances that players buy with Epyc and pick with a key.
 *
 * Others see them without any request to a server of ours. Minecraft tells everyone nearby which parts of a skin a player
 * shows, as eight switches of which it uses seven. To start an emote the game turns the eighth one on for a moment and puts
 * the number of the emote into the first three. Players without Epic Client only see the skin's cape, jacket and one sleeve
 * blink. Minecraft 1.7.10 has no such switches, so there only the player sees their own emotes.
 */
public final class Emotes extends Module {
	/** Also in api/launcher/_epyc.js, which has the prices. The best one first. */
	public static final Emote[] ALL = {
		new Emote(1, "l", "The L", 0xFFFF4B4B, 7), new Emote(2, "meditate", "Meditate", 0xFFA24BFF, 12), new Emote(3, "cheer", "Cheer", 0xFFFFD23F, 7),
		new Emote(4, "groove", "Groove", 0xFFFF5AD0, 9), new Emote(5, "dab", "Dab", 0xFF5AA8FF, 7),
	};
	private static final int SIGN = 0x80, NUMBER = 7, SIGN_TICKS = 6;
	/** Sparks only for so many others at once; their moves cost nothing worth counting. */
	private static final int MOST = 6;

	private static final class Now {
		final Emote emote;
		final long at = System.nanoTime();
		final double x, y, z;

		Now(Emote emote, double[] body) {
			this.emote = emote;
			x = body[0];
			y = body[1];
			z = body[2];
		}
	}

	private final Key open = key("emotes", "Open the emotes", 'B');
	private final Setting.Bool others = bool("others", "Show emotes of other players", true);
	private final Setting.Bool turn = bool("view", "Show me from the front", true);
	private final Setting.Bool sparks = bool("sparks", "Sparks", true);
	private final Setting.Hidden moved = hidden("moved", 0);

	/** Who does what right now. Read while drawing. */
	private final Map<UUID, Now> now = new ConcurrentHashMap<UUID, Now>();
	/** What players' switches said the last time. */
	private final Map<UUID, Integer> seen = new ConcurrentHashMap<UUID, Integer>();
	private int signLeft, ticks, view = -1;

	public Emotes() { super("emotes", "Emotes", "Press B for a dance that other Epic Client players see too. Moving stops it.", Category.VISUAL, "user", true); }

	static Emote find(int number) {
		for (Emote e : ALL) if (e.number == number) return e;
		return null;
	}

	/** False almost always, so that drawing players costs nothing. */
	public boolean any() { return !now.isEmpty(); }

	/** How the player's body stands right now, or null as usual. The last number says how much of it: 0 to 1. */
	public float[] pose(UUID player) {
		Now n = player == null ? null : now.get(player);
		if (n == null) return null;
		float t = (System.nanoTime() - n.at) / 1e9f, left = n.emote.seconds - t;
		if (left <= 0) return null;
		float[] p = java.util.Arrays.copyOf(n.emote.pose(t), Emote.SIZE + 1);
		float f = Math.min(1, Math.min(t, left) / 0.25f);
		p[Emote.SIZE] = f * f * (3 - 2 * f);
		return p;
	}

	/** Starts one of the player's own emotes. */
	public void play(Emote e) {
		UUID me = Game.I.playerId();
		double[] at = me == null ? null : Game.I.body(me);
		if (at == null) return;
		now.put(me, new Now(e, at));
		sign(e.number);
		if (turn.on() && view < 0 && Game.I.perspective() == 0) {
			view = 0;
			Game.I.perspective(2);
		}
	}

	private void sign(int number) {
		int parts = Game.I.parts(Game.I.playerId());
		if (parts < 0) return;
		Game.I.parts(parts & ~(SIGN | NUMBER) | SIGN | number);
		signLeft = SIGN_TICKS;
	}

	private void stop() {
		if (now.remove(Game.I.playerId()) != null) sign(0);
		back();
	}

	/** Back to the player's own eyes, unless they changed the view themselves. */
	private void back() {
		if (view == 0 && Game.I.perspective() == 2) Game.I.perspective(0);
		view = -1;
	}

	@Override public void onDisable() {
		if (Game.I.inWorld()) stop();
		now.clear();
		seen.clear();
	}

	@Override public void tick() {
		ticks++;
		if (moved.get() == 0) {
			// B was the key for waypoints before; two things on one key would both happen
			moved.set(1);
			Key other = Modules.WAYPOINTS.keys.get(0);
			String b = open.bound();
			if (b != null && b.equals(other.bound())) other.bind(new Key.Press(0, b.endsWith("48") ? b.substring(0, b.length() - 2) + "49" : b.substring(0, b.length() - 1) + "n", false));
			ClientConfig.changed();
		}
		boolean show = false;
		while (open.clicked()) show = true;
		if (Playback.active() != null) return;
		if (show && Game.I.screen() == null) Game.I.show(new EmotePage());
		if (signLeft > 0 && --signLeft == 0) Game.I.parts(-1);

		UUID me = Game.I.playerId();
		if (others.on() && enabled()) for (UUID id : Modules.LOGO.users()) {
			if (id.equals(me)) continue;
			int parts = Game.I.parts(id);
			Integer before = parts < 0 ? seen.remove(id) : seen.put(id, parts);
			if (parts < 0 || before != null && before == parts || (parts & SIGN) == 0) continue;
			Emote e = find(parts & NUMBER);
			double[] at = e == null ? null : Game.I.body(id);
			if (at == null) now.remove(id);
			else now.put(id, new Now(e, at));
		}
		int most = MOST;
		for (Iterator<Map.Entry<UUID, Now>> i = now.entrySet().iterator(); i.hasNext();) {
			Map.Entry<UUID, Now> n = i.next();
			boolean self = n.getKey().equals(me);
			Now e = n.getValue();
			double[] at = Game.I.body(n.getKey());
			// no place while the game is paused
			double dx = at == null ? 0 : at[0] - e.x, dy = at == null ? 0 : at[1] - e.y, dz = at == null ? 0 : at[2] - e.z;
			boolean over = System.nanoTime() - e.at > e.emote.seconds * 1e9, gone = dx * dx + dy * dy + dz * dz > 0.09;
			if (over || gone) {
				if (self && !over) stop();
				else {
					i.remove();
					if (self) back();
				}
			} else if (at != null && sparks.on() && (self || --most >= 0)) {
				Aura.drawing = true;
				try {
					e.emote.sparks(at[0], at[1], at[2], ticks);
				} finally {
					Aura.drawing = false;
				}
			}
		}
	}
}
