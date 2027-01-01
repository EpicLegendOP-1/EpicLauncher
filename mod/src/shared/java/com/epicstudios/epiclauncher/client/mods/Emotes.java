package com.epicstudios.epiclauncher.client.mods;

import com.epicstudios.epiclauncher.client.ClientConfig;
import com.epicstudios.epiclauncher.client.Epyc;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Key;
import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.Setting;
import com.epicstudios.epiclauncher.client.rewind.Playback;
import com.epicstudios.epiclauncher.client.ui.EmotePage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Emotes: short dances that players buy with Epyc and pick with a key.
 *
 * Others see them without any request to a server of ours. Minecraft tells everyone nearby which parts of a skin a player
 * shows, as eight switches of which it uses seven. To start an emote the game turns the eighth one on for a moment and puts
 * the number of the emote into the others. Players without Epic Client only see parts of the skin blink. The first three
 * switches hold 1 to 5, or 0 to stop. For all emotes after that they hold a 6, which Epic Client 1.6.1 and 1.6.2 leave alone,
 * and the next four count on from there, up to 21, so they are all in use. Minecraft 1.7.10 has no such switches, so there only the player sees their own emotes.
 */
public final class Emotes extends Module {
	/** Also in api/launcher/_epyc.js, which has the prices. The rarest first. */
	public static final Emote[] ALL = {
		new Emote(1, "l", "Take The L", 2, 7), new Emote(6, "sword", "Hero Sword", 2, 9), new Emote(16, "orb", "Star Orb", 2, 8), new Emote(7, "power", "Power Up", 2, 8),
		new Emote(8, "guitar", "Air Guitar", 1, 8), new Emote(9, "flip", "Backflip", 1, 6), new Emote(10, "headspin", "Headspin", 1, 6.5f), new Emote(17, "brush", "Shoulder Brush", 1, 6),
		new Emote(18, "moonwalk", "Moonwalk", 1, 8), new Emote(2, "meditate", "Meditate", 1, 12), new Emote(4, "groove", "Groove", 1, 9),
		new Emote(5, "dab", "Dab", 0, 7), new Emote(3, "cheer", "Cheer", 0, 7), new Emote(11, "kick", "Kick Dance", 0, 7), new Emote(12, "robot", "Robot", 0, 8), new Emote(13, "laugh", "Laugh", 0, 6),
		new Emote(14, "clap", "Clap", 0, 6), new Emote(15, "wave", "Wave", 0, 5), new Emote(19, "shiver", "Shivering", 0, 6), new Emote(20, "sneak", "Snooper", 0, 7), new Emote(21, "salute", "Salute", 0, 4.5f),
	};
	private static final int SIGN = 0x80, NUMBER = 7, MORE = 6, SIGN_TICKS = 6;
	/** Sparks and sounds only for so many others at once; their moves cost nothing worth counting. */
	private static final int MOST = 6;

	/** True while an emote makes its sparks: FPS Boost and Battle Boost must not leave out any of these. */
	static boolean drawing;

	private static final class Now {
		/** The last tick whose sounds were played. */
		int heard = -1;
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
	private final Setting.Num volume = num("volume", "Sound", 100, 0, 100, 5, "%");
	private final Setting.Hidden moved = hidden("moved", 0);

	/** So many emotes fit on the wheel. */
	public static final int WHEEL = 8;
	/** What the player chose for the wheel: the emotes in their order, and after a ; the ones they left off. Empty: the rarest ones. */
	private final Setting.Text chosen = text("wheel", "", "");

	/** Who does what right now. Read while drawing. */
	private final Map<UUID, Now> now = new ConcurrentHashMap<UUID, Now>();
	/** What players' switches said the last time. */
	private final Map<UUID, Integer> seen = new ConcurrentHashMap<UUID, Integer>();
	private int signLeft, view = -1;

	public Emotes() {
		super("emotes", "Emotes", "Press B for a dance that other Epic Client players see too. Moving stops it.", Category.VISUAL, "user", true);
		chosen.when(() -> false);
	}

	/**
	 * The emotes on the wheel, at most eight. Emotes that came after the player chose join them while there is room, so
	 * that nobody has to look for what they just won.
	 */
	public List<Emote> wheel() {
		String[] parts = chosen.get().split(";", 2);
		List<Emote> on = new ArrayList<Emote>();
		for (String id : parts[0].split(",")) {
			Emote e = find(id);
			if (e != null && on.size() < WHEEL && !on.contains(e) && Epyc.emote(id) == 0) on.add(e);
		}
		List<String> off = parts.length < 2 ? new ArrayList<String>() : Arrays.asList(parts[1].split(","));
		for (Emote e : ALL) if (on.size() < WHEEL && !on.contains(e) && !off.contains(e.id) && Epyc.emote(e.id) == 0) on.add(e);
		return on;
	}

	/** Puts one of the player's emotes on the wheel or takes it off. False if the wheel is full. */
	public boolean choose(Emote e) {
		List<Emote> on = wheel();
		if (!on.remove(e)) {
			if (on.size() >= WHEEL) return false;
			on.add(e);
		}
		StringBuilder s = new StringBuilder(), off = new StringBuilder();
		for (Emote o : on) s.append(o.id).append(',');
		for (Emote o : ALL) if (!on.contains(o) && Epyc.emote(o.id) == 0) off.append(o.id).append(',');
		chosen.set(s + ";" + off);
		ClientConfig.changed();
		return true;
	}

	/** The emote with this name on the server, or null. */
	public static Emote find(String id) {
		for (Emote e : ALL) if (e.id.equals(id)) return e;
		return null;
	}

	static Emote find(int number) {
		for (Emote e : ALL) if (e.number == number) return e;
		return null;
	}

	/** The switches for the number of an emote. */
	static int bits(int number) { return SIGN | (number < MORE ? number : MORE | number - MORE << 3); }

	/** The number that these switches stand for. */
	static int number(int parts) { return (parts & NUMBER) == MORE ? MORE + (parts >> 3 & 15) : parts & NUMBER; }

	/** False almost always, so that drawing players costs nothing. */
	public boolean any() { return !now.isEmpty(); }

	/** Whether an emote moves this player right now. */
	public boolean moves(UUID player) { return player != null && !now.isEmpty() && now.containsKey(player); }

	/** How the player's body stands right now, or null as usual. The last number says how much of it: 0 to 1. */
	public float[] pose(UUID player) {
		Now n = player == null ? null : now.get(player);
		if (n == null) return null;
		float t = (System.nanoTime() - n.at) / 1e9f, left = n.emote.seconds - t;
		if (left <= 0) return null;
		float[] p = n.emote.pose(t);
		float f = Math.min(1, Math.min(t, left) / 0.25f);
		p[Emote.SIZE] = f * f * (3 - 2 * f);
		return p;
	}

	/** The sword or the star that this player lifts: where it is, as a joint like the arm's, its size, and 1 for the star. Null as usual. */
	public float[] sword(UUID player) {
		Now n = player == null || now.isEmpty() ? null : now.get(player);
		boolean star = n != null && n.emote.id.equals("orb");
		if (n == null || !star && !n.emote.id.equals("sword")) return null;
		float[] p = pose(player);
		if (p == null || star && p[Emote.SWORD + 6] == 0) return null;
		float[] to = Arrays.copyOfRange(p, Emote.SWORD, Emote.SWORD + 8);
		to[7] = star ? 1 : 0;
		return to;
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
		Game.I.parts(number < MORE ? parts & ~NUMBER | bits(number) : bits(number));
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
			Emote e = find(number(parts));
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
				continue;
			}
			if (at == null || !self && --most < 0) continue;
			int t = (int) ((System.nanoTime() - e.at) / 50_000_000L);
			// a tick that comes late plays what it missed, but not after a long stop
			for (int k = Math.max(e.heard + 1, t - 3); k <= t; k++) Tune.play(e.emote, k, at, volume.f() / 100);
			e.heard = Math.max(e.heard, t);
			if (sparks.on()) {
				drawing = true;
				try {
					e.emote.sparks(at, t);
				} finally {
					drawing = false;
				}
			}
		}
	}
}
