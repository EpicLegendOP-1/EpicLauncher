package com.epicstudios.epiclauncher.client.mods;

import com.epicstudios.epiclauncher.client.ClientConfig;
import com.epicstudios.epiclauncher.client.Epyc;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.Setting;
import com.epicstudios.epiclauncher.client.Style;
import com.epicstudios.epiclauncher.client.rewind.Exporter;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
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
		new CapeArt("phoenix", "Phoenix"),
		new CapeArt("frostfire", "Frostfire"),
		new CapeArt("rift", "Void Rift"),
		new CapeArt("dragoneye", "Dragon Eye"),
		new CapeArt("spiral", "Spiral Galaxy"),
		new CapeArt("plasma", "Plasma Orb"),
		new CapeArt("toxic", "Toxic"),
		new CapeArt("solar", "Solar Flare"),
		new CapeArt("soul", "Lost Soul"),
		new CapeArt("crystal", "Crystal Cave"),
		new CapeArt("portal", "Portal"),
		new CapeArt("heart", "Neon Heart"),
		new CapeArt("prism", "Prism"),
		new CapeArt("angel", "Angel Wings"),
		new CapeArt("arcane", "Arcane Circle"),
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

	/** Every tick, also in menus and while the mod is off. */
	public void clock() {
		if (++ticks % 5 == 0) {
			Epyc.update();
			update();
		}
		if (ticks % 200 == 0) for (CapeArt c : ALL) c.clean();
	}

	@Override public String status() {
		if (mine() == null) return mine == null ? "Click a cape to wear it." : "The " + mine.name + " cape costs " + Epyc.price(mine.id) + " Epyc now.";
		return Modules.LOGO.switchedOn() ? "Press F5 in a world to see your cape." : "Turn on Epic Logo as well, or other players can't see your cape.";
	}
}
