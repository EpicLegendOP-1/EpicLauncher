package com.epicstudios.epiclauncher.client;

import com.epicstudios.epiclauncher.client.mods.CapeArt;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Epyc, the currency of Epic Client: the balance, what costs how much, and what the player owns. The server decides all of
 * it (api/launcher/shop.js in the EpicStudios repo). Its last answer is kept in epyc.json, which the launcher writes too,
 * so bought capes also show without internet. Other players only see a cape if the server knows that it was bought.
 */
@SuppressWarnings("deprecation") // the parser call that also exists in the Gson of Minecraft 1.8.9
public final class Epyc {
	/** The same prices as on the server, for when it never answered. */
	private static final Map<String, Integer> PRICES = new HashMap<String, Integer>();
	static {
		for (String id : new String[] {"coderain", "magma", "blackhole", "storm"}) PRICES.put(id, 150);
		for (String id : new String[] {"epicflow", "nebula", "wildfire", "aurora", "ocean", "sakura", "snow", "synthwave"}) PRICES.put(id, 100);
	}
	private static final long AGAIN = 30_000, SURE = 6_000;

	/** The server's last answer, or null. Never changed, only replaced. */
	private static volatile JsonObject state;
	/** What the player should know right now: a problem, or how a task goes on. */
	private static volatile String note;
	private static volatile boolean bad, busy;
	private static volatile CapeArt bought;
	private static long read = -1, asked;
	/** What was clicked once. Buying needs a second click. */
	private static String sure;
	private static long sureAt;

	private Epyc() {}

	private static Path file() { return ClientConfig.beside("epyc.json"); }

	/** Reads the file again if it changed. */
	public static void update() {
		CapeArt c = bought;
		if (c != null) {
			bought = null;
			Modules.CAPES.wear(c);
		}
		Path f = file();
		try {
			long at = Files.isRegularFile(f) ? Files.getLastModifiedTime(f).toMillis() : 0;
			if (at == read) return;
			read = at;
			if (at == 0) return;
			JsonObject o = new JsonParser().parse(new String(Files.readAllBytes(f), StandardCharsets.UTF_8)).getAsJsonObject();
			if (o.has("prices") && o.has("owned")) state = o;
		} catch (IOException | RuntimeException e) {
			Game.I.warn("could not read the purchases", e);
		}
	}

	/** Whether the server or the file has said anything yet. */
	public static boolean known() { return state != null; }

	public static int balance() { return state == null ? 0 : state.get("balance").getAsInt(); }

	/** What this cape costs; 0 for a free one. */
	public static int price(String cape) {
		JsonObject s = state;
		if (s == null) return PRICES.containsKey(cape) ? PRICES.get(cape) : 0;
		JsonElement p = s.getAsJsonObject("prices").get(cape);
		return p == null ? 0 : p.getAsInt();
	}

	public static boolean owns(String cape) {
		if (price(cape) == 0) return true;
		JsonObject s = state;
		if (s != null) for (JsonElement e : s.getAsJsonArray("owned")) if (e.getAsString().equals(cape)) return true;
		return false;
	}

	/** What the Elite rank costs, or 0 when the player has it. */
	public static int elite() {
		JsonObject e = state == null ? null : state.getAsJsonObject("elite");
		return e == null || e.get("owned").getAsBoolean() ? 0 : e.get("price").getAsInt();
	}

	/** What this task ("discord" or "sarhad") still brings, or 0. */
	public static int task(String id) {
		JsonObject all = state == null ? null : state.getAsJsonObject("tasks"), t = all == null ? null : all.getAsJsonObject(id);
		return t == null || t.get("done").getAsBoolean() ? 0 : t.get("epyc").getAsInt();
	}

	/** The daily reward if it is there, or 0. */
	public static int daily() {
		JsonObject d = state == null ? null : state.getAsJsonObject("daily");
		return d == null || !d.get("ready").getAsBoolean() && System.currentTimeMillis() < d.get("next").getAsLong() ? 0 : d.get("epyc").getAsInt();
	}

	public static String note() { return note; }

	public static boolean bad() { return bad; }

	/** The page is open: asks the server now and then, which also shows when a task is done. */
	public static void look() {
		long now = System.currentTimeMillis();
		if (busy || now - asked < AGAIN) return;
		send("state", null, null, null);
	}

	/** True once this was clicked a moment ago, so that nobody buys something by accident. */
	public static boolean sure(String item) { return item.equals(sure) && System.currentTimeMillis() - sureAt < SURE; }

	/** The first click asks, the second one buys. cape: null for the Elite rank. */
	public static void buy(String item, CapeArt cape, int price) {
		if (busy) return;
		if (known() && balance() < price) {
			say("You need " + (price - balance()) + " more Epyc for this.", true);
			return;
		}
		if (!sure(item)) {
			sure = item;
			sureAt = System.currentTimeMillis();
			say("Click again to buy it for " + price + " Epyc.", false);
			return;
		}
		sure = null;
		send("buy", "item", item, cape);
	}

	public static void takeDaily() { if (!busy) send("daily", null, null, null); }

	public static void start(String task) { if (!busy) send("task", "task", task, null); }

	private static void say(String text, boolean problem) {
		note = text;
		bad = problem;
	}

	private static void send(final String op, final String key, final String value, final CapeArt cape) {
		busy = true;
		asked = System.currentTimeMillis();
		Thread t = new Thread(() -> {
			try {
				JsonObject o = new JsonObject();
				o.addProperty("op", op);
				if (key != null) o.addProperty(key, value);
				JsonObject a = Online.send("shop", o, true);
				if (!a.has("prices") || !a.has("owned")) throw new IOException("The shop sent an unexpected reply.");
				state = a;
				boolean launcher = Rewind.I != null && Rewind.I.launcher(); // it has written the file and opened the browser
				if (!launcher) Files.write(file(), a.toString().getBytes(StandardCharsets.UTF_8));
				if (op.equals("task")) {
					String url = a.get("url").getAsString();
					if (!launcher) browse(url);
					say(value.equals("discord") ? "Join " + url.replace("https://", "") + " and type /epyc there with the code " + a.get("code").getAsString()
						: "Press a download button on the page that opened in your browser.", false);
				} else if (op.equals("buy")) {
					if (cape != null) bought = cape;
					say(cape == null ? "You have the Elite rank now!" : "The " + cape.name + " cape is yours, and you wear it now!", false);
				} else if (op.equals("daily")) say("See you tomorrow for the next one!", false);
				else if (bad) say(null, false);
			} catch (IOException | RuntimeException e) {
				say(e instanceof IOException && e.getMessage() != null ? e.getMessage() : "That did not work. Try again.", true);
			} finally {
				busy = false;
			}
		}, "Epyc");
		t.setDaemon(true);
		t.start();
	}

	/** On phones, where the app passes this on to Android like the links in Minecraft itself. */
	private static void browse(String url) throws IOException {
		if (url.startsWith("https://")) Runtime.getRuntime().exec(new String[] {"xdg-open", url});
	}
}
