package com.epicstudios.epiclauncher.client;

import com.epicstudios.epiclauncher.client.rewind.Playback;
import java.util.ArrayList;
import java.util.List;

/** One Epic Client mod. Costs nothing while it is off. */
public class Module {
	public enum Category {
		HUD("HUD"), VISUAL("Visual"), UTILITY("Utility"), PERFORMANCE("Performance"), REWIND("Rewind");

		public final String label;

		Category(String label) {
			this.label = label;
		}
	}

	public final String id;
	public final String name;
	public final String description;
	public final Category category;
	/** File name in textures/icons. */
	public final String icon;
	public final List<Setting<?>> settings = new ArrayList<Setting<?>>();
	/** Keys this mod uses; they can be changed in its settings page. */
	public final List<Key> keys = new ArrayList<Key>();
	public boolean favorite;
	/** Shown under "New" in the menu. */
	public boolean fresh;
	private final boolean onByDefault;
	private boolean enabled;

	public Module(String id, String name, String description, Category category, String icon, boolean onByDefault) {
		this.id = id;
		this.name = name;
		this.description = description;
		this.category = category;
		this.icon = icon;
		this.onByDefault = onByDefault;
		this.enabled = onByDefault;
	}

	/** True when the mod is on. A replay shows the mods that were on in the recording, or that were picked in its editor. */
	public boolean enabled() {
		Playback r = Playback.active();
		return r == null ? enabled : r.shows(this);
	}

	/** What the player chose in the menu. */
	public boolean switchedOn() {
		return enabled;
	}

	public void setEnabled(boolean on) {
		if (on == enabled) return;
		enabled = on;
		if (on) onEnable();
		else onDisable();
	}

	/** Sets the saved state without running the hooks (used while loading). */
	void loadEnabled(boolean on) {
		enabled = on;
	}

	public void reset() {
		for (Setting<?> s : settings) s.reset();
		setEnabled(onByDefault);
	}

	/** What the mod is doing right now, for the top of its settings page: one or two lines. Null when there is nothing to say. */
	public String status() { return null; }

	public void onEnable() {}

	public void onDisable() {}

	/** Runs 20 times a second while the mod is on and a world is loaded. */
	public void tick() {}

	/** Draws over the game while the mod is on, before the HUD boxes. */
	public void overlay(com.epicstudios.epiclauncher.Gfx g) {}

	/** True for mods that draw something in overlay(). */
	public boolean hasOverlay() {
		return false;
	}

	protected Setting.Bool bool(String id, String name, boolean def) {
		return add(new Setting.Bool(id, name, def));
	}

	protected Setting.Num num(String id, String name, double def, double min, double max, double step, String unit) {
		return add(new Setting.Num(id, name, def, min, max, step, unit));
	}

	protected Setting.Color color(String id, String name, int def) {
		return add(new Setting.Color(id, name, def, true));
	}

	protected Setting.Choice choice(String id, String name, int def, String... options) {
		return add(new Setting.Choice(id, name, def, options));
	}

	protected Setting.Text text(String id, String name, String def) {
		return add(new Setting.Text(id, name, def));
	}

	protected Setting.Hidden hidden(String id, int def) {
		return add(new Setting.Hidden(id, def));
	}

	protected void action(String id, String name, String button, Runnable run) {
		add(new Setting.Action(id, name, button, run));
	}

	protected Key key(String id, String title, int def) {
		Key k = Game.I.key(id, title, def);
		keys.add(k);
		return k;
	}

	protected <S extends Setting<?>> S add(S s) {
		settings.add(s);
		return s;
	}
}
