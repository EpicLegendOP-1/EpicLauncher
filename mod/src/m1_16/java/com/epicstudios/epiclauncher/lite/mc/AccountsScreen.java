package com.epicstudios.epiclauncher.lite.mc;

import com.epicstudios.epiclauncher.lite.AccountUi;
import com.epicstudios.epiclauncher.lite.Link;
import com.epicstudios.epiclauncher.lite.mc.mixin.ClientAccessor;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.TextComponent;

/** Shell screen that hosts the shared account switcher. */
public class AccountsScreen extends Screen implements AccountUi.Host {
	private final Screen parent;
	private final AccountUi ui;

	public AccountsScreen(Screen parent) {
		super(new TextComponent("Accounts"));
		this.parent = parent;
		this.ui = new AccountUi(this);
	}

	@Override public void render(PoseStack pose, int mx, int my, float delta) {
		renderBackground(pose);
		ui.paint(new DrawImpl(pose), mx, my);
	}

	@Override public boolean mouseClicked(double mx, double my, int button) {
		return button == 0 && ui.click((int) mx, (int) my);
	}

	@Override public boolean keyPressed(int key, int scan, int mods) {
		if (key == 256) return ui.key(AccountUi.KEY_ESCAPE);
		if (key == 259) return ui.key(AccountUi.KEY_BACKSPACE);
		if (key == 257 || key == 335) return ui.key(AccountUi.KEY_ENTER);
		return false;
	}

	@Override public boolean charTyped(char c, int mods) { return ui.type(c); }

	@Override public String playerName() { return Minecraft.getInstance().getUser().getName(); }

	@Override public String playerUuid() { return Minecraft.getInstance().getUser().getUuid(); }

	@Override public void apply(Link.Creds c) {
		User u = new User(c.name, c.uuid.replace("-", ""), c.microsoft() ? c.accessToken : "0", c.microsoft() ? "msa" : "legacy");
		((ClientAccessor) Minecraft.getInstance()).epic$setUser(u);
	}

	@Override public void close() { Minecraft.getInstance().setScreen(parent); }

	@Override public void onClose() { close(); }

	@Override public void onMain(Runnable r) { Minecraft.getInstance().execute(r); }
}
