package com.epicstudios.epiclauncher.client.mods;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.Theme;
import com.epicstudios.epiclauncher.client.ClientConfig;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Key;
import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.Setting;
import com.epicstudios.epiclauncher.client.Stats;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.epicstudios.epiclauncher.client.Waypoints;
import java.util.List;
import java.util.Locale;

/** The visual, utility and performance mods added in the second big update. */
public final class MoreMods {
	private MoreMods() {}

	/** Holds one of Minecraft's own options at a value while it is on, and puts the old value back after. */
	public static class OptionMod extends Module {
		private final String option;
		private final int value;
		private final Setting.Hidden before;
		private boolean applied;

		public OptionMod(String id, String name, String text, Category c, String icon, String option, int value, int normal) {
			super(id, name, text, c, icon, false);
			this.option = option;
			this.value = value;
			this.before = hidden("before", normal);
		}

		private void apply() {
			applied = true;
			int now = Game.I.option(option);
			if (now == value) return;
			before.set(now);
			Game.I.option(option, value);
			ClientConfig.changed();
		}

		@Override public void onEnable() { apply(); }

		@Override public void tick() {
			if (!applied) apply();
		}

		@Override public void onDisable() {
			applied = false;
			Game.I.option(option, before.get());
			Game.I.saveOptions();
		}
	}

	// ---- visual ----

	public static final class ColorFilter extends Module {
		private final Setting.Choice look = choice("look", "Look", 0, "Night light", "Cool", "Pink", "Dim", "Custom");
		private final Setting.Num strength = num("strength", "Strength", 30, 5, 80, 5, "%");
		private final Setting.Color custom = color("custom", "Custom color", 0xFF8B5CF6);
		private static final int[] LOOKS = {0xFF8A1E, 0x2F7BFF, 0xFF4FA3, 0x000000};

		public ColorFilter() {
			super("filter", "Color Filter", "Tints the game, for example warm colors for late evenings.", Category.VISUAL, "blend", false);
			custom.when(() -> look.is(4));
		}

		@Override public boolean hasOverlay() { return true; }

		@Override public void overlay(Gfx g) {
			g.fill(0, 0, g.width(), g.height(), Theme.alpha(look.is(4) ? custom.get() : LOOKS[look.get()], strength.i() * (look.is(3) ? 200 : 110) / 100));
		}
	}

	public static final class LowHealth extends Module {
		private final Setting.Num below = num("below", "Warn below", 6, 1, 19, 1, " HP");
		private final Setting.Bool sound = bool("sound", "Sound", true);
		private boolean low;

		public LowHealth() { super("lowhealth", "Low Health Warning", "The edges of the screen turn red when your health is low.", Category.VISUAL, "heart-pulse", false); }

		@Override public void tick() {
			boolean now = Game.I.health() > 0 && Game.I.health() < below.get();
			if (now && !low && sound.on()) Game.I.sound("alert");
			low = now;
		}

		@Override public boolean hasOverlay() { return low; }

		@Override public void overlay(Gfx g) {
			int w = g.width(), h = g.height(), a = 90 + (int) (50 * Math.sin(System.currentTimeMillis() / 180.0));
			int red = Theme.alpha(Theme.RED, a), none = Theme.alpha(Theme.RED, 0);
			g.gradient(0, 0, w, h / 5, red, none);
			g.gradient(0, h - h / 5, w, h, none, red);
			for (int i = 0; i < 10; i++) {
				int c = Theme.alpha(Theme.RED, a * (10 - i) / 12);
				g.fill(i * 3, 0, i * 3 + 3, h, c);
				g.fill(w - i * 3 - 3, 0, w - i * 3, h, c);
			}
		}
	}

	public static final class HitMarker extends Module {
		private final Setting.Color colour = color("color", "Color", 0xFFFFFFFF);
		private final Setting.Num size = num("size", "Size", 5, 3, 12, 1, "");

		public HitMarker() { super("hitmarker", "Hit Marker", "A small cross flashes around your crosshair when a hit lands.", Category.VISUAL, "x", false); }

		@Override public boolean hasOverlay() { return System.currentTimeMillis() - Stats.lastHitMs < 300; }

		@Override public void overlay(Gfx g) {
			float t = (System.currentTimeMillis() - Stats.lastHitMs) / 300f;
			int c = Theme.alpha(colour.get(), Math.max(0, Math.round((colour.get() >>> 24) * (1 - t)))), n = size.i();
			g.push(g.width() / 2f, g.height() / 2f, 0.5f);
			for (int i = 5; i < 5 + n * 2; i++) {
				g.fill(i, i, i + 2, i + 2, c);
				g.fill(-i - 2, i, -i, i + 2, c);
				g.fill(i, -i - 2, i + 2, -i, c);
				g.fill(-i - 2, -i - 2, -i, -i, c);
			}
			g.pop();
		}
	}

	public static final class HitSound extends Module {
		private long last = Stats.lastHitMs;

		public HitSound() { super("hitsound", "Hit Sound", "Plays a sound when your hit lands.", Category.UTILITY, "volume-2", false); }

		@Override public void tick() {
			if (Stats.lastHitMs == last) return;
			last = Stats.lastHitMs;
			Game.I.sound("hit");
		}
	}

	public static final class Cinematic extends Module {
		private final Key key = key("cinematic", "Smooth camera on / off", Game.NONE);
		private boolean on;

		public Cinematic() { super("cinematic", "Cinematic Camera", "Smooth camera movement for videos. Use a key, or it stays on.", Category.VISUAL, "clapperboard", false); }

		@Override public void onEnable() { Game.I.smoothCamera(on = key.unset()); }

		@Override public void onDisable() { Game.I.smoothCamera(on = false); }

		@Override public void tick() {
			while (key.clicked()) Game.I.smoothCamera(on = !on);
		}
	}

	public static final class ChunkBorders extends Module {
		public ChunkBorders() { super("chunkborders", "Chunk Borders", "Shows the edges of chunks, like F3 + G.", Category.VISUAL, "grid-2x2", false); }

		@Override public void onEnable() { Game.I.chunkBorders(true); }

		@Override public void onDisable() { Game.I.chunkBorders(false); }
	}

	public static final class QuickView extends Module {
		private final Key behind = key("viewback", "Hold to see yourself from behind", Game.NONE);
		private final Key front = key("viewfront", "Hold to see your face", Game.NONE);
		private int before = -1;

		public QuickView() { super("quickview", "Quick View", "Hold a key for third person, let go to come back. No more pressing F5 twice.", Category.VISUAL, "switch-camera", false); }

		@Override public void tick() {
			int want = front.down() ? 2 : behind.down() ? 1 : -1;
			if (want >= 0) {
				if (before < 0) before = Game.I.perspective();
				Game.I.perspective(want);
			} else onDisable();
		}

		@Override public void onDisable() {
			if (before >= 0) Game.I.perspective(before);
			before = -1;
		}
	}

	public static final class AutoHide extends Module {
		private final Setting.Num after = num("after", "Hide after standing still for", 10, 2, 120, 1, "s");

		public AutoHide() { super("autohide", "Auto-Hide HUD", "Hides your HUD boxes while you stand still, for a clean view.", Category.VISUAL, "eye-off", false); }

		public boolean hidden() { return enabled() && System.currentTimeMillis() - Stats.lastInputMs > after.i() * 1000L; }
	}

	public static final class NoToasts extends Module {
		public NoToasts() { super("toasts", "No Pop-ups", "Hides the recipe and advancement pop-ups in the corner.", Category.VISUAL, "bell-off", false); }

		@Override public void tick() { Game.I.clearToasts(); }
	}

	private static void label(Gfx g, Game.Spot s) {
		float[] at = Game.I.project(s.x, s.y, s.z, g.width(), g.height());
		if (at == null) return;
		g.push(at[0], at[1], 0.75f);
		int tw = g.textWidth(s.text);
		g.round(-tw / 2 - 4, -7, tw / 2 + 4, 6, 0x90000000);
		g.text(s.text, -tw / 2, -4, s.color, true);
		g.pop();
	}

	public static final class TntTimer extends Module {
		public TntTimer() { super("tnt", "TNT Timer", "Shows the seconds until lit TNT explodes.", Category.VISUAL, "bomb", false); }

		@Override public boolean hasOverlay() { return true; }

		@Override public void overlay(Gfx g) {
			for (Game.Spot s : Game.I.tnt()) label(g, s);
		}
	}

	public static final class ItemLabels extends Module {
		private final Setting.Num within = num("within", "Within", 8, 2, 24, 1, " blocks");
		private List<Game.Spot> spots;
		private int wait;

		public ItemLabels() { super("itemlabels", "Item Labels", "Names the items lying on the ground near you.", Category.VISUAL, "tags", false); }

		@Override public void tick() {
			if (--wait > 0) return;
			wait = 3;
			spots = Game.I.droppedItems(within.get());
		}

		@Override public boolean hasOverlay() { return spots != null && !spots.isEmpty(); }

		@Override public void overlay(Gfx g) {
			for (Game.Spot s : spots) label(g, s);
		}
	}

	// ---- utility ----

	public static final class DeathPoint extends Module {
		private final Setting.Bool tell = bool("tell", "Write the place in chat (only you see it)", true);

		public DeathPoint() { super("deathpoint", "Death Waypoint", "Marks the place where you died, so you find your items again.", Category.UTILITY, "map-pin-x", true); }

		public void died() {
			if (!enabled()) return;
			String world = Game.I.world();
			for (Waypoints.Point w : new java.util.ArrayList<Waypoints.Point>(Waypoints.ALL)) if (w.world.equals(world) && w.name.equals("Last death")) Waypoints.ALL.remove(w);
			Waypoints.Point p = VisualMods.WaypointsMod.addHere();
			p.name = "Last death";
			p.color = Theme.RED;
			if (tell.on() && !Modules.STREAMER.enabled()) Game.I.tell("You died at " + place() + ".");
		}
	}

	private static String place() {
		return HudMods.floor(Game.I.x()) + " " + HudMods.floor(Game.I.y()) + " " + HudMods.floor(Game.I.z());
	}

	public static final class CopyCoords extends Module {
		private final Key copy = key("copycoords", "Copy my coordinates", Game.NONE);

		public CopyCoords() { super("copycoords", "Copy Coordinates", "Press a key to copy where you are, ready to paste to a friend.", Category.UTILITY, "clipboard-copy", false); }

		@Override public void tick() {
			while (copy.clicked()) {
				Game.I.copy(place());
				Game.I.actionBar("Coordinates copied");
			}
		}
	}

	public static final class AutoGG extends Module {
		private static final String[] ENDS = {"1st killer", "winner:", "winners:", "winner -", "winning team", "won the game", "won the match", "game over!", "match over", "has won!", "victory!", "top winstreak"};
		private final Setting.Text message = text("message", "Message", "gg");
		private final Setting.Num delay = num("delay", "Wait", 1, 0, 5, 0.5, "s");
		private long sendAt, sent;

		public AutoGG() { super("autogg", "Auto GG", "Says gg when a match ends.", Category.UTILITY, "trophy", false); }

		public void chat(String s) {
			long now = System.currentTimeMillis();
			if (!enabled() || sendAt != 0 || now - sent < 15000 || Game.I.singleplayer() || s.trim().startsWith("<")) return;
			String l = s.toLowerCase(Locale.ROOT);
			for (String e : ENDS) if (l.contains(e)) sendAt = now + (long) (delay.get() * 1000);
		}

		@Override public void tick() {
			if (sendAt == 0 || System.currentTimeMillis() < sendAt) return;
			sendAt = 0;
			sent = System.currentTimeMillis();
			if (!message.get().trim().isEmpty()) Game.I.say(message.get().trim());
		}
	}

	public static final class Macros extends Module {
		private final Key[] keys4 = new Key[5];
		private final Setting.Text[] texts = new Setting.Text[5];

		public Macros() {
			super("macros", "Auto Text", "Send a message or a command with one key.", Category.UTILITY, "message-square-code", false);
			String[] first = {"/spawn", "/home", "Hello!", "Thanks!", "Good luck!"};
			for (int i = 0; i < 5; i++) {
				keys4[i] = key("macro" + (i + 1), "Key for text " + (i + 1), Game.NONE);
				texts[i] = text("text" + (i + 1), "Text " + (i + 1), first[i]);
			}
		}

		@Override public void tick() {
			for (int i = 0; i < 5; i++) {
				boolean go = false;
				while (keys4[i].clicked()) go = true;
				if (go && !texts[i].get().trim().isEmpty()) Game.I.say(texts[i].get().trim());
			}
		}
	}

	public static final class ChatPing extends Module {
		private final Setting.Text words = text("words", "Other words, with commas", "");

		public ChatPing() { super("chatping", "Chat Ping", "Plays a sound when someone writes your name.", Category.UTILITY, "at-sign", false); }

		public void chat(String s) {
			if (!enabled()) return;
			// only look at the message, not at who sent it
			int i = s.startsWith("<") ? s.indexOf('>') : s.indexOf(':');
			String l = s.substring(i + 1).toLowerCase(Locale.ROOT);
			boolean hit = i > 0 && l.contains(Game.I.playerName().toLowerCase(Locale.ROOT));
			for (String w : words.get().toLowerCase(Locale.ROOT).split(",")) if (i > 0 && !w.trim().isEmpty() && l.contains(w.trim())) hit = true;
			if (hit) Game.I.sound("ping");
		}
	}

	public static final class ClearChat extends Module {
		private final Key clear = key("clearchat", "Clear the chat", Game.NONE);

		public ClearChat() { super("clearchat", "Clear Chat", "Empties your chat with a key. Good before a screenshot.", Category.UTILITY, "eraser", false); }

		@Override public void tick() {
			while (clear.clicked()) Game.I.clearChat();
		}
	}

	public static final class BreakReminder extends Module {
		private final Setting.Num every = num("every", "Remind me every", 60, 15, 240, 5, " min");
		private long last = System.currentTimeMillis();

		public BreakReminder() { super("break", "Break Reminder", "Reminds you to rest your eyes and drink something.", Category.UTILITY, "coffee", false); }

		@Override public void onEnable() { last = System.currentTimeMillis(); }

		@Override public void tick() {
			if (System.currentTimeMillis() - last < every.i() * 60000L) return;
			last = System.currentTimeMillis();
			Game.I.sound("ping");
			Game.I.tell("You have played for " + every.i() + " minutes. Time for a short break!");
		}
	}

	/** A message above the hotbar when something needs attention, once each time it starts. */
	private abstract static class Alert extends Module {
		private final Setting.Bool sound = bool("sound", "Sound", true);
		private boolean was;
		private int wait;

		Alert(String id, String name, String text, String icon) { super(id, name, text, Category.UTILITY, icon, false); }

		/** The message, or null while all is well. */
		abstract String check();

		@Override public void tick() {
			if (--wait > 0) return;
			wait = 5;
			String s = check();
			if (s != null && !was) {
				Game.I.actionBar(s);
				if (sound.on()) Game.I.sound("alert");
			}
			was = s != null;
		}
	}

	public static final class ArmorAlert extends Alert {
		private final Setting.Num below = num("below", "Warn below", 10, 1, 50, 1, "%");

		public ArmorAlert() { super("armoralert", "Durability Alert", "Warns you before your armor or tool breaks.", "shield-alert"); }

		@Override String check() {
			for (int i = 0; i < 5; i++) {
				Object s = i < 4 ? Game.I.armorItem(i) : Game.I.hand();
				int max = Game.I.empty(s) ? 0 : Game.I.maxDamage(s);
				if (max > 0 && (max - Game.I.damage(s)) * 100.0 / max < below.get()) return Game.I.name(s) + " is about to break!";
			}
			return null;
		}
	}

	public static final class EffectAlert extends Alert {
		private final Setting.Num left = num("left", "Seconds before it ends", 10, 3, 60, 1, "s");

		public EffectAlert() { super("effectalert", "Effect Alert", "Tells you before a potion effect runs out.", "flask-conical-off"); }

		@Override String check() {
			// short effects, such as from a beacon, are renewed all the time
			for (Game.Effect e : Game.I.effects()) if (!e.infinite && e.ticks <= left.i() * 20 && e.ticks > left.i() * 20 - 10) return e.name + " ends in " + e.ticks / 20 + "s";
			return null;
		}
	}

	public static final class FullAlert extends Alert {
		public FullAlert() { super("fullalert", "Full Inventory Alert", "Tells you when your inventory is full.", "package-x"); }

		@Override String check() {
			for (int i = 0; i < 36; i++) if (Game.I.empty(Game.I.slot(i))) return null;
			return "Your inventory is full";
		}
	}

	public static final class HungerAlert extends Alert {
		private final Setting.Num below = num("below", "Warn at", 6, 1, 19, 1, " / 20");

		public HungerAlert() { super("hungeralert", "Hunger Alert", "Tells you to eat before you can't sprint any more.", "utensils"); }

		@Override String check() { return Game.I.food() <= below.i() ? "Time to eat something" : null; }
	}

	public static final class ArrowAlert extends Alert {
		private final Setting.Num below = num("below", "Warn below", 10, 1, 64, 1, "");

		public ArrowAlert() { super("arrowalert", "Arrow Alert", "Tells you when you run out of arrows while holding a bow.", "arrow-up-right"); }

		@Override String check() {
			String held = Game.I.empty(Game.I.hand()) ? "" : Game.I.id(Game.I.hand());
			if (!held.equals("bow") && !held.equals("crossbow")) return null;
			int n = 0;
			for (int i = -1; i < 36; i++) {
				Object s = i < 0 ? Game.I.offhand() : Game.I.slot(i);
				if (!Game.I.empty(s) && Game.I.id(s).endsWith("arrow")) n += Game.I.count(s);
			}
			return n < below.i() ? n + " arrows left" : null;
		}
	}

	public static final class LagNotifier extends Module {
		public LagNotifier() { super("lag", "Lag Notifier", "Tells you when the server stops answering, so you know it isn't your PC.", Category.UTILITY, "wifi-off", false); }

		private static long silent() {
			return Stats.lastServerMs == 0 || Game.I.singleplayer() ? 0 : System.currentTimeMillis() - Stats.lastServerMs;
		}

		@Override public boolean hasOverlay() { return silent() > 2500; }

		@Override public void overlay(Gfx g) {
			String s = String.format(Locale.ROOT, "The server hasn't answered for %.1fs", silent() / 1000f);
			int tw = g.textWidth(s), cx = g.width() / 2;
			g.round(cx - tw / 2 - 7, 40, cx + tw / 2 + 7, 57, 0xC00B0C10);
			g.text(s, cx - tw / 2, 45, Theme.ORANGE, false);
		}
	}

	public static final class Streamer extends Module {
		public Streamer() { super("streamer", "Streamer Mode", "Hides your coordinates and the server address on the HUD.", Category.UTILITY, "radio", false); }
	}

	// ---- performance ----

	public static final class DistanceKeys extends Module {
		private final Key more = key("distancemore", "See further", Game.NONE), less = key("distanceless", "See less far", Game.NONE);

		public DistanceKeys() { super("distancekeys", "Render Distance Keys", "Change how far you see with a key, without opening the options.", Category.PERFORMANCE, "telescope", false); }

		@Override public void tick() {
			int by = 0;
			while (more.clicked()) by++;
			while (less.clicked()) by--;
			if (by == 0) return;
			int d = Math.max(2, Math.min(32, Game.I.option("distance") + by));
			Game.I.option("distance", d);
			Game.I.saveOptions();
			Game.I.actionBar("Render distance: " + d + " chunks");
		}
	}

	public static final class Adaptive extends Module {
		private final Setting.Num target = num("target", "Keep FPS above", 60, 20, 240, 5, "");
		private final Setting.Num least = num("least", "Never below", 5, 2, 16, 1, " chunks");
		private int normal = -1, set = -1, bad, good;

		public Adaptive() { super("adaptive", "Adaptive Distance", "Lowers the render distance when FPS drops, and raises it again when there is room.", Category.PERFORMANCE, "gauge-circle", false); }

		@Override public void tick() {
			if (Game.I.screen() != null || !Game.I.windowActive()) return;
			int now = Game.I.option("distance"), fps = Game.I.fps();
			if (now != set) normal = now; // the player changed it
			set = now;
			bad = fps < target.get() ? bad + 1 : 0;
			good = fps > target.get() * 1.4 ? good + 1 : 0;
			if (bad >= 60 && now > least.i()) change(now - 1);
			else if (good >= 200 && now < normal) change(now + 1);
		}

		private void change(int d) {
			bad = good = 0;
			set = d;
			Game.I.option("distance", d);
		}

		/** Puts the player's own distance back. */
		public void leaveWorld() {
			if (normal > 0 && set != normal) Game.I.option("distance", normal);
			normal = set = -1;
		}

		@Override public void onDisable() { leaveWorld(); }
	}

	public static final class IdleFps extends Module {
		private final Setting.Num after = num("after", "After standing still for", 60, 10, 600, 10, "s");
		private final Setting.Num limit = num("limit", "FPS while idle", 20, 5, 60, 5, "");

		public IdleFps() { super("idlefps", "Idle FPS", "Lowers FPS while you are away from the keyboard, so your PC stays cool.", Category.PERFORMANCE, "bed", false); }

		public int limit(int real) {
			return enabled() && Game.I.screen() == null && System.currentTimeMillis() - Stats.lastInputMs > after.i() * 1000L ? Math.min(real, limit.i()) : real;
		}
	}

	public static final class MenuFps extends Module {
		private final Setting.Num limit = num("limit", "FPS in menus", 60, 30, 240, 10, "");

		public MenuFps() { super("menufps", "Menu FPS Limit", "Menus don't need hundreds of FPS. Saves power and heat.", Category.PERFORMANCE, "panels-top-left", true); }

		public int limit(int real) {
			return enabled() && Game.I.screen() != null && !Game.I.chatOpen() && !Rewind.playing() ? Math.min(real, limit.i()) : real;
		}
	}

	public static final class MemorySaver extends Module {
		public MemorySaver() { super("memorysaver", "Memory Saver", "Frees memory each time you leave a world or server.", Category.PERFORMANCE, "memory-stick", true); }

		public void leaveWorld() {
			if (!enabled()) return;
			Thread t = new Thread(System::gc, "Epic Client memory saver");
			t.setDaemon(true);
			t.start();
		}
	}

	public static void addOptions(List<Module> out) {
		Module.Category v = Module.Category.VISUAL, p = Module.Category.PERFORMANCE;
		out.add(new OptionMod("noblur", "No Menu Blur", "Menus stay sharp and open without the blur. Saves FPS too.", p, "droplet-off", "blur", 0, 5));
		out.add(new OptionMod("clouds", "No Clouds", "Turns clouds off for more FPS.", p, "cloud-off", "clouds", 0, 2));
		out.add(new OptionMod("shadows", "No Entity Shadows", "Turns off the round shadows under mobs and players.", p, "circle-dashed", "shadows", 0, 1));
		out.add(new OptionMod("noglint", "No Enchant Glint", "Enchanted items stop shimmering.", v, "sparkle", "glint", 0, 75));
		out.add(new OptionMod("nonausea", "No Nausea", "No wobbling screen from portals and nausea.", v, "waves", "distortion", 0, 100));
		out.add(new OptionMod("nodarkness", "No Darkness Pulse", "The Warden's darkness doesn't pulse any more.", v, "circle-dot-dashed", "darkness", 0, 100));
		out.add(new OptionMod("nobob", "No View Bobbing", "The camera stays still while you walk.", v, "footprints", "bobbing", 0, 1));
	}

}
