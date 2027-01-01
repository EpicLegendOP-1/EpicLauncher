package com.epicstudios.epiclauncher.client;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.Theme;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Announcements and private messages from the maker of Epic Client. While the player is on a server, the game asks Epic
 * Studios twice a minute whether there is something new, and shows it at the top of the screen and in the chat. Players
 * answer with "/admin their text", which goes to Epic Studios and never to the Minecraft server. Epic Studios can also
 * make the game leave its server; the player then reads who did that, and can join again.
 */
public final class AdminMessages {
	private static final String MAKER = "EpicLegendOP", TAG = "\u00a7d[Epic Client]\u00a7r ";
	private static final long IDLE = 30_000, TALKING = 10_000, TALK_MS = 5 * 60_000, AFTER_ERROR = 2 * 60_000, SLIDE = 250;

	private static final class Message {
		String id, text;
		boolean announcement;
		long at;
	}

	/** When the newest announcement that this player has seen was made. Saved, so a restart doesn't repeat it. */
	static long lastNews;

	private static final Queue<Message> fresh = new ConcurrentLinkedQueue<Message>();
	/** Lines for the chat, from the other threads. */
	private static final Queue<String> lines = new ConcurrentLinkedQueue<String>();
	/** Everything that is waiting on the screen or was shown. Only one request runs at a time, and only it uses this. */
	private static final Set<String> known = new HashSet<String>();
	private static final Set<String> saw = new HashSet<String>();
	private static volatile String ack;
	/** What to tell the player when the game leaves the server now, or null. */
	private static volatile String kick;
	private static volatile boolean busy;
	private static volatile long next, talkUntil;

	private static Message current;
	private static long shownAt;

	private AdminMessages() {}

	/** 20 times a second, also in menus. */
	static void tick() {
		if (Rewind.playing() || !Game.I.inWorld()) {
			current = null;
			kick = null;
			return;
		}
		for (String line = lines.poll(); line != null; line = lines.poll()) Game.I.tell(line);
		if (Game.I.singleplayer()) {
			current = null;
			kick = null;
			return;
		}
		if (kick != null) {
			String why = kick;
			kick = null;
			Game.I.leave("\u00a7dEpic Client\u00a7r\n\n" + MAKER + ", the maker of Epic Client, kicked you."
				+ (why.isEmpty() ? "" : "\nReason: " + why) + "\n\n\u00a77This was not the server. You can join again.");
			return;
		}
		long now = System.currentTimeMillis();
		if (!busy && now >= next) {
			busy = true;
			start(AdminMessages::ask);
		}
		if (current != null && now - shownAt > time(current)) current = null;
		if (current == null && !fresh.isEmpty() && !Game.I.hudHidden()) show(fresh.poll(), now);
	}

	private static long time(Message m) { return Math.min(20_000, 6_000 + m.text.length() * 60L); }

	private static void show(Message m, long now) {
		current = m;
		shownAt = now;
		Game.I.sound("alert");
		if (m.announcement) {
			Game.I.tell(TAG + "\u00a7lAnnouncement:\u00a7r " + m.text);
			lastNews = Math.max(lastNews, m.at);
			ClientConfig.changed();
			synchronized (saw) { saw.add(m.id); }
		} else {
			Game.I.tell(TAG + MAKER + " to you: " + m.text);
			ack = m.id;
			talkUntil = now + TALK_MS;
		}
		next = Math.min(next, now + 1_500); // tells Epic Studios that it was seen
	}

	// ---- Epic Studios

	private static void start(Runnable r) {
		Thread t = new Thread(r, "Epic Client messages");
		t.setDaemon(true);
		t.start();
	}

	private static void ask() {
		long wait = AFTER_ERROR;
		try {
			JsonObject o = new JsonObject();
			o.addProperty("kick", true); // this version can leave a server on request
			if (ack != null) o.addProperty("ack", ack);
			List<String> told;
			synchronized (saw) { told = new ArrayList<String>(saw); }
			if (!told.isEmpty()) {
				JsonArray a = new JsonArray();
				for (String id : told) a.add(new JsonPrimitive(id));
				o.add("saw", a);
			}
			JsonObject answer = Online.send("messages", o, true);
			synchronized (saw) { saw.removeAll(told); }
			if (answer.has("kick")) kick = answer.getAsJsonObject("kick").get("text").getAsString();
			take(answer, "announcements", true);
			take(answer, "messages", false);
			wait = System.currentTimeMillis() < talkUntil ? TALKING : IDLE;
		} catch (IOException | RuntimeException e) {
			// no internet, or the notice isn't accepted yet: no reason to bother the player
		} finally {
			next = System.currentTimeMillis() + wait;
			busy = false;
		}
	}

	private static void take(JsonObject answer, String name, boolean announcement) {
		for (JsonElement e : answer.getAsJsonArray(name)) {
			JsonObject o = e.getAsJsonObject();
			Message m = new Message();
			m.id = o.get("id").getAsString();
			m.at = o.get("at").getAsLong();
			m.text = o.get("text").getAsString();
			m.announcement = announcement;
			if (announcement && m.at <= lastNews || !known.add(m.id)) continue;
			fresh.add(m);
		}
	}

	/**
	 * What the player is about to send, with or without the slash. True when it was for the maker of Epic Client, and
	 * must not go to the server, or a click on the words behind a screenshot. "/admin" alone is left to servers that have such a command.
	 */
	public static boolean command(String text) {
		if (Modules.SCREENSHOTS.command(text)) return true;
		String s = text.startsWith("/") ? text.substring(1) : text;
		if (s.length() < 7 || !s.substring(0, 6).equalsIgnoreCase("admin ")) return false;
		String message = s.substring(6).trim();
		if (message.isEmpty()) return false;
		start(() -> {
			JsonObject o = new JsonObject();
			o.addProperty("text", message);
			try {
				Online.send("messages", o, true);
				lines.add(TAG + "You to " + MAKER + ": " + message);
				talkUntil = System.currentTimeMillis() + TALK_MS;
				next = Math.min(next, System.currentTimeMillis() + TALKING);
			} catch (IOException | RuntimeException e) {
				lines.add(TAG + "\u00a7cYour message was not sent.\u00a7r " + (e instanceof IOException && e.getMessage() != null ? e.getMessage() : "Try again later."));
			}
		});
		return true;
	}

	// ---- the screen

	static void draw(Gfx g) {
		Message m = current;
		if (m == null) return;
		long age = System.currentTimeMillis() - shownAt, left = time(m) - age;
		if (left <= 0) return;
		String title = m.announcement ? "Epic Client announcement" : "Message from " + MAKER;
		String hint = m.announcement ? null : "Answer in the chat: /admin your message";
		int most = Math.min(300, g.width() - 24) - 20;
		List<String> text = wrap(g, m.text, most);
		int w = Math.max(g.textWidth(title), hint == null ? 0 : g.textWidth(hint));
		for (String line : text) w = Math.max(w, g.textWidth(line));
		w = Math.min(w, most) + 20;
		int h = 24 + text.size() * 10 + (hint == null ? 0 : 13);
		float t = Style.ANIMATIONS.on() ? Math.min(1, Math.min(age, left) / (float) SLIDE) : 1;
		int x = (g.width() - w) / 2, y = Math.round(34 - (1 - t) * (1 - t) * (34 + h)); // below a boss bar
		g.layer();
		g.round(x, y, x + w, y + h, 0xF0101218);
		g.fill(x + 2, y, x + w - 2, y + 2, Style.accent());
		g.text(g.fit(title, most), x + 10, y + 8, Style.accent(), false);
		int ty = y + 20;
		for (String line : text) {
			g.text(line, x + 10, ty, 0xFFFFFFFF, false);
			ty += 10;
		}
		if (hint != null) g.text(g.fit(hint, most), x + 10, ty + 3, Theme.TEXT, false);
	}

	private static List<String> wrap(Gfx g, String s, int most) {
		List<String> out = new ArrayList<String>();
		String line = "";
		for (String word : s.split(" +")) {
			String longer = line.isEmpty() ? word : line + " " + word;
			if (g.textWidth(longer) <= most) {
				line = longer;
				continue;
			}
			if (!line.isEmpty()) out.add(line);
			while (g.textWidth(word) > most) { // a long address, for example
				int n = word.length() - 1;
				while (n > 1 && g.textWidth(word.substring(0, n)) > most) n--;
				out.add(word.substring(0, n));
				word = word.substring(n);
			}
			line = word;
		}
		if (!line.isEmpty()) out.add(line);
		return out;
	}
}
