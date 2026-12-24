package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.client.Key;
import com.epicstudios.epiclauncher.client.Page;
import com.epicstudios.epiclauncher.client.rewind.Session;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.TextComponent;
import org.lwjgl.glfw.GLFW;

/** Shows one of the client's own pages as a Minecraft screen. */
public final class PageScreen extends Screen {
	public final Page page;

	public PageScreen(Page page) {
		super(new TextComponent(page.title));
		this.page = page;
	}

	@Override
	protected void init() {
		page.width = width;
		page.height = height;
		page.windowW = minecraft.getWindow().getWidth();
		page.windowH = minecraft.getWindow().getHeight();
		page.init();
		minecraft.keyboardHandler.setSendRepeatsToGui(true);
	}

	@Override public void removed() { minecraft.keyboardHandler.setSendRepeatsToGui(false); }

	@Override public boolean isPauseScreen() { return false; }

	@Override
	public void render(PoseStack pose, int mx, int my, float delta) {
		page.mouseX = Game16.mouseX();
		page.mouseY = Game16.mouseY();
		GfxImpl g = new GfxImpl();
		if (!page.clear()) {
			if (minecraft.level == null) {
				// the main menu's picture, always filling the window
				int w = Math.max(width, height * 2), h = w / 2;
				g.image("textures/title.png", (width - w) / 2, (height - h) / 2, w, h);
			}
			g.gradient(0, 0, width, height, 0x90101010, 0xB0101010);
		}
		Gfx t = Session.tape(g, true);
		page.paintBackground(t);
		page.paintForeground(t);
		g.end();
	}

	/** Minecraft's own numbers: 0 left, 1 right, 2 middle. */
	@Override public boolean mouseClicked(double x, double y, int button) { return page.onClick(x, y, button); }

	@Override public boolean mouseReleased(double x, double y, int button) { return page.onRelease(x, y, button); }

	@Override public boolean mouseScrolled(double x, double y, double amount) { return page.onScroll(x, y, amount); }

	@Override public boolean charTyped(char c, int modifiers) { return SharedConstants.isAllowedChatCharacter(c) && page.onType(String.valueOf(c)); }

	@Override
	public boolean keyPressed(int key, int scan, int modifiers) {
		return page.onKey(press(key, InputConstants.getKey(key, scan))) || super.keyPressed(key, scan, modifiers);
	}

	private static final int[][] CODES = {
		{GLFW.GLFW_KEY_ESCAPE, Key.Press.ESCAPE}, {GLFW.GLFW_KEY_BACKSPACE, Key.Press.BACKSPACE}, {GLFW.GLFW_KEY_ENTER, Key.Press.ENTER},
		{GLFW.GLFW_KEY_KP_ENTER, Key.Press.ENTER}, {GLFW.GLFW_KEY_SPACE, Key.Press.SPACE}, {GLFW.GLFW_KEY_LEFT, Key.Press.LEFT},
		{GLFW.GLFW_KEY_RIGHT, Key.Press.RIGHT}, {GLFW.GLFW_KEY_DELETE, Key.Press.DELETE}, {GLFW.GLFW_KEY_COMMA, Key.Press.COMMA},
		{GLFW.GLFW_KEY_PERIOD, Key.Press.PERIOD}, {GLFW.GLFW_KEY_HOME, Key.Press.HOME}, {GLFW.GLFW_KEY_END, Key.Press.END}};

	private static Key.Press press(int key, InputConstants.Key full) {
		int code = 0;
		for (int[] c : CODES) if (c[0] == key) code = c[1];
		String name = full.getName();
		if (code == 0 && name.startsWith("key.keyboard.") && name.length() == 14) code = Character.toUpperCase(name.charAt(13));
		return new Key.Press(code, name, hasControlDown());
	}

	@Override public void onFilesDrop(java.util.List<java.nio.file.Path> files) { page.onDrop(files); }

	@Override public void onClose() { page.onClose(); }
}
