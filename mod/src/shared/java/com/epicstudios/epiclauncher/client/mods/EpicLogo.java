package com.epicstudios.epiclauncher.client.mods;

import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.Online;
import com.epicstudios.epiclauncher.client.Setting;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * The Epic Client logo next to the names of everyone who plays with Epic Client. While a player is on a server, the
 * game tells Epic Studios their player ID every few minutes, and asks which of the other players there did the same.
 * Some players have a rank from Epic Studios (Media, Elite, Mod, ...), which stands between the logo and the name.
 */
public final class EpicLogo extends Module {
	/** The picture is 32 pixels wide and high and covers 9 x 9 pixels of text, from one above the letters to their feet. */
	public static final int SIZE = 9, ADVANCE = SIZE + 2;
	public static final String PICTURE = "textures/font/logo.png";
	/** Stands for the logo in a text. */
	public static final char SIGN = '\uE0EC';

	/** The server forgets a player after 7 minutes. USERS is short, so that a new cape shows soon; one question covers all of them. */
	private static final long AGAIN = 5 * 60_000, USERS = 20_000, OTHERS = 2 * 60_000, SOON = 30_000, FIRST = 3_000, GAP = 15_000, AFTER_ERROR = 2 * 60_000;
	private static final int MOST = 200;

	private final Setting.Bool heads = bool("heads", "Above players' heads", true);
	private final Setting.Bool list = bool("list", "In the player list", true);
	private final Setting.Bool first = bool("first", "Epic Client players first in the player list", true);

	private final Setting.Bool showRanks = bool("ranks", "Ranks", true);
	private final Setting.Bool chat = bool("chat", "Ranks in the chat", true);
	private final Setting.Bool names = bool("names", "Names in the color of their rank", true);

	/** When to ask about a player of this server (again). Only the game thread uses it. */
	private final Map<UUID, Long> next = new HashMap<UUID, Long>();
	/** Players the server was asked about before. A new one gets a second question soon, in case their game was still joining. */
	private final Set<UUID> asked = new HashSet<UUID>();
	private volatile Set<UUID> users = Collections.emptySet();
	private volatile Map<UUID, Rank> ranks = Collections.emptyMap();
	/** The capes of others, by their names in EpicCapes. */
	private volatile Map<UUID, String> capes = Collections.emptyMap();
	/** The pets that follow others, by their names in PetArt. */
	private volatile Map<UUID, String> pets = Collections.emptyMap();
	/** The own cape and pet, as they were told. */
	private String toldCape;
	private volatile boolean busy;
	private volatile long pause;
	private volatile long told;
	private UUID me;
	private String lastCape;
	/** The next question waits until then. */
	private long gap;
	private int ticks;

	/**
	 * What may stand between the name of a player and their message, without color codes: other ranks in brackets, and then a
	 * sign. "<Name> hi", "Name: hi", "Name [VIP] \u00bb hi" and "[Name -> me] hi" are chat, "Name joined the game" is not.
	 */
	private static final Pattern SAYS = Pattern.compile("\\s*(?:(?:\\[[^\\]]*\\]|\\([^)]*\\)|\\{[^}]*\\})\\s*)*(?:[:>\\]|\u00bb\u203a\u276f\u279c\u2192\u25b6]|-[\\s>])");
	/** The name is near the start of a message. */
	private static final int WORDS = 12;

	/** The colors of a rank in the chat. A message there is made once and then stays, so a glint has to change them later. */
	public interface Colors {
		void set(int letter, int rgb);
	}

	private static final class Moving {
		final Rank rank;
		final String player;
		final Colors colors;

		Moving(Rank rank, String player, Colors colors) {
			this.rank = rank;
			this.player = player;
			this.colors = colors;
		}

		void move() { for (int i = 0, n = rank.letters(player); i < n; i++) colors.set(i, rank.colorAt(i, player)); }
	}

	/** One for each glinting player and rank. The one that nobody wrote with for the longest time stops first. */
	private final Map<String, Moving> moving = new LinkedHashMap<String, Moving>(16, 0.75f, true) {
		@Override protected boolean removeEldestEntry(Map.Entry<String, Moving> e) { return size() > 16; }
	};

	/** A player with a rank who wrote in the chat. */
	public static final class Writer {
		public final Rank rank;
		public final String name;
		/** Where the name starts in the message. */
		public final int at;
		/** Whether the name has the color of the rank. */
		public final boolean colored;

		private Writer(Rank rank, String name, int at, boolean colored) {
			this.rank = rank;
			this.name = name;
			this.at = at;
			this.colored = colored;
		}
	}

	public EpicLogo() { super("logo", "Epic Logo", "Shows the Epic Client logo next to players who use Epic Client. They see it next to your name too.", Category.VISUAL, "box", true); }

	public boolean head(UUID player) { return heads.on() && enabled() && uses(player); }

	public boolean listed(UUID player) { return list.on() && enabled() && uses(player); }

	/** The player list with everyone who uses Epic Client on top, and among them the ranks from the highest on. Each group keeps its order. */
	public <T> List<T> first(List<T> players, Function<T, UUID> id) {
		if (!first.on() || !enabled()) return players;
		final Map<T, Integer> groups = new IdentityHashMap<T, Integer>();
		for (T p : players) groups.put(p, group(id.apply(p), me, users, ranks));
		List<T> sorted = new ArrayList<T>(players);
		Collections.sort(sorted, Comparator.<T>comparingInt(groups::get));
		return sorted;
	}

	/** The same as an order to sort by. It has to be made again for every sorting, as the players change meanwhile. */
	public <T> Comparator<T> first(Comparator<T> order, Function<T, UUID> id) {
		if (!first.on() || !enabled()) return order;
		final Set<UUID> using = users;
		final Map<UUID, Rank> given = ranks;
		final UUID self = me;
		return Comparator.<T>comparingInt(p -> group(id.apply(p), self, using, given)).thenComparing(order);
	}

	/** The place of their rank for players with one, 100 for others who use Epic Client, 101 for the rest. */
	private static int group(UUID player, UUID self, Set<UUID> using, Map<UUID, Rank> given) {
		if (player == null || !player.equals(self) && !using.contains(player)) return 101;
		Rank rank = given.get(player);
		return rank == null ? 100 : Math.min(99, rank.order);
	}

	/** Asks for the own rank again, because it may have changed. */
	public void soon() { told = 0; }

	private boolean uses(UUID player) { return player != null && (player.equals(me) || users.contains(player)); }

	/** The rank to show for a player, or null. */
	public Rank rank(UUID player) { return showRanks.on() ? ranks.get(player) : null; }

	/**
	 * Who wrote this message, if it is a player with a rank, or null. Most servers make the text of their chat themselves and don't
	 * say who wrote it, so the name has to be found in it. Only the first player named in it counts: others can write
	 * "Name: hi" into their own message.
	 */
	public Writer writer(String text) {
		if (!chat.on() || !showRanks.on() || !enabled() || ranks.isEmpty()) return null;
		int[] places = new int[text.length()];
		StringBuilder plain = new StringBuilder(text.length());
		for (int i = 0; i < text.length(); i++) {
			if (text.charAt(i) == '\u00a7') i++;
			else {
				places[plain.length()] = i;
				plain.append(text.charAt(i));
			}
		}
		for (int i = 0, words = 0; i < plain.length() && words < WORDS; i++) {
			if (!letter(plain.charAt(i))) {
				if (plain.charAt(i) == ':' && i + 1 < plain.length() && plain.charAt(i + 1) == ' ') return null; // the message starts here
				continue;
			}
			int from = i;
			while (i < plain.length() && letter(plain.charAt(i))) i++;
			String name = plain.substring(from, i--);
			words++;
			UUID id = name.length() > 16 ? null : Game.I.playerNamed(name);
			if (id == null) continue;
			Rank rank = ranks.get(id);
			if (rank == null || !SAYS.matcher(plain).region(i + 1, plain.length()).lookingAt()) return null;
			int at = places[from];
			return places[i] - at == name.length() - 1 ? new Writer(rank, name, at, names.on()) : null; // no color codes inside the name
		}
		return null;
	}

	/** The colors that move for this player's rank. They are made once, and "make" says how. */
	public Colors moving(Writer w, Supplier<? extends Colors> make) {
		Moving m = moving.computeIfAbsent(w.name + ' ' + w.rank.look(), k -> new Moving(w.rank, w.name, make.get()));
		m.move();
		return m.colors;
	}

	/** Minecraft's color and style codes (\u00a7 and a letter) that are on at this place. */
	public static String codes(String s, int end) {
		String on = "";
		for (int i = 0; i + 1 < end; i++) {
			if (s.charAt(i) != '\u00a7') continue;
			char c = Character.toLowerCase(s.charAt(++i));
			if (c == 'r') on = "";
			else if (c >= 'k' && c <= 'o') on += "\u00a7" + c;
			else on = "\u00a7" + c;
		}
		return on;
	}

	/** Everyone else here who uses Epic Client. Never changed, only replaced. */
	Set<UUID> users() { return users; }

	/** Who else wears which cape. Never changed, only replaced. */
	Map<UUID, String> capes() { return capes; }

	/** Which pet follows whom. Never changed, only replaced. */
	Map<UUID, String> pets() { return pets; }

	/** The name of the cape another player wears, or null. */
	String cape(UUID player) { return capes.get(player); }

	/** Where the player's name is in the text that a server or Minecraft made of it, or -1 to leave its colors alone. */
	public int nameIn(String text, String player) {
		if (!names.on() || player == null || player.isEmpty()) return -1;
		for (int i = text.indexOf(player); i >= 0; i = text.indexOf(player, i + 1)) {
			int end = i + player.length();
			// not in the middle of another word, for example of a clan's name; \u00a7 and one letter is a color
			boolean starts = i == 0 || !letter(text.charAt(i - 1)) || i > 1 && text.charAt(i - 2) == '\u00a7';
			if (starts && (end == text.length() || !letter(text.charAt(end)))) return i;
		}
		return -1;
	}

	private static boolean letter(char c) { return c == '_' || c >= '0' && c <= '9' || c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z'; }

	/** Real players have a random ID, or one made from their name on servers without accounts. The rest are NPCs. */
	private static boolean real(UUID id) { return id.version() == 4 || id.version() == 3; }

	@Override public void onDisable() {
		next.clear();
		asked.clear();
		users = Collections.emptySet();
		ranks = Collections.emptyMap();
		capes = Collections.emptyMap();
		pets = Collections.emptyMap();
		told = 0;
	}

	@Override public void tick() {
		for (Moving m : moving.values()) m.move();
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
		String cape = Modules.CAPES.worn(), pet = Modules.PETS.shown(), look = cape + " " + pet;
		boolean changed = !look.equals(toldCape);
		if (changed) told = 0;
		// a new cape doesn't wait for the gap, only until the player has stopped clicking through them
		boolean hurry = changed && look.equals(lastCape);
		lastCape = look;
		boolean tell = now - told > AGAIN && real(self) && (others || !Game.I.singleplayer());
		if (busy || now < pause || now < gap && !(hurry && tell) || !tell && due.isEmpty()) return;
		for (UUID id : due) next.put(id, now + (asked.add(id) ? SOON : users.contains(id) ? USERS : OTHERS));
		if (tell) {
			told = now;
			toldCape = look;
		}
		gap = now + GAP;
		busy = true;
		ask(tell ? self : null, cape, pet, due);
	}

	/** Drops players who left, so they are asked about again when they come back. */
	private void forget(Collection<UUID> here) {
		Set<UUID> now = here instanceof Set ? (Set<UUID>) here : new HashSet<UUID>(here);
		next.keySet().retainAll(now);
		asked.retainAll(now);
	}

	private void ask(final UUID self, final String cape, final String pet, final List<UUID> ids) {
		JsonObject o = new JsonObject();
		if (self != null) o.addProperty("me", self.toString());
		if (self != null && cape != null) o.addProperty("cape", cape);
		if (self != null && pet != null) o.addProperty("pet", pet);
		JsonArray a = new JsonArray();
		for (UUID id : ids) a.add(new com.google.gson.JsonPrimitive(id.toString()));
		o.add("ask", a);
		Thread t = new Thread(() -> {
			try {
				Set<UUID> now = new HashSet<UUID>(users);
				now.removeAll(ids);
				Map<UUID, Rank> given = new HashMap<UUID, Rank>(ranks);
				given.keySet().removeAll(ids);
				if (self != null) given.remove(self);
				Map<UUID, String> worn = new HashMap<UUID, String>(capes);
				worn.keySet().removeAll(ids);
				Map<UUID, String> with = new HashMap<UUID, String>(pets);
				with.keySet().removeAll(ids);
				// a rank belongs to an install, so the one that says "me" has to show which it is
				JsonObject answer = Online.send("logo", o, self != null);
				for (JsonElement e : answer.getAsJsonArray("users")) now.add(UUID.fromString(e.getAsString()));
				if (answer.has("ranks")) for (Map.Entry<String, JsonElement> e : answer.getAsJsonObject("ranks").entrySet()) given.put(UUID.fromString(e.getKey()), Rank.of(e.getValue().getAsJsonObject()));
				if (answer.has("capes")) for (Map.Entry<String, JsonElement> e : answer.getAsJsonObject("capes").entrySet()) worn.put(UUID.fromString(e.getKey()), e.getValue().getAsString());
				if (answer.has("pets")) for (Map.Entry<String, JsonElement> e : answer.getAsJsonObject("pets").entrySet()) with.put(UUID.fromString(e.getKey()), e.getValue().getAsString());
				if (enabled()) {
					capes = worn;
					pets = with;
					users = now;
					ranks = given;
				}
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
}
