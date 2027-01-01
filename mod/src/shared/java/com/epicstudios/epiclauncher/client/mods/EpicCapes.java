package com.epicstudios.epiclauncher.client.mods;

import com.epicstudios.epiclauncher.client.ClientConfig;
import com.epicstudios.epiclauncher.client.Epyc;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.Setting;
import com.epicstudios.epiclauncher.client.Style;
import com.epicstudios.epiclauncher.client.rewind.Exporter;
import com.epicstudios.epiclauncher.client.rewind.Playback;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;

/**
 * Capes for everyone who uses Epic Client. The moving ones cost Epyc. Which one a player wears is in epic-cape.json, which
 * the launcher's Skins page writes too, also while the game runs. Epic Logo tells the others on a server about it.
 */
@SuppressWarnings("deprecation") // the parser call that also exists in the Gson of Minecraft 1.8.9
public final class EpicCapes extends Module {
	/** The same names as in tools/make_capes.py. The moving ones come first. */
	public static final CapeArt[] ALL = {
		new CapeArt("epicflow", "Epic Flow"), new CapeArt("nebula", "Nebula"), new CapeArt("blackhole", "Black Hole"), new CapeArt("magma", "Magma"),
		new CapeArt("wildfire", "Wildfire"), new CapeArt("storm", "Thunderstorm"), new CapeArt("aurora", "Aurora"), new CapeArt("ocean", "Deep Ocean"),
		new CapeArt("sakura", "Cherry Blossom"), new CapeArt("snow", "Snowy Night"), new CapeArt("synthwave", "Synthwave"), new CapeArt("coderain", "Code Rain"),
		new CapeArt("phoenix", "Phoenix", new Aura(Aura.Kind.FLAME, 0xFF8A1A, 0xFFD23F)),
		new CapeArt("frostfire", "Frostfire", new Aura(Aura.Kind.FLAME, 0x5FD4FF, 0xFFFFFF)),
		new CapeArt("rift", "Void Rift", new Aura(Aura.Kind.HELIX, 0xA24BFF, 0x12D6D0)),
		new CapeArt("dragoneye", "Dragon Eye", new Aura(Aura.Kind.FLAME, 0xFF5A0A, 0xFFD21F)),
		new CapeArt("spiral", "Spiral Galaxy", new Aura(Aura.Kind.RING, 0x8A5CFF, 0xFF9AD8)),
		new CapeArt("plasma", "Plasma Orb", new Aura(Aura.Kind.HELIX, 0xC86BFF, 0x5AA8FF)),
		new CapeArt("toxic", "Toxic", new Aura(Aura.Kind.SPARKS, 0x8CFF2E, 0x2F9E12)),
		new CapeArt("solar", "Solar Flare", new Aura(Aura.Kind.RING, 0xFFB02A, 0xFFF0A0)),
		new CapeArt("soul", "Lost Soul", new Aura(Aura.Kind.FLAME, 0x1FD0C8, 0xB8FFF4)),
		new CapeArt("crystal", "Crystal Cave", new Aura(Aura.Kind.SPARKS, 0xC9A4FF, 0x7AE4FF)),
		new CapeArt("portal", "Portal", new Aura(Aura.Kind.RING, 0x16B4D8, 0xA4FBFF)),
		new CapeArt("heart", "Neon Heart", new Aura(Aura.Kind.SPARKS, 0xFF3A90, 0xFFB0D8)),
		new CapeArt("prism", "Prism", new Aura(Aura.Kind.HELIX, 0xFF5A5A, 0x5AFF8A, 0x5A9AFF)),
		new CapeArt("angel", "Angel Wings", new Aura(Aura.Kind.HALO, 0xFFF0A0, 0xFFFFFF)),
		new CapeArt("arcane", "Arcane Circle", new Aura(Aura.Kind.CIRCLE, 0x7C5CFF, 0x38E0FF, 0xFFD36A)),
		new CapeArt("koi", "Koi Pond"), new CapeArt("city", "Neon City"), new CapeArt("lavalamp", "Lava Lamp"), new CapeArt("fireworks", "Fireworks"), new CapeArt("moonsea", "Moonlit Sea"),
		new CapeArt("waterfall", "Waterfall"), new CapeArt("volcano", "Volcano"), new CapeArt("jellyfish", "Jellyfish"), new CapeArt("autumn", "Autumn Leaves"), new CapeArt("ufo", "UFO"),
		new CapeArt("circuit", "Circuit"), new CapeArt("butterfly", "Butterfly"), new CapeArt("lighthouse", "Lighthouse"), new CapeArt("torii", "Red Sun"), new CapeArt("meteor", "Meteor Shower"),
		new CapeArt("fireflies", "Fireflies"), new CapeArt("saturn", "Ringed Planet"), new CapeArt("equalizer", "Equalizer"), new CapeArt("desert", "Desert"), new CapeArt("hourglass", "Hourglass"),
		new CapeArt("dragon", "Fire Dragon"), new CapeArt("blade", "Crossed Swords"), new CapeArt("creeperboom", "Creeper Boom"), new CapeArt("pearl", "Ender Pearl"), new CapeArt("train", "Night Train"),
		new CapeArt("candy", "Candy Swirl"), new CapeArt("windmill", "Windmill"), new CapeArt("robotcore", "Reactor Core"), new CapeArt("whale", "Sky Whale"), new CapeArt("lantern", "Sky Lanterns"),
		new CapeArt("logo", "Epic Logo"), new CapeArt("epic", "Epic"), new CapeArt("crown", "Royal Crown"), new CapeArt("galaxy", "Galaxy"),
		new CapeArt("ender", "Ender"), new CapeArt("fire", "Inferno"), new CapeArt("diamond", "Diamond"), new CapeArt("creeper", "Creeper"), new CapeArt("sunset", "Sunset"),
	};

	/** For the menu: the rarest first. */
	public static final CapeArt[] BY_RARITY = ALL.clone();
	static { Arrays.sort(BY_RARITY, (a, b) -> b.rarity - a.rarity); }

	private final Setting.Bool others = bool("others", "Show capes of other players", true);
	private final Setting.Bool moving = bool("moving", "Moving capes", true);

	private final Setting.Bool auras = bool("auras", "Show auras", true);

	private CapeArt mine;
	private long read = -1;
	private int ticks;

	public EpicCapes() { super("capes", "Cosmetics", "Capes, emotes and crates. Other Epic Client players see your cape and your emotes too.", Category.VISUAL, "shirt", true); }

	static CapeArt find(String id) {
		for (CapeArt c : ALL) if (c.id.equals(id)) return c;
		return null;
	}

	/** "Legendary", "Rare" or "Common". */
	public static String rarity(String id) {
		CapeArt c = find(id);
		return c == null ? "Common" : c.rarityName();
	}

	/** What players call a cape. */
	public static String name(String id) {
		CapeArt c = find(id);
		return c == null ? id : c.name;
	}

	/** The picture for this player's cape right now, or null to leave the player as they are. */
	public Object on(UUID player) {
		if (player == null || !enabled()) return null;
		CapeArt c = player.equals(Game.I.playerId()) ? mine() : others.on() ? find(Modules.LOGO.cape(player)) : null;
		return c == null ? null : c.at(moving.on() ? Style.now() : 0, Exporter.running() != null);
	}

	/** For the menu. */
	public Object preview(CapeArt c) { return moving.on() ? c.at(System.currentTimeMillis(), false) : c.still(); }

	/** The cape the player wears, or null. One that isn't paid for doesn't count: all of them were free before 1.6.0. */
	public CapeArt mine() { return mine != null && Epyc.owns(mine.id) ? mine : null; }

	/** What the others are told: the name of the cape, or null. */
	String worn() {
		CapeArt c = switchedOn() ? mine() : null;
		return c == null ? null : c.id;
	}

	public void wear(CapeArt c) {
		mine = c;
		JsonObject o = new JsonObject();
		if (c != null) o.addProperty("cape", c.id);
		Path f = file();
		try {
			Files.createDirectories(f.getParent());
			Files.write(f, o.toString().getBytes(StandardCharsets.UTF_8));
			read = Files.getLastModifiedTime(f).toMillis();
		} catch (IOException e) {
			Game.I.warn("could not save the cape", e);
		}
	}

	private static Path file() { return ClientConfig.beside("epic-cape.json"); }

	/** Reads the choice again if the launcher changed it. */
	public void update() {
		Path f = file();
		try {
			long at = Files.isRegularFile(f) ? Files.getLastModifiedTime(f).toMillis() : 0;
			if (at == read) return;
			read = at;
			JsonObject o = at == 0 ? new JsonObject() : new JsonParser().parse(new String(Files.readAllBytes(f), StandardCharsets.UTF_8)).getAsJsonObject();
			mine = o.has("cape") && o.get("cape").isJsonPrimitive() ? find(o.get("cape").getAsString()) : null;
		} catch (IOException | RuntimeException e) {
			Game.I.warn("could not read the cape", e);
		}
	}

	/** The auras of the players nearby. Your own one only shows when you can see yourself. */
	private void auras() {
		if (!enabled() || !auras.on() || !Game.I.inWorld() || Playback.active() != null) return;
		CapeArt own = mine();
		if (own != null && own.aura != null && Game.I.perspective() != 0) aura(Game.I.playerId(), own.aura);
		if (!others.on()) return;
		// the nearest ones only, and fewer of them on a computer that has trouble already
		int fps = Game.I.fps(), most = fps < 45 ? Aura.MOST / 4 : fps < 90 ? Aura.MOST / 2 : Aura.MOST, found = 0;
		for (Map.Entry<UUID, String> e : Modules.LOGO.capes().entrySet()) {
			CapeArt c = find(e.getValue());
			if (c == null || c.aura == null || e.getKey().equals(Game.I.playerId())) continue;
			double[] at = Game.I.body(e.getKey());
			if (at == null) continue;
			double dx = at[0] - Game.I.x(), dy = at[1] - Game.I.y(), dz = at[2] - Game.I.z(), far = dx * dx + dy * dy + dz * dz;
			if (far > Aura.FAR * Aura.FAR) continue;
			int place = found;
			while (place > 0 && near[place - 1] > far) place--;
			if (place >= most) continue;
			for (int k = Math.min(found, most - 1); k > place; k--) {
				near[k] = near[k - 1];
				who[k] = who[k - 1];
				what[k] = what[k - 1];
			}
			near[place] = far;
			who[place] = at;
			what[place] = c.aura;
			if (found < most) found++;
		}
		// half of the sparks are enough for someone further away
		for (int k = 0; k < found; k++) if (near[k] < 144 || (ticks + k & 1) == 0) what[k].tick(who[k][0], who[k][1], who[k][2], ticks);
	}

	private final double[] near = new double[Aura.MOST];
	private final double[][] who = new double[Aura.MOST][];
	private final Aura[] what = new Aura[Aura.MOST];

	private void aura(UUID player, Aura aura) {
		double[] at = player == null ? null : Game.I.body(player);
		if (at != null) aura.tick(at[0], at[1], at[2], ticks);
	}

	/** Every tick, also in menus and while the mod is off. */
	public void clock() {
		if (++ticks % 5 == 0) {
			Epyc.update();
			update();
		}
		auras();
		if (ticks % 200 == 0) for (CapeArt c : ALL) c.clean();
	}

	@Override public String status() {
		if (mine() == null) return mine == null ? "Click a cape to wear it." : "The " + mine.name + " cape costs " + Epyc.price(mine.id) + " Epyc now.";
		return Modules.LOGO.switchedOn() ? "Press F5 in a world to see your cape." : "Turn on Epic Logo as well, or other players can't see your cape.";
	}
}
