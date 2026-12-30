package com.epicstudios.epiclauncher.client.mods;

import com.epicstudios.epiclauncher.client.ClientConfig;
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
import java.util.UUID;

/**
 * Free capes for everyone who uses Epic Client, many of them moving. Which one a player wears is in epic-cape.json, which
 * the launcher's Skins page writes too, also while the game runs. Epic Logo tells the others on a server about it.
 */
@SuppressWarnings("deprecation") // the parser call that also exists in the Gson of Minecraft 1.8.9
public final class EpicCapes extends Module {
	/** The same names as in tools/make_capes.py. The moving ones come first. */
	public static final CapeArt[] ALL = {
		new CapeArt("epicflow", "Epic Flow"), new CapeArt("nebula", "Nebula"), new CapeArt("blackhole", "Black Hole"), new CapeArt("magma", "Magma"),
		new CapeArt("wildfire", "Wildfire"), new CapeArt("storm", "Thunderstorm"), new CapeArt("aurora", "Aurora"), new CapeArt("ocean", "Deep Ocean"),
		new CapeArt("sakura", "Cherry Blossom"), new CapeArt("snow", "Snowy Night"), new CapeArt("synthwave", "Synthwave"), new CapeArt("coderain", "Code Rain"),
		new CapeArt("logo", "Epic Logo"), new CapeArt("epic", "Epic"), new CapeArt("crown", "Royal Crown"), new CapeArt("galaxy", "Galaxy"),
		new CapeArt("ender", "Ender"), new CapeArt("fire", "Inferno"), new CapeArt("diamond", "Diamond"), new CapeArt("creeper", "Creeper"), new CapeArt("sunset", "Sunset"),
	};

	private final Setting.Bool others = bool("others", "Show capes of other players", true);
	private final Setting.Bool moving = bool("moving", "Moving capes", true);

	private CapeArt mine;
	private long read = -1;
	private int ticks;

	public EpicCapes() { super("capes", "Epic Capes", "Free capes, many of them animated. Other Epic Client players see yours too.", Category.VISUAL, "shirt", true); }

	static CapeArt find(String id) {
		for (CapeArt c : ALL) if (c.id.equals(id)) return c;
		return null;
	}

	/** The picture for this player's cape right now, or null to leave the player as they are. */
	public Object on(UUID player) {
		if (player == null || !enabled()) return null;
		CapeArt c = player.equals(Game.I.playerId()) ? mine : others.on() ? find(Modules.LOGO.cape(player)) : null;
		return c == null ? null : c.at(moving.on() ? Style.now() : 0, Exporter.running() != null);
	}

	/** For the menu. A cape only moves there while it is looked at, so that not all of them have to be loaded. */
	public Object preview(CapeArt c, boolean moves) { return moves ? c.at(System.currentTimeMillis(), false) : c.still(); }

	public CapeArt mine() { return mine; }

	/** What the others are told: the name of the cape, or null. */
	String worn() { return mine != null && switchedOn() ? mine.id : null; }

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

	/** Once a second, also in menus and while the mod is off. */
	public void second() {
		if (++ticks % 2 == 0) update();
		if (ticks % 10 == 0) for (CapeArt c : ALL) c.clean();
	}

	@Override public String status() {
		if (mine == null) return "Click a cape to wear it.";
		return Modules.LOGO.switchedOn() ? "Press F5 in a world to see your cape." : "Turn on Epic Logo as well, or other players can't see your cape.";
	}
}
