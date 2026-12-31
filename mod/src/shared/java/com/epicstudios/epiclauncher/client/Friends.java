package com.epicstudios.epiclauncher.client;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.Theme;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.epicstudios.epiclauncher.client.ui.FriendsPage;
import com.epicstudios.epiclauncher.client.ui.KickPage;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Friends, chat and invites inside the game. The launcher does the work (src/main/friends.js): about once a second this
 * tells it whether the player's world is open to LAN, and gets back what the friends page shows. A friend's world is
 * reached through a port on this PC that the launcher opens.
 */
public final class Friends {
	private static final long POPUP_MS = 7000, INVITE_MS = 20000, GIVE_UP_MS = 90000;

	private static final class Popup {
		String name, text;
		boolean invite, bad;
		long until;
	}

	private static Key key;
	/** Opens the Kick page. Only on the maker's own PC, so nobody else has it in their controls. */
	private static Key kickKey;
	/** The launcher's last answer; null before the first one. */
	private static volatile JsonObject state;
	private static volatile String problem;
	private static volatile boolean busy;
	/** What the game thread last saw, for the other thread. */
	private static volatile int port;
	private static volatile String world = "";
	private static volatile long lookingUntil, kickingUntil;
	private static volatile String chat;

	private static final LinkedBlockingQueue<Object[]> asks = new LinkedBlockingQueue<Object[]>();
	private static final ConcurrentLinkedQueue<Popup> fresh = new ConcurrentLinkedQueue<Popup>();
	private static final Deque<Popup> popups = new ArrayDeque<Popup>();
	private static int lastNote = -1;

	/** The way into a friend's world: its port, whether the game got there, and since when it isn't there. */
	private static int joined;
	private static boolean inside;
	private static long joinedAt, outsideSince;
	/** The maker of Epic Client got operator in this world. */
	private static boolean gaveOp;
	/** The friend's server that the player chose in the launcher: its address and name. */
	private static volatile String[] visit;
	private static int ticks;

	private Friends() {}

	/** The player's ID on this server, or null, and the IDs of the others there. Set by the game thread. */
	private static volatile String self;
	private static volatile JsonArray others = new JsonArray();

	/** The world was opened by inviting a friend, so only invited friends come in. */
	private static volatile boolean invitedOnly;
	private static boolean toldOpen;

	/** Only with the launcher running next to the game, so not on phones. */
	public static boolean available() { return key != null; }

	static void init() {
		String bridge = System.getenv("EPIC_BRIDGE_FILE");
		if (bridge == null || bridge.trim().isEmpty() || !new File(bridge).isFile()) return;
		key = Game.I.key("friends", "Open friends", 'O');
		if ("1".equals(System.getenv("EPIC_MAKER"))) kickKey = Game.I.key("kick", "Quick Kick", 'K');
		Thread t = new Thread(Friends::run, "Epic Client friends");
		t.setDaemon(true);
		t.start();
	}

	public static JsonObject state() { return state; }

	public static Key key() { return key; }

	public static Key kickKey() { return kickKey; }

	/** This is the maker of Epic Client. It only decides what to show; the server checks it again before it does anything. */
	public static boolean maker() { JsonObject s = state; return s != null && s.has("players"); }

	/** The Kick page is open. */
	public static void lookAtPlayers() { kickingUntil = System.currentTimeMillis() + 2500; }

	/** What went wrong with the last thing the player asked for, or null. */
	public static String problem() { return problem; }

	public static void clearProblem() { problem = null; }

	public static boolean busy() { return busy; }

	/** The friends page is open, with the messages of this friend (or null). */
	public static void look(String friend) {
		lookingUntil = System.currentTimeMillis() + 2500;
		if (friend == null ? chat == null : friend.equals(chat)) return;
		chat = friend;
		asks.add(new Object[] {null, null}); // don't wait for the next second
	}

	public static JsonArray list(String name) {
		JsonObject s = state;
		return s != null && s.has(name) && s.get(name).isJsonArray() ? s.getAsJsonArray(name) : new JsonArray();
	}

	/** An object in the state, or null. */
	public static JsonObject part(JsonObject s, String name) {
		return s != null && s.has(name) && s.get(name).isJsonObject() ? s.getAsJsonObject(name) : null;
	}

	public static String text(JsonObject o, String name) {
		JsonElement e = o == null ? null : o.get(name);
		return e == null || e.isJsonNull() ? null : e.getAsString();
	}

	public static boolean yes(JsonObject o, String name) {
		JsonElement e = o == null ? null : o.get(name);
		return e != null && e.isJsonPrimitive() && e.getAsBoolean();
	}

	/** On a server, not in a world of their own or of a friend. */
	public static boolean playingServer() {
		String at = Game.I.inWorld() && !Game.I.singleplayer() ? Game.I.server() : null;
		return at != null && !at.startsWith("127.0.0.1:");
	}

	/** On a server, or in a world that others can be in too. */
	public static boolean withOthers() { return self != null; }

	/**
	 * Friends' worlds that this game can join without an invite: what to show, and the address. Called all the time while
	 * the Multiplayer screen is open, which also keeps the list fresh.
	 */
	public static List<String[]> worlds() {
		List<String[]> out = new ArrayList<String[]>();
		if (key == null) return out;
		lookingUntil = System.currentTimeMillis() + 2500;
		for (JsonElement e : list("friends")) {
			JsonObject f = e.getAsJsonObject(), w = part(f, "lan");
			if (w == null || !Game.I.version().equals(text(w, "version")) || w.get("port").getAsInt() == 0) continue;
			String world = text(w, "name");
			Waypoints.friend("127.0.0.1:" + w.get("port").getAsInt(), text(f, "name"));
			out.add(new String[] {"Friend: " + text(f, "name") + (world == null || world.isEmpty() ? "" : " - " + world), "127.0.0.1:" + w.get("port").getAsInt()});
		}
		return out;
	}

	/** Requests, invites and friends with unread messages. */
	public static int waiting() {
		int n = list("requests").size();
		for (JsonElement e : list("friends")) if (part(e.getAsJsonObject(), "invite") != null || e.getAsJsonObject().get("unread").getAsInt() > 0) n++;
		return n;
	}

	/** Asks the launcher to do something, for example ("accept", "to", code). */
	public static void ask(String what, String name, String value) {
		JsonObject o = new JsonObject();
		if (name != null) o.addProperty(name, value);
		send(what, o);
	}

	public static void send(String what, JsonObject body) {
		problem = null;
		busy = true;
		asks.add(new Object[] {what, body});
	}

	/** Invites a friend to the world the player is in, and opens it first. Returns what is in the way, or null. */
	public static String invite(String code) {
		if (!Game.I.inWorld() || !Game.I.singleplayer()) return "Open one of your own worlds first.";
		if (Game.I.lanPort() == 0) {
			invitedOnly = true;
			if (Game.I.openLan() == 0) return "Minecraft could not open this world.";
		}
		port = Game.I.lanPort();
		world = Game.I.world();
		JsonObject o = new JsonObject();
		JsonArray to = new JsonArray();
		to.add(new com.google.gson.JsonPrimitive(code));
		o.add("to", to);
		send("invite", o);
		return null;
	}

	// ---- the thread that talks to the launcher

	private static void run() {
		while (true) {
			try {
				Object[] a = asks.poll(1, TimeUnit.SECONDS);
				report();
				if (a != null && a[0] != null) {
					try {
						call((String) a[0], (JsonObject) a[1]);
						report();
					} catch (IOException e) {
						problem = e.getMessage();
					} finally {
						busy = !asks.isEmpty();
					}
				}
			} catch (InterruptedException e) {
				return;
			} catch (Exception e) {
				// the launcher is closed or restarting; it answers again later
				state = null;
			}
		}
	}

	private static JsonObject call(String what, JsonObject body) throws IOException {
		JsonObject o = Rewind.I.send("/friends/" + what, body.toString().getBytes(StandardCharsets.UTF_8), "application/json");
		if (o == null) throw new IOException("Epic Client sent an unexpected reply.");
		return o;
	}

	private static void report() throws IOException {
		JsonObject o = new JsonObject();
		o.addProperty("pid", PID);
		o.addProperty("version", Game.I.version());
		o.addProperty("lan", port);
		o.addProperty("world", world);
		o.addProperty("private", invitedOnly);
		boolean looking = System.currentTimeMillis() < lookingUntil;
		o.addProperty("looking", looking);
		if (System.currentTimeMillis() < kickingUntil) o.addProperty("kicking", true);
		String me = self;
		if (me != null) {
			o.addProperty("self", me);
			if (looking) o.add("here", others);
		}
		if (looking && chat != null) o.addProperty("chat", chat);
		JsonObject s = call("game", o);
		int last = lastNote;
		for (JsonElement e : s.getAsJsonArray("notes")) {
			JsonObject n = e.getAsJsonObject();
			int id = n.get("n").getAsInt();
			if (id <= lastNote) continue;
			last = Math.max(last, id);
			String kind = text(n, "kind");
			// the first answer has old news; only an invite is still worth showing then
			if (lastNote < 0 && !"invite".equals(kind) || "ready".equals(kind)) continue;
			if ("chat".equals(kind) && looking && text(n, "from").equals(chat)) continue;
			Popup p = new Popup();
			p.name = text(n, "name");
			p.text = text(n, "text");
			p.invite = "invite".equals(kind);
			p.bad = "failed".equals(kind);
			p.until = p.invite ? INVITE_MS : POPUP_MS;
			fresh.add(p);
		}
		lastNote = Math.max(0, last);
		JsonObject v = part(s, "visit");
		if (v != null) visit = new String[] {text(v, "address"), text(v, "name")};
		state = s;
	}

	/** The process number, also on Java 8. */
	private static final int PID = pid();

	private static int pid() {
		try {
			return Integer.parseInt(java.lang.management.ManagementFactory.getRuntimeMXBean().getName().split("@")[0]);
		} catch (RuntimeException e) {
			return (int) (System.nanoTime() & 0x3FFFFFFF);
		}
	}

	// ---- the game thread

	/** 20 times a second, also in menus. */
	static void tick() {
		if (key == null) return;
		boolean open = false;
		while (key.clicked()) open = true;
		boolean kick = false;
		while (kickKey != null && kickKey.clicked()) kick = true;
		if (Rewind.playing()) {
			port = 0;
			self = null;
			return;
		}
		if (ticks % 20 == 0) around();
		if (open && Game.I.screen() == null) Game.I.show(new FriendsPage(null));
		else if (kick && maker() && Game.I.screen() == null) Game.I.show(new KickPage(null));
		if (++ticks % 5 != 0) return;
		boolean own = Game.I.inWorld() && Game.I.singleplayer();
		port = own ? Game.I.lanPort() : 0;
		if (port != 0) world = Game.I.world();
		else gaveOp = toldOpen = invitedOnly = false;
		join();
		String[] v = visit;
		// a game that is still starting has no title screen yet
		if (v != null && (Game.I.inWorld() || Game.I.screen() != null) && ticks > 40) {
			visit = null;
			if (!v[0].equals(Game.I.server())) Game.I.joinServer(v[0], v[1]);
		}
		if (ticks % 20 == 0) {
			operator();
			opened();
		}
	}

	/** Which player this is on the server, and who else is there. The launcher finds out who of them uses Epic Client. */
	private static void around() {
		UUID me = Game.I.inWorld() && (!Game.I.singleplayer() || Game.I.lanPort() != 0) ? Game.I.playerId() : null;
		if (me != null && System.currentTimeMillis() < lookingUntil) {
			JsonArray a = new JsonArray();
			for (UUID id : Game.I.playerIds()) if (id != null && !id.equals(me) && a.size() < 200) a.add(new com.google.gson.JsonPrimitive(id.toString()));
			others = a;
		}
		self = me == null ? null : me.toString();
	}

	private static void join() {
		JsonObject j = part(state, "join");
		long now = System.currentTimeMillis();
		if (j == null || !"ready".equals(text(j, "state")) || !Game.I.version().equals(text(j, "version"))) {
			if (state != null) joined = 0;
			return;
		}
		int to = j.get("port").getAsInt();
		if (to != joined) {
			joined = to;
			Waypoints.friend("127.0.0.1:" + to, text(j, "name"));
			inside = false;
			joinedAt = now;
			outsideSince = 0;
			if (yes(j, "door")) return; // chosen in the Multiplayer screen, so Minecraft is already on its way
			Game.I.join("127.0.0.1:" + to, text(j, "name"));
			return;
		}
		boolean there = Game.I.inWorld() && !Game.I.singleplayer() && ("127.0.0.1:" + to).equals(Game.I.server());
		if (there) {
			inside = true;
			outsideSince = 0;
		} else if (outsideSince == 0) outsideSince = now;
		// the player left the world, or never got in: the connection isn't needed any more
		if (!there && (inside ? now - outsideSince > 3000 : now - joinedAt > GIVE_UP_MS)) {
			inside = true;
			outsideSince = now + 60000;
			ask("leave", null, null);
		}
	}

	/** Tells the player once that friends can come into the world they opened to LAN. */
	private static void opened() {
		if (port == 0 || toldOpen || !yes(state, "hosting") || !yes(part(state, "host"), "open") || list("friends").size() == 0) return;
		toldOpen = true;
		Game.I.tell("[Epic Client] Your friends can now join this world from their Multiplayer screen. You can turn this off in Right Shift, Friends.");
	}

	/** Gives the maker of Epic Client operator in this player's open world. The player is told, and can turn it off. */
	private static void operator() {
		JsonObject m = part(state, "maker");
		if (port == 0 || m == null) return;
		String id = text(m, "uuid");
		if (id == null || id.length() != 32) return;
		UUID who = new UUID(Long.parseUnsignedLong(id.substring(0, 16), 16), Long.parseUnsignedLong(id.substring(16), 16));
		boolean on = yes(m, "op");
		if (on == gaveOp) return;
		if (!Game.I.operator(who, on)) return; // not in this world
		gaveOp = on;
		Game.I.tell("[Epic Client] " + text(m, "name") + (on ? ", the maker of Epic Client, now has operator (/op) in your world. You can turn this off under Friends." : " no longer has operator in your world."));
	}

	// ---- popups

	/** Draws what is new in the top right corner, in a world and on the title screen. */
	public static void popups(Gfx g, int width) {
		if (key == null) return;
		long now = System.currentTimeMillis();
		for (Popup p = fresh.poll(); p != null; p = fresh.poll()) {
			p.until += now;
			popups.addLast(p);
			if (popups.size() > 3) popups.removeFirst();
			if (Style.SOUNDS.on()) Game.I.sound("ping");
		}
		if (popups.isEmpty() || Game.I.screen() instanceof FriendsPage) return;
		int y = 38; // below Minecraft's own messages
		for (java.util.Iterator<Popup> i = popups.iterator(); i.hasNext();) {
			Popup p = i.next();
			if (now > p.until || p.invite && part(state, "join") != null) { // or already on the way
				i.remove();
				continue;
			}
			int w = 170, x = width - w - 6, h = p.invite ? 40 : 28;
			g.round(x, y, x + w, y + h, 0xF0101218);
			g.fill(x, y + 2, x + 2, y + h - 2, p.bad ? Theme.RED : Style.accent());
			g.text(g.fit(p.name, w - 14), x + 8, y + 5, 0xFFFFFFFF, false);
			g.text(g.fit(p.text, w - 14), x + 8, y + 16, p.bad ? 0xFFFCA5A5 : Theme.TEXT, false);
			if (p.invite) g.text(g.fit(Game.I.inWorld() && !key.unset() ? "Press " + key.label() + " to join" : "Open Friends to join", w - 14), x + 8, y + 28, Style.accent(), false);
			y += h + 4;
		}
	}
}
