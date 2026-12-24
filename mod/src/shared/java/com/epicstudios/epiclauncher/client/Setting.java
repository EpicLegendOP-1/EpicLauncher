package com.epicstudios.epiclauncher.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;

/** One option of a mod, shown in its settings page and saved in the client config. */
public abstract class Setting<T> {
	public final String id;
	public final String name;
	public final T def;
	protected T value;
	private BooleanSupplier visible = () -> true;

	protected Setting(String id, String name, T def) {
		this.id = id;
		this.name = name;
		this.def = def;
		this.value = def;
	}

	public T get() {
		return value;
	}

	public void set(T v) {
		value = v;
	}

	public void reset() {
		value = def;
	}

	/** Only show this option while the condition holds (for example another option is on). */
	public Setting<T> when(BooleanSupplier condition) {
		visible = condition;
		return this;
	}

	public boolean visible() {
		return visible.getAsBoolean();
	}

	/** Null when there is nothing to save. */
	public abstract JsonElement save();

	/** Reads a saved value. Bad values are ignored, so a broken config never stops the game. */
	public abstract void load(JsonElement e);

	public static final class Bool extends Setting<Boolean> {
		public Bool(String id, String name, boolean def) {
			super(id, name, def);
		}

		public boolean on() {
			return value;
		}

		@Override public JsonElement save() { return new JsonPrimitive(value); }

		@Override public void load(JsonElement e) { value = e.getAsBoolean(); }
	}

	public static final class Num extends Setting<Double> {
		public final double min, max, step;
		public final String unit;

		public Num(String id, String name, double def, double min, double max, double step, String unit) {
			super(id, name, def);
			this.min = min;
			this.max = max;
			this.step = step;
			this.unit = unit;
		}

		@Override public void set(Double v) {
			double s = Math.round((v - min) / step) * step + min;
			value = Math.max(min, Math.min(max, s));
		}

		public float f() {
			return value.floatValue();
		}

		public int i() {
			return (int) Math.round(value);
		}

		public String label() {
			return (step >= 1 ? String.valueOf(i()) : String.format(Locale.ROOT, step < 0.1 ? "%.2f" : "%.1f", value)) + unit;
		}

		@Override public JsonElement save() { return new JsonPrimitive(value); }

		@Override public void load(JsonElement e) { set(e.getAsDouble()); }
	}

	/** ARGB colour. */
	public static final class Color extends Setting<Integer> {
		public final boolean alpha;

		public Color(String id, String name, int def, boolean alpha) {
			super(id, name, def);
			this.alpha = alpha;
		}

		@Override public JsonElement save() { return new JsonPrimitive(String.format("%08X", value)); }

		@Override public void load(JsonElement e) { value = (int) Long.parseLong(e.getAsString(), 16); }
	}

	public static final class Choice extends Setting<Integer> {
		public final List<String> options;

		private java.util.function.UnaryOperator<String> shown = o -> o;

		public Choice(String id, String name, int def, String... options) {
			super(id, name, def);
			this.options = java.util.Arrays.asList(options);
		}

		/** What the menu writes for an option. The config keeps the option itself. */
		public Choice shownAs(java.util.function.UnaryOperator<String> text) {
			shown = text;
			return this;
		}

		public void cycle(int by) {
			value = Math.floorMod(value + by, options.size());
		}

		public boolean is(int i) {
			return value == i;
		}

		public String label() {
			return shown.apply(options.get(value));
		}

		@Override public JsonElement save() { return new JsonPrimitive(options.get(value)); }

		@Override public void load(JsonElement e) {
			int i = options.indexOf(e.getAsString());
			if (i >= 0) value = i;
		}
	}

	/** A line the player types. */
	public static final class Text extends Setting<String> {
		public Text(String id, String name, String def) {
			super(id, name, def);
		}

		@Override public JsonElement save() { return new JsonPrimitive(value); }

		@Override public void load(JsonElement e) { value = e.getAsString(); }
	}

	/** Remembers something for a mod. Not shown. */
	public static final class Hidden extends Setting<Integer> {
		public Hidden(String id, int def) {
			super(id, "", def);
		}

		@Override public boolean visible() { return false; }

		@Override public JsonElement save() { return new JsonPrimitive(value); }

		@Override public void load(JsonElement e) { value = e.getAsInt(); }

		/** Not a preference, so "Reset" leaves it alone. */
		@Override public void reset() {}
	}

	/** A button that runs something. Nothing is saved. */
	public static final class Action extends Setting<Boolean> {
		public final Runnable run;
		public final String button;

		public Action(String id, String name, String button, Runnable run) {
			super(id, name, false);
			this.button = button;
			this.run = run;
		}

		@Override public JsonElement save() { return null; }

		@Override public void load(JsonElement e) {}
	}
}
