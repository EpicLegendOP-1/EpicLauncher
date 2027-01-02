package com.epicstudios.epiclauncher.client;

import com.epicstudios.epiclauncher.client.mods.CapeArt;
import com.epicstudios.epiclauncher.client.mods.Emote;
import com.epicstudios.epiclauncher.client.mods.Emotes;
import com.epicstudios.epiclauncher.client.mods.EpicCapes;
import com.epicstudios.epiclauncher.client.mods.PetArt;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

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
		for (String id : new String[] {"coderain", "magma", "blackhole", "storm", "dragon", "blade", "creeperboom"}) PRICES.put(id, 150);
		for (String id : new String[] {"epicflow", "nebula", "wildfire", "aurora", "ocean", "sakura", "snow", "synthwave", "koi", "city", "lavalamp", "fireworks", "moonsea",
			"waterfall", "volcano", "jellyfish", "autumn", "ufo", "circuit", "butterfly", "lighthouse", "torii", "meteor", "fireflies", "saturn", "equalizer", "desert", "hourglass", "pearl", "train", "candy", "windmill", "robotcore", "whale", "lantern"}) PRICES.put(id, 100);
		String[] special = {"arcane", "angel", "phoenix", "dragoneye", "rift", "prism", "frostfire", "soul", "plasma", "solar", "crystal", "portal", "spiral", "heart", "toxic"};
		int[] cost = {167, 160, 155, 150, 145, 140, 135, 130, 125, 120, 115, 112, 110, 105, 100};
		for (int i = 0; i < cost.length; i++) PRICES.put(special[i], cost[i]);
	}
	/** Milliseconds until a crate is open, and that its prizes spin after that. */
	public static final int OPEN = 1700, SPIN = 10_000;
	/** So many prizes go past before the right one. */
	public static final int STOP = 52;
	private static final long AGAIN = 30_000, SURE = 6_000;

	/** The server's last answer, or null. Never changed, only replaced. */
	private static volatile JsonObject state;
	/** What the player should know right now: a problem, or how a task goes on. */
	private static volatile String note;
	private static volatile boolean bad, busy;
	private static volatile CapeArt bought;
	private static volatile PetArt boughtPet;
	/** Which prizes the last crates had, and when they started to open (0: put away). */
	private static volatile int[] wonAt = {};
	private static volatile long spinAt;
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
		PetArt pet = boughtPet;
		if (pet != null) {
			boughtPet = null;
			Modules.PETS.take(pet);
		}
		if (spinning()) return; // the launcher has written it already, but the player shouldn't see the prize yet
		Path f = file();
		try {
			long at = Files.isRegularFile(f) ? Files.getLastModifiedTime(f).toMillis() : 0;
			if (at == read) return;
			read = at;
			if (at == 0) return;
			JsonObject o = new JsonParser().parse(new String(Files.readAllBytes(f), StandardCharsets.UTF_8)).getAsJsonObject();
			if (o.has("prices") && o.has("owned")) know(o);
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

	/** What this emote costs, or 0 when the player has it. */
	public static int emote(String id) {
		JsonObject s = state == null ? null : state.getAsJsonObject("emotes");
		if (s == null) {
			for (Emote e : Emotes.ALL) if (e.id.equals(id)) return 200 + 50 * e.rarity; // common 200, rare 250, legendary 300
			return 200;
		}
		for (JsonElement e : s.getAsJsonArray("owned")) if (e.getAsString().equals(id)) return 0;
		JsonElement p = s.getAsJsonObject("prices").get(id);
		return p == null ? 0 : p.getAsInt();
	}

	/** What this pet costs, or 0 when the player has it. */
	public static int pet(PetArt pet) {
		JsonObject s = state == null ? null : state.getAsJsonObject("pets");
		if (s != null) for (JsonElement e : s.getAsJsonArray("owned")) if (e.getAsString().equals(pet.id)) return 0;
		JsonElement p = s == null ? null : s.getAsJsonObject("prices").get(pet.id);
		return p != null ? p.getAsInt() : pet.rarity == 2 ? 400 : pet.rarity == 1 ? 300 : 250; // also when the server doesn't answer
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

	/** Which crates are on the screen. */
	private static volatile String kind = "daily";

	/** The crate of this kind. "daily" and "friday": { left, max, next, prizes: [{ epyc | cape | rank, chance }], again }. "basic", "emote" and "pet": { price, prizes, again }. Null if the server has none. */
	public static JsonObject crate(String kind) { return crate(state, kind); }

	private static JsonObject crate(JsonObject s, String kind) {
		if (s == null || kind.equals("daily")) return s == null ? null : s.getAsJsonObject("crate");
		JsonObject all = s.getAsJsonObject("crates");
		return all == null ? null : all.getAsJsonObject(kind);
	}

	/** Which crates are opening. */
	public static String kind() { return kind; }

	/** How many crates of this kind can be opened now for free. */
	public static int crates(String kind) {
		JsonObject c = crate(kind);
		if (c == null || !c.has("next")) return 0;
		return System.currentTimeMillis() < c.get("next").getAsLong() ? c.get("left").getAsInt() : c.get("max").getAsInt();
	}

	/** Opens this many crates at the same time. */
	public static void openCrates(String which, int n) {
		if (busy) return;
		kind = which;
		send("crate", "n", String.valueOf(n), null);
	}

	/** Pays for a crate and opens it. The page asked before. */
	public static void buyCrate(String which) {
		JsonObject c = crate(which);
		if (busy || c == null) return;
		int price = c.get("price").getAsInt();
		if (balance() < price) say("You need " + (price - balance()) + " more Epyc for this.", true);
		else openCrates(which, 1);
	}

	private static boolean spinning() { return System.currentTimeMillis() - spinAt < OPEN + SPIN; }

	/** Milliseconds since the crates on the screen started to open, or -1 when there are none. */
	public static long opening() {
		long t = System.currentTimeMillis() - spinAt;
		// somebody who closed the menu meanwhile only needs the text below their balance later
		if (t > OPEN + SPIN + 60_000) spinAt = 0;
		return spinAt == 0 || t < 0 ? -1 : t;
	}

	/** How many crates are opening. */
	public static int reels() { return wonAt.length; }

	/** How many prizes have gone past the middle, slower and slower until it is STOP. */
	public static double passed() {
		double left = 1 - Math.max(0, Math.min(1, (System.currentTimeMillis() - spinAt - OPEN) / (double) SPIN));
		return STOP * (1 - left * left * left);
	}

	/** Which prize lies at this place of the row. The one at STOP is what the server said, the others follow the chances. */
	public static int prize(int reel, int place, JsonArray prizes) {
		if (place == STOP) return wonAt[reel];
		double r = new Random(spinAt * 31 + reel * 7919L + place * 104729L).nextDouble() * 100;
		for (int i = 0; i < prizes.size(); i++) if ((r -= prizes.get(i).getAsJsonObject().get("chance").getAsDouble()) < 0) return i;
		return 0;
	}

	/** Goes straight to the end, or puts the opened crates away. */
	public static void skip() { spinAt = spinning() ? System.currentTimeMillis() - OPEN - SPIN : 0; }

	private static String emoteName(String id) {
		Emote e = Emotes.find(id);
		return e == null ? id : e.name;
	}

	private static String petName(String id) {
		PetArt p = PetArt.find(id);
		return p == null ? id : p.name;
	}

	private static String rankName(String id) { return id.equals("epyc") ? "Epyc" : id.equals("elite") ? "Elite" : id; }

	/** Opens the crates on the screen and waits until they stop. Returns what to tell the player. */
	private static String reveal(JsonArray all, JsonObject crate) {
		int[] at = new int[all.size()];
		StringBuilder text = new StringBuilder("You won ");
		for (int n = 0; n < at.length; n++) {
			JsonObject won = all.get(n).getAsJsonObject();
			String key = won.has("rank") ? "rank" : won.has("cape") ? "cape" : won.has("emote") ? "emote" : won.has("pet") ? "pet" : won.has("double") ? "double" : won.has("nothing") ? "nothing" : "epyc", what = won.get(key).getAsString();
			JsonArray prizes = crate.getAsJsonArray("prizes");
			for (int i = 0; i < prizes.size(); i++) {
				JsonObject p = prizes.get(i).getAsJsonObject();
				if (p.has(key) && p.get(key).getAsString().equals(what)) at[n] = i;
			}
			if (n > 0) text.append(n == at.length - 1 ? " and " : ", ");
			if (won.has("again")) text.append(won.get("epyc").getAsInt()).append(" Epyc (you had the ").append(key.equals("double") ? "daily x2" : key).append(")");
			else if (key.equals("double")) text.append("twice the daily Epyc, every day from now on");
			else if (key.equals("nothing")) text.append("nothing this time");
			else if (key.equals("rank")) text.append("the ").append(rankName(what)).append(" rank");
			else if (key.equals("emote")) text.append("the ").append(emoteName(what)).append(" emote");
			else if (key.equals("pet")) text.append("the ").append(petName(what)).append(" pet");
			else if (key.equals("cape")) text.append("the ").append(EpicCapes.name(what)).append(" cape (").append(EpicCapes.rarity(what)).append(")");
			else text.append(what).append(" Epyc");
		}
		wonAt = at;
		spinAt = System.currentTimeMillis();
		try {
			while (spinning()) Thread.sleep(50);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		return text.append("!").toString();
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

	/** The first click asks, the second one buys. cape: null for an emote or a pet. */
	public static void buy(String item, CapeArt cape, int price) {
		if (busy) return;
		if (confirmed(item, price, "buy it")) send("buy", "item", item, cape);
	}

	private static boolean confirmed(String item, int price, String what) {
		if (known() && balance() < price) {
			say("You need " + (price - balance()) + " more Epyc for this.", true);
			return false;
		}
		if (!sure(item)) {
			sure = item;
			sureAt = System.currentTimeMillis();
			say("Click again to " + what + " for " + price + " Epyc.", false);
			return false;
		}
		sure = null;
		return true;
	}

	public static void takeDaily() { if (!busy) send("daily", null, null, null); }

	public static void start(String task) { if (!busy) send("task", "task", task, null); }

	/** Opens the Discord server, where a ticket asks for the Media rank. */
	public static void media() { if (!busy) send("media", null, null, null); }

	private static void know(JsonObject now) {
		JsonObject before = state;
		state = now;
		if (before != null && now.has("ranks") && !now.get("ranks").equals(before.get("ranks"))) Modules.LOGO.soon();
	}

	/** The ranks the player can pick from for others to see: { shown, mine: [{ id, name, color, glint }] }, or null. */
	public static JsonObject ranks() { return state == null ? null : state.getAsJsonObject("ranks"); }

	public static void show(String rank) { if (!busy) send("show", "rank", rank, null); }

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
				if (op.equals("crate")) o.addProperty("kind", kind);
				JsonObject a = Online.send("shop", o, true);
				if (!a.has("prices") || !a.has("owned")) throw new IOException("The shop sent an unexpected reply.");
				JsonElement won = a.remove("won");
				String prize = op.equals("crate") && won != null ? reveal(won.getAsJsonArray(), crate(a, kind)) : null;
				know(a);
				boolean launcher = Rewind.I != null && Rewind.I.launcher(); // it has written the file and opened the browser
				if (!launcher) Files.write(file(), a.toString().getBytes(StandardCharsets.UTF_8));
				if (op.equals("media")) {
					String url = a.get("url").getAsString();
					if (!launcher) browse(url);
					say("Join " + url.replace("https://", "") + " and open a ticket with the link to your video.", false);
				} else if (op.equals("task")) {
					String url = a.get("url").getAsString();
					if (!launcher) browse(url);
					say(value.equals("discord") ? "Join " + url.replace("https://", "") + " and type /epyc there with the code " + a.get("code").getAsString()
						: "Press a download button on the page that opened in your browser.", false);
				} else if (op.equals("buy")) {
					if (cape != null) bought = cape;
					PetArt pet = value.startsWith("pet:") ? PetArt.find(value.substring(4)) : null;
					if (pet != null) boughtPet = pet;
					say(pet != null ? pet.name + " is yours, and follows you now!" : cape == null ? "The emote is yours!" : "The " + cape.name + " cape is yours, and you wear it now!", false);
				} else if (prize != null) say(prize, false);
				else if (op.equals("show")) say("Others see your new rank in about 20 seconds.", false);
				else if (op.equals("daily")) say("See you tomorrow for the next one!", false);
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
