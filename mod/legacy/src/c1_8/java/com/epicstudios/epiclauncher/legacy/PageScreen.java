package com.epicstudios.epiclauncher.legacy;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.client.Key;
import com.epicstudios.epiclauncher.client.Page;
import com.epicstudios.epiclauncher.client.rewind.Session;
import net.minecraft.client.gui.screen.Screen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/** Shows one of the client's own pages as a Minecraft screen. */
public final class PageScreen extends Screen {
	public final Page page;

	public PageScreen(Page page) { this.page = page; }

	@Override public void init() {
		page.width = width;
		page.height = height;
		page.windowW = client.width;
		page.windowH = client.height;
		page.init();
		Keyboard.enableRepeatEvents(true);
	}

	@Override public void removed() { Keyboard.enableRepeatEvents(false); }

	@Override public boolean shouldPauseGame() { return false; }

	private float x(int px) { return px * (float) width / client.width; }

	private float y(int py) { return height - (py + 1) * (float) height / client.height; }

	@Override public void render(int mx, int my, float delta) {
		page.mouseX = x(Mouse.getX());
		page.mouseY = y(Mouse.getY());
		GfxImpl g = new GfxImpl();
		Gfx t = Session.tape(g, true);
		if (!page.clear()) {
			if (client.world == null) {
				// the main menu's picture, always filling the window
				int w = Math.max(width, height * 2), h = w / 2;
				g.image("textures/title.png", (width - w) / 2, (height - h) / 2, w, h);
			}
			g.gradient(0, 0, width, height, 0x90101010, 0xB0101010);
		}
		page.paintBackground(t);
		page.paintForeground(t);
		g.end();
	}

	/** Minecraft's own numbers: 0 left, 1 right, 2 middle. */
	@Override public void handleMouse() {
		float x = x(Mouse.getEventX()), y = y(Mouse.getEventY());
		int b = Mouse.getEventButton(), wheel = Mouse.getEventDWheel();
		if (wheel != 0) page.onScroll(x, y, Math.signum(wheel));
		if (b < 0) return;
		if (Mouse.getEventButtonState()) page.onClick(x, y, b);
		else page.onRelease(x, y, b);
	}

	private static final int[][] CODES = {
		{Keyboard.KEY_ESCAPE, Key.Press.ESCAPE}, {Keyboard.KEY_BACK, Key.Press.BACKSPACE}, {Keyboard.KEY_RETURN, Key.Press.ENTER},
		{Keyboard.KEY_NUMPADENTER, Key.Press.ENTER}, {Keyboard.KEY_SPACE, Key.Press.SPACE}, {Keyboard.KEY_LEFT, Key.Press.LEFT},
		{Keyboard.KEY_RIGHT, Key.Press.RIGHT}, {Keyboard.KEY_DELETE, Key.Press.DELETE}, {Keyboard.KEY_COMMA, Key.Press.COMMA},
		{Keyboard.KEY_PERIOD, Key.Press.PERIOD}, {Keyboard.KEY_HOME, Key.Press.HOME}, {Keyboard.KEY_END, Key.Press.END}};

	@Override protected void keyPressed(char c, int key) {
		int code = 0;
		for (int[] k : CODES) if (k[0] == key) code = k[1];
		String name = Keyboard.getKeyName(key);
		if (code == 0 && name != null && name.length() == 1) code = name.charAt(0);
		// like in newer versions, a letter is both a key and text; pages sort out which one they want
		boolean used = key != 0 && page.onKey(new Key.Press(code, LegacyKey.name(key), hasControlDown()));
		if (c >= 32 && c != 127 && c != 167 && !hasControlDown()) page.onType(String.valueOf(c));
		else if (!used && code == Key.Press.ESCAPE) page.onClose();
	}
}
