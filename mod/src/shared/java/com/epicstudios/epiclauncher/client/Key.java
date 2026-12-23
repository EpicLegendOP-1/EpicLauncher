package com.epicstudios.epiclauncher.client;

/** A key binding of the game, wrapped so the same menus work in every Minecraft version. */
public abstract class Key {
	/** A key or mouse button the player pressed. "code" is one of the constants below, or 0. */
	public static final class Press {
		public static final int ESCAPE = 1, BACKSPACE = 2, ENTER = 3, SPACE = 4, LEFT = 5, RIGHT = 6, DELETE = 7, COMMA = 8, PERIOD = 9, HOME = 10, END = 11;
		/** Letters are their upper-case character, for example 'K'. */
		public final int code;
		/** The game's own name for the key; the same name a binding saves. */
		public final String name;
		public final boolean ctrl;

		public Press(int code, String name, boolean ctrl) {
			this.code = code;
			this.name = name;
			this.ctrl = ctrl;
		}
	}

	/** What the key does, in words. */
	public abstract String title();

	/** The key it is set to, in words. */
	public abstract String label();

	/** The saved name of the key it is set to. */
	public abstract String bound();

	public abstract boolean unset();

	/** Changes the key; null removes it. */
	public abstract void bind(Press p);

	public abstract boolean down();

	/** True once for every press since the last call. */
	public abstract boolean clicked();

	public abstract void press(boolean down);

	/** True while the key is physically held, also when a menu is open. */
	public abstract boolean held();

	public final boolean matches(Press p) {
		return !unset() && p.name != null && p.name.equals(bound());
	}
}
