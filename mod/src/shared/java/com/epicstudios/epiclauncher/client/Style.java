package com.epicstudios.epiclauncher.client;

import com.epicstudios.epiclauncher.Theme;
import com.epicstudios.epiclauncher.client.rewind.Exporter;

/** Client-wide look: accent colours and HUD background, chosen on the Appearance page. */
public final class Style {
	public static final class Preset {
		public final String name;
		public final int a, b, c;

		Preset(String name, int a, int b, int c) {
			this.name = name;
			this.a = a;
			this.b = b;
			this.c = c;
		}
	}

	public static final Preset[] PRESETS = {
		new Preset("Epic", 0xFF8B5CF6, 0xFFEC4899, 0xFFF59E0B),
		new Preset("Crimson", 0xFFEF4444, 0xFFF43F5E, 0xFFFB923C),
		new Preset("Ocean", 0xFF3B82F6, 0xFF06B6D4, 0xFF22D3EE),
		new Preset("Emerald", 0xFF10B981, 0xFF22C55E, 0xFFA3E635),
		new Preset("Gold", 0xFFF59E0B, 0xFFFBBF24, 0xFFFDE68A),
		new Preset("Rose", 0xFFEC4899, 0xFFF472B6, 0xFFFBCFE8),
		new Preset("Mono", 0xFF9AA1AD, 0xFFCBD5E1, 0xFFFFFFFF),
		new Preset("Rainbow", 0, 0, 0),
	};

	public static final Setting.Choice THEME = new Setting.Choice("theme", "Theme", 0,
		"Epic", "Crimson", "Ocean", "Emerald", "Gold", "Rose", "Mono", "Rainbow");
	public static final Setting.Choice BASE = new Setting.Choice("base", "Menu color", 0, "Launcher dark", "Black", "Midnight blue", "Plum");
	public static final Setting.Num MENU_OPACITY = new Setting.Num("menuOpacity", "Menu opacity", 94, 50, 100, 1, "%");
	public static final Setting.Num HUD_OPACITY = new Setting.Num("hudOpacity", "HUD background opacity", 45, 0, 100, 5, "%");
	public static final Setting.Bool ANIMATIONS = new Setting.Bool("animations", "Menu animations", true);
	public static final Setting.Bool SOUNDS = new Setting.Bool("sounds", "Menu click sounds", true);
	public static final Setting.Bool WATERMARK = new Setting.Bool("watermark", "Epic Client watermark in game", true);
	public static final Setting.Bool LIGHT_TITLE = new Setting.Bool("lightTitle", "Light main menu (no moving background)", true);

	public static final Setting<?>[] SETTINGS = {THEME, BASE, MENU_OPACITY, HUD_OPACITY, ANIMATIONS, SOUNDS, WATERMARK, LIGHT_TITLE};

	private Style() {}

	/** The clock of the RGB colors. It stands still while a frame is drawn, so everything in it matches. */
	private static long now = System.currentTimeMillis(), tick = now;

	/** Moves the RGB colors on. Called for every frame. */
	public static void frame() {
		Exporter e = Exporter.running();
		now = e != null ? e.time() / 1_000_000 : System.currentTimeMillis();
	}

	/** The same for every tick, because without a HUD (F1) nothing calls frame(). */
	static void nextTick() {
		frame();
		tick = now;
	}

	public static long now() { return now; }

	static long tick() { return tick; }

	private static int hue(float offset) {
		float h = (System.currentTimeMillis() % 6000L) / 6000f + offset;
		return rgb(h - (float) Math.floor(h), 0.65f, 1f);
	}

	/** Hue, saturation and brightness (0 to 1) to a solid colour. */
	public static int rgb(float h, float s, float v) {
		float r = Math.abs(h * 6 - 3) - 1, g = 2 - Math.abs(h * 6 - 2), b = 2 - Math.abs(h * 6 - 4);
		return 0xFF000000 | part(r, s, v) << 16 | part(g, s, v) << 8 | part(b, s, v);
	}

	private static int part(float c, float s, float v) {
		return Math.round(v * (1 + (Math.max(0, Math.min(1, c)) - 1) * s) * 255);
	}

	/** Main accent colour. */
	public static int accent() {
		return THEME.is(7) ? hue(0) : PRESETS[THEME.get()].a;
	}

	public static int accent2() {
		return THEME.is(7) ? hue(0.2f) : PRESETS[THEME.get()].b;
	}

	public static int accent3() {
		return THEME.is(7) ? hue(0.4f) : PRESETS[THEME.get()].c;
	}

	public static int bg() {
		int c = BASE.is(1) ? 0x050506 : BASE.is(2) ? 0x0B1020 : BASE.is(3) ? 0x170D22 : 0x0F1115;
		return Theme.alpha(c, MENU_OPACITY.i() * 255 / 100);
	}

	public static int card() {
		int c = BASE.is(1) ? 0x141416 : BASE.is(2) ? 0x162036 : BASE.is(3) ? 0x281A38 : 0x1B1E24;
		return Theme.alpha(c, 0xF2);
	}

	public static int cardHover() {
		return Theme.mix(card() | 0xFF000000, 0xFFFFFFFF, 0.07f);
	}

	public static int hudBackground() {
		return Theme.alpha(0x0B0C10, HUD_OPACITY.i() * 255 / 100);
	}
}
