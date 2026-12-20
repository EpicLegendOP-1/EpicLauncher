package com.epicstudios.epiclauncher;

/** Epic Launcher colours (ARGB), taken from the launcher's styles.css. */
public final class Theme {
	public static final int BG = 0xFF0F1115;
	public static final int PANEL = 0xFF1B1E24;
	public static final int PANEL2 = 0xFF22262E;
	public static final int LINE = 0xFF2C313A;
	public static final int TEXT = 0xFFE8EAED;
	public static final int MUTED = 0xFF9AA1AD;
	public static final int PURPLE = 0xFF8B5CF6;
	public static final int PURPLE_LIGHT = 0xFFB794FF;
	public static final int PINK = 0xFFEC4899;
	public static final int ORANGE = 0xFFF59E0B;
	public static final int GREEN = 0xFF22C55E;
	public static final int RED = 0xFFEF4444;

	private Theme() {}

	public static int alpha(int argb, int a) {
		return (a << 24) | (argb & 0xFFFFFF);
	}

	/** Linear blend between two colours, t in 0..1. */
	public static int mix(int a, int b, float t) {
		int r = 0;
		for (int s = 0; s <= 24; s += 8) {
			int ca = (a >>> s) & 0xFF, cb = (b >>> s) & 0xFF;
			r |= (Math.round(ca + (cb - ca) * t) & 0xFF) << s;
		}
		return r;
	}
}
