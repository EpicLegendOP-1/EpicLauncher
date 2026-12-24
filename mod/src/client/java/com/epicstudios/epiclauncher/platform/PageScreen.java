package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.client.rewind.Session;
import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.client.Key;
import com.epicstudios.epiclauncher.client.Page;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Shows one of the client's own pages as a Minecraft screen. */
public final class PageScreen extends EpicScreen {
	public final Page page;

	public PageScreen(Page page) {
		super(Component.literal(page.title));
		this.page = page;
	}

	@Override
	protected void init() {
		page.width = width;
		page.height = height;
		page.windowW = Minecraft.getInstance().getWindow().getWidth();
		page.windowH = Minecraft.getInstance().getWindow().getHeight();
		page.init();
		RewindPlatform.typing(this, true);
	}

	@Override
	public void removed() {
		RewindPlatform.typing(this, false);
	}

	@Override
	protected boolean ownBackground() {
		return page.clear();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	protected void paintBackground(Gfx g) {
		page.mouseX = mouseX;
		page.mouseY = mouseY;
		page.paintBackground(Session.tape(g, true));
	}

	@Override
	protected void paintForeground(Gfx g) {
		page.paintForeground(Session.tape(g, false));
	}

	@Override
	protected boolean onClick(double x, double y, int button) {
		return page.onClick(x, y, button);
	}

	@Override
	protected boolean onRelease(double x, double y, int button) {
		return page.onRelease(x, y, button);
	}

	@Override
	protected boolean onScroll(double x, double y, double amount) {
		return page.onScroll(x, y, amount);
	}

	@Override
	protected boolean onType(String text) {
		return page.onType(text);
	}

	@Override
	protected boolean onKey(int key, InputConstants.Key full) {
		return page.onKey(press(key, full));
	}

	private static final int[][] CODES = {
		{InputConstants.KEY_ESCAPE, Key.Press.ESCAPE}, {InputConstants.KEY_BACKSPACE, Key.Press.BACKSPACE}, {InputConstants.KEY_RETURN, Key.Press.ENTER},
		{InputConstants.KEY_NUMPADENTER, Key.Press.ENTER}, {InputConstants.KEY_SPACE, Key.Press.SPACE}, {InputConstants.KEY_LEFT, Key.Press.LEFT},
		{InputConstants.KEY_RIGHT, Key.Press.RIGHT}, {InputConstants.KEY_DELETE, Key.Press.DELETE}, {InputConstants.KEY_COMMA, Key.Press.COMMA},
		{InputConstants.KEY_PERIOD, Key.Press.PERIOD}, {InputConstants.KEY_HOME, Key.Press.HOME}, {InputConstants.KEY_END, Key.Press.END}};

	private static Key.Press press(int key, InputConstants.Key full) {
		int code = 0;
		for (int[] c : CODES) if (c[0] == key) code = c[1];
		String name = full.getName();
		// names like "key.keyboard.k" are the same in every version, the numbers are not
		if (code == 0 && name.startsWith("key.keyboard.") && name.length() == 14) code = Character.toUpperCase(name.charAt(13));
		return new Key.Press(code, name, Api.ctrl());
	}

	@Override
	public void onFilesDrop(java.util.List<java.nio.file.Path> files) {
		page.onDrop(files);
	}

	@Override
	public void onClose() {
		page.onClose();
	}
}
