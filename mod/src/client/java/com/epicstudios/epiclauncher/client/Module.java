package com.epicstudios.epiclauncher.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** One Epic Client mod. Costs nothing while it is off. */
public class Module {
	public enum Category {
		HUD("HUD"), VISUAL("Visual"), UTILITY("Utility"), PERFORMANCE("Performance"), REWIND("Rewind");

		public final String label;

		Category(String label) {
			this.label = label;
		}
	}

	protected static final Minecraft mc = Minecraft.getInstance();

	public final String id;
	public final String name;
	public final String description;
	public final Category category;
	public final List<Setting<?>> settings = new ArrayList<>();
	/** Keys this mod uses; they can be changed in its settings page. */
	public final List<KeyMapping> keys = new ArrayList<>();
	private final Item iconItem;
	private ItemStack icon;
	private final boolean onByDefault;
	private boolean enabled;

	public Module(String id, String name, String description, Category category, Item icon, boolean onByDefault) {
		this.id = id;
		this.name = name;
		this.description = description;
		this.category = category;
		this.iconItem = icon;
		this.onByDefault = onByDefault;
		this.enabled = onByDefault;
	}

	public ItemStack icon() {
		if (icon == null) icon = new ItemStack(iconItem);
		return icon;
	}

	public boolean enabled() {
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

	public void onEnable() {}

	public void onDisable() {}

	/** Runs 20 times a second while the mod is on and a world is loaded. */
	public void tick() {}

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

	protected void action(String id, String name, String button, Runnable run) {
		add(new Setting.Action(id, name, button, run));
	}

	protected <S extends Setting<?>> S add(S s) {
		settings.add(s);
		return s;
	}
}
