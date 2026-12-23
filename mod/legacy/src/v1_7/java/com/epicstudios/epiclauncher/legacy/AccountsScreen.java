package com.epicstudios.epiclauncher.legacy;

import com.epicstudios.epiclauncher.lite.AccountUi;
import com.epicstudios.epiclauncher.lite.Link;
import com.epicstudios.epiclauncher.legacy.mixin.ClientAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.Session;

/** Shell screen that hosts the shared account switcher on 1.7.10. */
public class AccountsScreen extends Screen implements AccountUi.Host {
	private final Screen parent;
	private final AccountUi ui;

	public AccountsScreen(Screen parent) {
		this.parent = parent;
		this.ui = new AccountUi(this);
	}

	@Override public void render(int mx, int my, float delta) {
		renderBackground();
		ui.paint(new DrawImpl(width, height), mx, my);
	}

	@Override protected void mouseClicked(int mx, int my, int button) {
		if (button == 0) ui.click(mx, my);
	}

	@Override protected void keyPressed(char c, int code) {
		if (code == 1) ui.key(AccountUi.KEY_ESCAPE);
		else if (code == 14) ui.key(AccountUi.KEY_BACKSPACE);
		else if (code == 28 || code == 156) ui.key(AccountUi.KEY_ENTER);
		else ui.type(c);
	}

	@Override public String playerName() { return MinecraftClient.getInstance().getSession().getUsername(); }

	@Override public String playerUuid() { return MinecraftClient.getInstance().getSession().getUuid(); }

	@Override public void apply(Link.Creds c) {
		Session s = new Session(c.name, c.uuid.replace("-", ""), c.microsoft() ? c.accessToken : "0", c.microsoft() ? "mojang" : "legacy");
		((ClientAccessor) MinecraftClient.getInstance()).epic$setSession(s);
	}

	@Override public void close() { MinecraftClient.getInstance().setScreen(parent); }

	@Override public void onMain(Runnable r) { MinecraftClient.getInstance().method_6635(r); }
}
