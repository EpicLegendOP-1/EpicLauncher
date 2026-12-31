package com.epicstudios.epiclauncher.client.ui;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.Theme;
import com.epicstudios.epiclauncher.client.Friends;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Key;
import com.epicstudios.epiclauncher.client.Style;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;

/** Friends on the left, the chat with one of them on the right. */
public class FriendsPage extends Canvas {
	private static final int W = 480, H = 280, X0 = 10, SPLIT = 262, X1 = W - 10, TOP = 58, ROW = 30;
	private static final int NOTHING = 0, ADD = 1, CHAT = 2;

	private final Object parent;
	private String friend, wanted = "", message = "";
	private int typing;
	/** The friend whose remove and block buttons are shown, and the one that was clicked once. */
	private String more, sure;
	private String problem;
	/** Shown for a moment instead of the friend code. */
	private long copied;

	public FriendsPage(Object parent) {
		super("Friends", W, H);
		this.parent = parent;
		Friends.clearProblem();
	}

	private static String code(String c) { return c == null ? "" : c.substring(0, 4) + "-" + c.substring(4); }

	@Override
	protected void paint(Gfx g) {
		Friends.look(friend);
		clearHits();
		g.round(-1, -1, W + 1, H + 1, Theme.alpha(Style.accent(), 0x50));
		g.round(0, 0, W, H, Style.bg());
		iconButton(g, "arrow-left", X0 - 2, 7, 16, 16, Theme.TEXT);
		hit(X0 - 2, 7, X0 + 14, 23, b -> onClose());
		g.icon("users", X0 + 19, 9, 12, Style.accent());
		g.text("Friends", X0 + 36, 12, 0xFFFFFFFF, false);
		JsonObject s = Friends.state();
		if (s == null || !Friends.yes(s, "allowed")) {
			g.centeredText(s == null ? "Epic Client is not running. Open it to see your friends." : "Accept the new privacy notice in Epic Client first.", W / 2, 120, Theme.MUTED);
			return;
		}
		JsonObject me = Friends.part(s, "me");
		if (me != null) {
			String mine = code(Friends.text(me, "code")), label = System.currentTimeMillis() - copied < 1500 ? "Copied" : "Copy my code";
			int w = g.textWidth(mine);
			g.text("My code", W - 100 - w - 8 - g.textWidth("My code"), 12, Theme.MUTED, false);
			g.text(mine, W - 100 - w, 12, 0xFFFFFFFF, false);
			button(g, label, W - 92, 7, 82, 16, false);
			hit(W - 92, 7, X1, 23, b -> {
				Game.I.copy(mine);
				copied = System.currentTimeMillis();
			});
		}
		g.fill(1, 29, W - 1, 30, 0x28FFFFFF);
		field(g, ADD, wanted, "Friend code or Microsoft name", X0, 36, SPLIT - 64 - X0, 16);
		button(g, "Add", SPLIT - 60, 36, 54, 16, true);
		hit(SPLIT - 60, 36, SPLIT - 6, 52, b -> add());
		people(g, s);
		g.fill(SPLIT, 30, SPLIT + 1, H - 26, 0x28FFFFFF);
		g.fill(1, H - 26, W - 1, H - 25, 0x28FFFFFF);
		chat(g, s);
		bottom(g, s);
	}

	private void field(Gfx g, final int which, String text, String hint, int x, int y, int w, int h) {
		boolean on = typing == which;
		g.round(x, y, x + w, y + h, 0xFF12141A);
		g.roundLine(x, y, x + w, y + h, on ? Style.accent() : Theme.LINE);
		String v = on && System.currentTimeMillis() / 500 % 2 == 0 ? text + "_" : text;
		while (g.textWidth(v) > w - 12) v = v.substring(1);
		g.text(text.isEmpty() && !on ? g.fit(hint, w - 12) : v, x + 6, y + 4, text.isEmpty() && !on ? 0xFF6B7280 : Theme.TEXT, false);
		hit(x, y, x + w, y + h, b -> typing = which);
	}

	// ---- the list ----

	private void people(Gfx g, JsonObject s) {
		scrollArea(TOP, H - 26, SPLIT - 11);
		g.clip(0, viewTop, SPLIT, viewBottom);
		int y = TOP - Math.round(scroll), start = y;
		JsonArray requests = Friends.list("requests"), friends = Friends.list("friends"), sent = Friends.list("sent");
		for (JsonElement e : requests) y = person(g, e.getAsJsonObject(), y, 'r');
		// invites first, then who is online
		for (int want = 0; want < 3; want++) for (JsonElement e : friends) {
			JsonObject f = e.getAsJsonObject();
			int rank = Friends.part(f, "invite") != null ? 0 : Friends.yes(f, "online") ? 1 : 2;
			if (rank == want) y = person(g, f, y, 'f');
		}
		for (JsonElement e : sent) y = person(g, e.getAsJsonObject(), y, 's');
		if (y == start) {
			g.text("No friends yet.", X0 + 4, y + 8, Theme.TEXT, false);
			g.text("Send your code to a friend, or add theirs.", X0 + 4, y + 20, Theme.MUTED, false);
		}
		y = around(g, s, y);
		contentH = y - start;
		g.endClip();
		scrollBar(g);
	}

	/** Players who can be added with one click: first those on this server, then everyone who is online. */
	private int around(Gfx g, JsonObject s, int y) {
		final boolean on = Friends.yes(s, "nearby");
		JsonArray near = Friends.list("near"), online = Friends.list("online");
		JsonObject host = Friends.yes(s, "hosting") ? Friends.part(s, "host") : null;
		if (Friends.playingServer()) {
			y = title(g, "Your server", y);
			boolean shown = Friends.yes(s, "sharesServer");
			option(g, "Friends see it", shown, y, "place");
			y = note(g, shown ? "Friends can see it and join you." : "Friends only see your Minecraft version.", y);
		}
		if (host != null) {
			y = title(g, "Your world", y);
			boolean open = Friends.yes(host, "open");
			option(g, "Friends can join", open, y, "open");
			y = note(g, open ? "They see it in their Multiplayer screen." : "Only friends you invite can join.", y);
		}
		if (Friends.withOthers()) {
			y = title(g, "On this server", y);
			option(g, "Let them add me", on, y, "show");
			for (JsonElement e : near) y = person(g, e.getAsJsonObject(), y, 'n');
			if (near.size() == 0) y = note(g, on ? "No one new here has Epic Client 1.5.2." : "Turn this on to add players from this server.", y);
		}
		boolean first = true;
		for (JsonElement e : online) {
			JsonObject f = e.getAsJsonObject();
			boolean here = false;
			for (JsonElement n : near) here |= Friends.text(n.getAsJsonObject(), "code").equals(Friends.text(f, "code"));
			if (here) continue;
			if (first) y = title(g, "Online in Epic Client", y);
			first = false;
			y = person(g, f, y, 'o');
		}
		return y;
	}

	/** A switch at the right end of the title above y. */
	private void option(Gfx g, String label, final boolean on, int y, final String action) {
		if (!inView(y)) return;
		g.text(label, SPLIT - 42 - g.textWidth(label), y - 11, Theme.MUTED, false);
		toggle(g, SPLIT - 36, y - 13, on ? 1 : 0);
		hitIn(SPLIT - 38, y - 15, SPLIT - 12, y - 1, b -> {
			JsonObject o = new JsonObject();
			o.addProperty("on", !on);
			Friends.send(action, o);
		});
	}

	private boolean inView(int y) { return y - 15 >= viewTop && y <= viewBottom; }

	private int title(Gfx g, String text, int y) {
		g.text(text, X0 + 2, y + 7, 0xFFFFFFFF, false);
		return y + 18;
	}

	private int note(Gfx g, String text, int y) {
		g.text(g.fit(text, SPLIT - 14 - X0), X0 + 4, y + 4, Theme.MUTED, false);
		return y + 18;
	}

	private int small(Gfx g, String label, int right, int y, boolean primary, Runnable run) {
		int w = g.textWidth(label) + 10;
		button(g, label, right - w, y + 6, w, 15, primary);
		hitIn(right - w, y + 6, right, y + 21, b -> run.run());
		return right - w - 3;
	}

	private int person(Gfx g, final JsonObject f, int y, char kind) {
		int next = y + ROW, right = SPLIT - 14;
		if (y > viewBottom || next < viewTop) return next;
		final String to = Friends.text(f, "code"), name = Friends.text(f, "name");
		boolean on = to.equals(friend), hover = inView() && over(X0, y, right, y + ROW - 3);
		g.round(X0, y, right, y + ROW - 3, hover ? Style.cardHover() : Style.card());
		if (on) g.fill(X0, y + 2, X0 + 2, y + ROW - 5, Style.accent());
		if (kind == 'f') hitIn(X0, y, right, y + ROW - 3, b -> {
			if (b == 1) more = to.equals(more) ? null : to;
			else open(to);
		});
		int r = right - 5;
		String about;
		int color = Theme.MUTED;
		if (kind == 'r') {
			about = "Wants to be friends";
			r = small(g, "No", r, y, false, () -> Friends.ask("remove", "to", to));
			r = small(g, "Accept", r, y, true, () -> Friends.ask("accept", "to", to));
		} else if (kind == 's') {
			about = "Request sent";
			r = small(g, "Take back", r, y, false, () -> Friends.ask("remove", "to", to));
		} else if (kind == 'n' || kind == 'o') {
			about = "msa".equals(Friends.text(f, "type")) ? "Online" : "Local account, name not checked";
			r = small(g, "Add", r, y, true, () -> {
				problem = null;
				Friends.ask("add", "who", to);
			});
		} else if (to.equals(more)) {
			about = "";
			final boolean twice = to.equals(sure);
			r = small(g, twice ? "Sure?" : "Remove", r, y, false, () -> {
				if (twice) Friends.ask("remove", "to", to);
				sure = twice ? null : to;
				if (twice) more = null;
			});
			r = small(g, "Block", r, y, false, () -> {
				Friends.ask("block", "to", to);
				more = null;
			});
		} else {
			JsonObject guest = Friends.part(f, "guest"), invite = Friends.part(f, "invite") != null ? Friends.part(f, "invite") : Friends.part(f, "lan");
			String playing = Friends.text(f, "playing");
			final JsonObject server = Friends.part(f, "server");
			about = guest != null ? "connecting".equals(Friends.text(guest, "state")) ? "Joining..." : "In your world" + ping(guest)
				: invite != null ? (Friends.part(f, "invite") != null ? "Invites you, " : "World open, ") + Friends.text(invite, "version") : server != null ? "On " + Friends.text(server, "address") + (Game.I.version().equals(playing) ? "" : ", " + playing) : playing != null ? "Playing " + playing : Friends.yes(f, "online") ? "Online" : "Offline";
			if (guest != null || invite != null || Friends.yes(f, "online")) color = Theme.GREEN;
			if (invite != null && !Friends.yes(s(), "hosting")) r = small(g, "Join", r, y, true, () -> join(to, invite));
			else if (guest != null) r = small(g, "Kick", r, y, false, () -> Friends.ask("kick", "to", to));
			else if (Game.I.inWorld() && Game.I.singleplayer()) r = small(g, Friends.yes(f, "invited") ? "Invited" : "Invite", r, y, !Friends.yes(f, "invited"), () -> problem = Friends.invite(to));
			if (guest == null && invite == null && server != null && !Friends.yes(server, "here")) r = small(g, "Join", r, y, true, () -> visit(server, name));
			int unread = f.get("unread").getAsInt();
			if (unread > 0) {
				String n = String.valueOf(unread);
				int w = g.textWidth(n) + 8;
				g.round(r - w, y + 8, r, y + 20, Style.accent());
				g.text(n, r - w + 4, y + 10, 0xFFFFFFFF, false);
				r -= w + 3;
			}
		}
		g.text(g.fit(name, r - X0 - 12), X0 + 8, y + 5, 0xFFFFFFFF, false);
		g.text(g.fit(about, r - X0 - 12), X0 + 8, y + 15, color, false);
		return next;
	}

	private static JsonObject s() { return Friends.state(); }

	private static String ping(JsonObject o) { return Friends.text(o, "ping") == null ? "" : ", " + Friends.text(o, "ping") + " ms"; }

	private void open(String to) {
		friend = to;
		more = null;
		message = "";
		typing = CHAT;
		Friends.ask("read", "to", to);
	}

	private void join(String to, JsonObject invite) {
		if (!Game.I.version().equals(Friends.text(invite, "version"))) problem = "That world is on Minecraft " + Friends.text(invite, "version") + ". Press Join in Epic Client to start it.";
		else {
			problem = null;
			Friends.ask("join", "to", to);
		}
	}

	/** To the server a friend is on. */
	private void visit(JsonObject server, String name) {
		if (!Game.I.version().equals(Friends.text(server, "version"))) problem = name + " plays on Minecraft " + Friends.text(server, "version") + ". Press Join in Epic Client to start it.";
		else Game.I.joinServer(Friends.text(server, "address"), name);
	}

	private void add() {
		if (wanted.trim().isEmpty()) return;
		problem = null;
		Friends.ask("add", "who", wanted.trim());
		wanted = "";
		typing = NOTHING;
	}

	// ---- the chat ----

	private static List<String> wrap(Gfx g, String text, int w) {
		List<String> out = new ArrayList<String>();
		String line = "";
		for (String word : text.split(" ")) {
			while (g.textWidth(word) > w) { // longer than a line by itself
				if (!line.isEmpty()) out.add(line);
				line = "";
				int n = word.length();
				while (n > 1 && g.textWidth(word.substring(0, n)) > w) n--;
				out.add(word.substring(0, n));
				word = word.substring(n);
			}
			String longer = line.isEmpty() ? word : line + " " + word;
			if (g.textWidth(longer) > w) {
				out.add(line);
				line = word;
			} else line = longer;
		}
		if (!line.isEmpty()) out.add(line);
		return out;
	}

	private void chat(Gfx g, JsonObject s) {
		int x = SPLIT + 9;
		JsonObject f = null;
		for (JsonElement e : Friends.list("friends")) if (Friends.text(e.getAsJsonObject(), "code").equals(friend)) f = e.getAsJsonObject();
		if (f == null) {
			friend = null;
			g.text("Click a friend to chat.", x, TOP + 8, Theme.MUTED, false);
			g.text("Right-click to remove or block.", x, TOP + 20, Theme.MUTED, false);
			return;
		}
		g.text(g.fit(Friends.text(f, "name"), X1 - x), x, 40, 0xFFFFFFFF, false);
		field(g, CHAT, message, "Message", x, H - 46, X1 - x - 40, 16);
		button(g, "Send", X1 - 36, H - 46, 36, 16, true);
		hit(X1 - 36, H - 46, X1, H - 30, b -> say());
		JsonObject c = Friends.part(s, "chat");
		if (c == null || !friend.equals(Friends.text(c, "with"))) return;
		JsonArray m = c.getAsJsonArray("messages");
		g.clip(SPLIT, TOP - 4, W, H - 50);
		int bottom = H - 54;
		for (int i = m.size() - 1; i >= 0 && bottom > TOP; i--) {
			JsonObject o = m.get(i).getAsJsonObject();
			boolean mine = Friends.yes(o, "me");
			List<String> lines = wrap(g, Friends.text(o, "text"), 146);
			int w = 0;
			for (String l : lines) w = Math.max(w, g.textWidth(l));
			int h = lines.size() * 10 + 6, left = mine ? X1 - w - 10 : x, y = bottom - h;
			g.round(left, y, left + w + 10, bottom, mine ? Theme.mix(Style.accent(), 0xFF000000, 0.25f) : Style.card() | 0xFF000000);
			for (int k = 0; k < lines.size(); k++) g.text(lines.get(k), left + 5, y + 4 + k * 10, 0xFFFFFFFF, false);
			bottom = y - 4;
		}
		g.endClip();
		if (m.size() == 0) g.text("Say hi!", x, TOP + 8, Theme.MUTED, false);
	}

	private void say() {
		if (message.trim().isEmpty() || friend == null) return;
		JsonObject o = new JsonObject();
		o.addProperty("to", friend);
		o.addProperty("text", message.trim());
		problem = null;
		Friends.send("chat", o);
		message = "";
	}

	/** What is going on: a problem, the way to a friend's world, or the player's own open world. */
	private void bottom(Gfx g, JsonObject s) {
		final JsonObject join = Friends.part(s, "join"), maker = Friends.part(s, "maker");
		String bad = problem != null ? problem : Friends.problem() != null ? Friends.problem() : Friends.text(s, "problem");
		String text = null;
		int color = Theme.MUTED, right = X1;
		if (join != null) {
			String st = Friends.text(join, "state"), name = Friends.text(join, "name");
			if ("failed".equals(st)) bad = Friends.text(join, "error");
			else {
				text = "ready".equals(st) ? "Connected to " + name + ping(join) : "Connecting to " + name + "...";
				color = Theme.GREEN;
			}
			String label = "failed".equals(st) ? "OK" : "ready".equals(st) ? "Leave" : "Cancel";
			int w = g.textWidth(label) + 12;
			button(g, label, right - w, H - 21, w, 15, false);
			hit(right - w, H - 21, right, H - 6, b -> Friends.ask("leave", null, null));
			right -= w + 6;
		} else if (maker != null && Game.I.inWorld() && Game.I.singleplayer()) {
			final boolean on = Friends.yes(maker, "op");
			toggle(g, right - 20, H - 19, on ? 1 : 0);
			hit(right - 22, H - 22, right + 2, H - 5, b -> {
				JsonObject o = new JsonObject();
				o.addProperty("on", !on);
				Friends.send("operator", o);
			});
			right -= 26;
			text = Friends.text(maker, "name") + ", the maker of Epic Client, gets /op when they join your world";
		} else if (Friends.part(s, "host") != null) {
			text = Friends.yes(Friends.part(s, "host"), "open") ? "Your world is open to your friends." : "Your world is open to the friends you invite.";
			color = Theme.GREEN;
		} else if (Friends.busy()) text = "One moment...";
		if (bad != null) g.text(g.fit(bad, right - X0), X0, H - 17, 0xFFFCA5A5, false);
		else if (text != null) g.text(g.fit(text, right - X0), X0, H - 17, color, false);
	}

	// ---- input ----

	@Override
	public boolean onClick(double x, double y, int button) {
		typing = NOTHING;
		return clickAt(canvasX(x), canvasY(y), button);
	}

	@Override
	public boolean onScroll(double x, double y, double amount) {
		return canvasX(x) < SPLIT && super.onScroll(x, y, amount);
	}

	@Override
	public boolean onKey(Key.Press p) {
		if (typing == NOTHING) {
			if (Friends.key() == null || !Friends.key().matches(p)) return false;
			onClose();
			return true;
		}
		String t = typing == ADD ? wanted : message;
		if (p.code == Key.Press.BACKSPACE && !t.isEmpty()) {
			t = t.substring(0, t.offsetByCodePoints(t.length(), -1));
			if (typing == ADD) wanted = t;
			else message = t;
		} else if (p.code == Key.Press.ENTER) {
			if (typing == ADD) add();
			else say();
		} else if (p.code == Key.Press.ESCAPE) typing = NOTHING;
		return true;
	}

	@Override
	public boolean onType(String text) {
		if (typing == ADD && wanted.length() < 20) wanted += text;
		else if (typing == CHAT && message.length() < 300) message += text;
		return typing != NOTHING;
	}

	@Override
	public void onClose() { Game.I.show(parent); }
}
