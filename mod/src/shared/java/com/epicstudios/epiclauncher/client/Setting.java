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

	/** ARGB colour, or RGB: a colour that keeps changing and only takes its opacity from the chosen one. */
	public static final class Color extends Setting<Integer> {
		public static final int OFF = 0, FADE = 1, WAVE = 2;
		/** So many HUD pixels fit between two spots of the same colour in a wave. */
		private static final float WAVE_LENGTH = 150;
		public final boolean alpha;
		/** True when it can also run through the letters of a text; see at(). */
		public final boolean waves;
		public final Num speed = new Num("speed", "Speed", 1, 0.2, 4, 0.1, "x");
		private int rgb = OFF;

		public Color(String id, String name, int def, boolean alpha) {
			this(id, name, def, alpha, false);
		}

		public Color(String id, String name, int def, boolean alpha, boolean waves) {
			super(id, name, def);
			this.alpha = alpha;
			this.waves = waves;
		}

		/** The colour to draw with right now. */
		@Override public Integer get() { return rgb == OFF ? value : at(0, Style.now()); }

		/** The colour the player picked, also while RGB is on. */
		public int picked() { return value; }

		/** Changes only 20 times a second, for colours that have to be painted into a texture first. */
		public int steady() { return rgb == OFF ? value : at(0, Style.tick()); }

		/** The colour this many HUD pixels along a wave. */
		public int at(float px) { return rgb == OFF ? value : at(rgb == WAVE ? px : 0, Style.now()); }

		private int at(float px, long ms) {
			double h = ms / 6000.0 * speed.get() - px / WAVE_LENGTH;
			return value & 0xFF000000 | Style.rgb((float) (h - Math.floor(h)), 0.75f, 1) & 0xFFFFFF;
		}

		public int rgb() { return rgb; }

		public void rgb(int mode) { rgb = mode == WAVE && !waves ? FADE : mode; }

		@Override public void reset() {
			super.reset();
			rgb = OFF;
			speed.reset();
		}

		@Override public JsonElement save() {
			return new JsonPrimitive(String.format(Locale.ROOT, "%08X", value) + (rgb == OFF ? "" : String.format(Locale.ROOT, rgb == WAVE ? " wave %.1f" : " fade %.1f", speed.get())));
		}

		@Override public void load(JsonElement e) {
			String[] p = e.getAsString().split(" ");
			value = (int) Long.parseLong(p[0], 16);
			rgb(p.length < 2 ? OFF : p[1].equals("wave") ? WAVE : FADE);
			if (p.length > 2) speed.set(Double.parseDouble(p[2]));
		}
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
