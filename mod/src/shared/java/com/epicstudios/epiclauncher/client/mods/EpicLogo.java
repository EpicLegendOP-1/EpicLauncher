package com.epicstudios.epiclauncher.client.mods;

import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Setting;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The Epic Client logo next to the names of everyone who plays with Epic Client. While a player is on a server, the
 * game tells Epic Studios their player ID every few minutes, and asks which of the other players there did the same.
 * On a PC the launcher passes this on (src/main/logo.js); the phone app has no launcher running, so the game asks itself.
 */
public final class EpicLogo extends Module {
	/** The picture is 32 pixels wide and high and covers 9 x 9 pixels of text, from one above the letters to their feet. */
	public static final int SIZE = 9, ADVANCE = SIZE + 2;
	public static final String PICTURE = "textures/font/logo.png";
	/** Stands for the logo in a text. */
	public static final char SIGN = '\uE0EC';

	private static final String SERVER = "https://epicstudios.vercel.app/api/launcher/logo";
	/** The server forgets a player after 7 minutes. */
	private static final long AGAIN = 5 * 60_000, SOON = 30_000, FIRST = 3_000, GAP = 15_000, AFTER_ERROR = 2 * 60_000;
	private static final int MOST = 200;

	private final Setting.Bool heads = bool("heads", "Above players' heads", true);
	private final Setting.Bool list = bool("list", "In the player list", true);

	/** When to ask about a player of this server (again). Only the game thread uses it. */
	private final Map<UUID, Long> next = new HashMap<UUID, Long>();
	/** Players the server was asked about before. A new one gets a second question soon, in case their game was still joining. */
	private final Set<UUID> asked = new HashSet<UUID>();
	private volatile Set<UUID> users = Collections.emptySet();
	private volatile boolean busy;
	private volatile long pause;
	private volatile long told;
	private UUID me;
	private int ticks;

	public EpicLogo() { super("logo", "Epic Logo", "Shows the Epic Client logo next to players who use Epic Client. They see it next to your name too.", Category.VISUAL, "box", true); }

	public boolean head(UUID player) { return heads.on() && enabled() && uses(player); }

	public boolean listed(UUID player) { return list.on() && enabled() && uses(player); }

	private boolean uses(UUID player) { return player != null && (player.equals(me) || users.contains(player)); }

	/** Real players have a random ID, or one made from their name on servers without accounts. The rest are NPCs. */
	private static boolean real(UUID id) { return id.version() == 4 || id.version() == 3; }

	@Override public void onDisable() {
		next.clear();
		asked.clear();
		users = Collections.emptySet();
		told = 0;
	}

	@Override public void tick() {
		if (++ticks % 20 != 0) return;
		long now = System.currentTimeMillis();
		UUID self = Game.I.playerId();
		if (self == null) return;
		if (!self.equals(me)) {
			me = self;
			told = 0;
		}
		Collection<UUID> here = Game.I.playerIds();
		forget(here);
		boolean others = false;
		List<UUID> due = new ArrayList<UUID>();
		for (UUID id : here) {
			if (id == null || id.equals(self) || !real(id)) continue;
			others = true;
			Long at = next.get(id);
			if (at == null) next.put(id, now + FIRST);
			else if (at <= now && due.size() < MOST) due.add(id);
		}
		boolean tell = now - told > AGAIN && real(self) && (others || !Game.I.singleplayer());
		if (busy || now < pause || !tell && due.isEmpty()) return;
		for (UUID id : due) next.put(id, now + (asked.add(id) ? SOON : AGAIN));
		if (tell) told = now;
		pause = now + GAP;
		busy = true;
		ask(tell ? self : null, due);
	}

	/** Drops players who left, so they are asked about again when they come back. */
	private void forget(Collection<UUID> here) {
		Set<UUID> now = here instanceof Set ? (Set<UUID>) here : new HashSet<UUID>(here);
		next.keySet().retainAll(now);
		asked.retainAll(now);
	}

	private void ask(final UUID self, final List<UUID> ids) {
		JsonObject o = new JsonObject();
		if (self != null) o.addProperty("me", self.toString());
		JsonArray a = new JsonArray();
		for (UUID id : ids) a.add(new com.google.gson.JsonPrimitive(id.toString()));
		o.add("ask", a);
		final byte[] body = o.toString().getBytes(StandardCharsets.UTF_8);
		Thread t = new Thread(() -> {
			try {
				Set<UUID> now = new HashSet<UUID>(users);
				now.removeAll(ids);
				for (JsonElement e : send(body).getAsJsonArray("users")) now.add(UUID.fromString(e.getAsString()));
				if (enabled()) users = now;
			} catch (IOException | RuntimeException e) {
				told = 0;
				pause = System.currentTimeMillis() + AFTER_ERROR; // no logo is no reason to bother the player
			} finally {
				busy = false;
			}
		}, "Epic Logo");
		t.setDaemon(true);
		t.start();
	}

	private static JsonObject send(byte[] body) throws IOException {
		if (Rewind.I != null && Rewind.I.launcher()) return Rewind.I.send("/logo", body, "application/json");
		// the phone app sets this once the player has accepted its privacy notice
		if (!"1".equals(System.getenv("EPIC_NOTICE"))) throw new IOException("not allowed yet");
		HttpURLConnection c = (HttpURLConnection) new URL(SERVER).openConnection();
		c.setRequestMethod("POST");
		c.setConnectTimeout(10_000);
		c.setReadTimeout(10_000);
		c.setRequestProperty("Content-Type", "application/json");
		c.setDoOutput(true);
		try (OutputStream out = c.getOutputStream()) { out.write(body); }
		ByteArrayOutputStream all = new ByteArrayOutputStream();
		try (InputStream in = c.getInputStream()) {
			byte[] part = new byte[4096];
			for (int n; (n = in.read(part)) > 0; ) all.write(part, 0, n);
		}
		return parse(new String(all.toByteArray(), StandardCharsets.UTF_8));
	}

	@SuppressWarnings("deprecation") // the call that also exists in the Gson of Minecraft 1.8.9
	private static JsonObject parse(String s) { return new JsonParser().parse(s).getAsJsonObject(); }
}
