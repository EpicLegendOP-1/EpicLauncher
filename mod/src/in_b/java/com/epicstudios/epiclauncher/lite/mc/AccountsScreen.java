package com.epicstudios.epiclauncher.lite.mc;

import com.epicstudios.epiclauncher.lite.AccountUi;
import com.epicstudios.epiclauncher.lite.Link;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Shell screen that hosts the shared account switcher. */
@SuppressWarnings("unused")
public class AccountsScreen extends Screen implements AccountUi.Host {
	private final Screen parent;
	private final AccountUi ui;

	public AccountsScreen(Screen parent) {
		super(Compat.text("Accounts"));
		this.parent = parent;
		this.ui = new AccountUi(this);
	}

	@Override public void render(GuiGraphics pose, int mx, int my, float delta) {
		if (Ops.MANUAL_BACKGROUND) renderBackground(pose, mx, my, delta);
		ui.paint(new DrawImpl(pose), mx, my);
	}

	@Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent e, boolean doubleClick) {
		return e.button() == 0 && ui.click((int) e.x(), (int) e.y());
	}

	@Override public boolean keyPressed(net.minecraft.client.input.KeyEvent e) {
		int key = e.key();
		if (key == 256) return ui.key(AccountUi.KEY_ESCAPE);
		if (key == 259) return ui.key(AccountUi.KEY_BACKSPACE);
		if (key == 257 || key == 335) return ui.key(AccountUi.KEY_ENTER);
		return false;
	}

	@Override public boolean charTyped(net.minecraft.client.input.CharacterEvent e) {
		return Character.isBmpCodePoint(e.codepoint()) && ui.type((char) e.codepoint());
	}

	@Override public String playerName() { return Minecraft.getInstance().getUser().getName(); }

	@Override public String playerUuid() { return Compat.uuid(); }

	@Override public void apply(Link.Creds c) throws Exception { Compat.apply(c); }

	@Override public void close() { Minecraft.getInstance().setScreen(parent); }

	@Override public void onClose() { close(); }

	@Override public void onMain(Runnable r) { Minecraft.getInstance().execute(r); }
}
