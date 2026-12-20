package com.epicstudios.epiclauncher.ui;

import com.epicstudios.epiclauncher.Bridge;
import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.Sessions;
import com.epicstudios.epiclauncher.Theme;
import com.epicstudios.epiclauncher.platform.EpicScreen;
import com.epicstudios.epiclauncher.platform.Platform;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * In-game account switcher. Accounts live in Epic Launcher; this screen lists them,
 * switches the running game to one, and asks the launcher to add or remove accounts.
 * Offline accounts follow the launcher's rule: they need a Microsoft account that owns
 * Minecraft to be added first (the launcher checks this, the button only mirrors it).
 */
public class AccountScreen extends EpicScreen {
	private static final int PANEL_W = 300;
	private static final int ROW_H = 24;
	private static final int MAX_ROWS = 6;

	private final Screen parent;
	private Bridge.AccountList list;
	private String status = "Loading accounts...";
	private int statusColor = Theme.MUTED;
	private boolean busy = true;
	private boolean addingOffline;
	private String offlineName = "";
	private int scroll;
	private int panelTop, panelBottom;

	public AccountScreen(Screen parent) {
		super(Component.literal("Accounts"));
		this.parent = parent;
		run(Bridge.accounts(), l -> {
			list = l;
			setStatus(null, Theme.MUTED);
		});
	}

	private <T> void run(CompletableFuture<T> f, java.util.function.Consumer<T> ok) {
		busy = true;
		f.whenComplete((v, err) -> Minecraft.getInstance().execute(() -> {
			busy = false;
			if (err != null) {
				Throwable c = err.getCause() != null ? err.getCause() : err;
				setStatus(c.getMessage() == null ? "Something went wrong." : c.getMessage(), Theme.RED);
			} else {
				ok.accept(v);
			}
			if (Platform.screen() == this) rebuildWidgets();
		}));
	}

	private void setStatus(String s, int color) {
		status = s;
		statusColor = color;
	}

	private static String plainId(String id) {
		return id == null ? "" : id.replace("-", "").toLowerCase();
	}

	private boolean isCurrent(Bridge.Account a) {
		Minecraft mc = Minecraft.getInstance();
		return plainId(mc.getUser().getProfileId().toString()).equals(plainId(a.id()));
	}

	@Override
	protected void init() {
		int cx = width / 2;
		int left = cx - PANEL_W / 2 + 10;
		int inner = PANEL_W - 20;
		List<Bridge.Account> accounts = list == null ? List.of() : list.accounts();
		int rows = Math.min(MAX_ROWS, Math.max(1, accounts.size()));
		int contentH = 34 + rows * ROW_H + 8 + 22 + (addingOffline ? 24 : 0) + 30;
		panelTop = Math.max(8, height / 2 - contentH / 2);
		panelBottom = panelTop + contentH;
		int y = panelTop + 34;

		scroll = Math.max(0, Math.min(scroll, accounts.size() - MAX_ROWS));
		for (int i = scroll; i < Math.min(accounts.size(), scroll + MAX_ROWS); i++) {
			Bridge.Account a = accounts.get(i);
			boolean cur = isCurrent(a);
			Component label = Component.literal(cur ? "\u2714 " : "")
				.append(Component.literal(a.name()).withStyle(cur ? ChatFormatting.GREEN : ChatFormatting.WHITE))
				.append(Component.literal(a.microsoft() ? "  Microsoft" : "  Offline").withStyle(ChatFormatting.GRAY));
			Button use = Button.builder(label, b -> switchTo(a))
				.bounds(left, y, inner - 24, 20)
				.tooltip(Tooltip.create(Component.literal(cur ? "You are playing as " + a.name() : "Play as " + a.name())))
				.build();
			use.active = !busy && !cur;
			add(use);
			Button del = Button.builder(Component.literal("\u00d7"), b -> removeAccount(a))
				.bounds(left + inner - 20, y, 20, 20)
				.tooltip(Tooltip.create(Component.literal("Remove " + a.name() + " from Epic Launcher")))
				.build();
			del.active = !busy && !cur;
			add(del);
			y += ROW_H;
		}
		if (accounts.isEmpty()) y += ROW_H;
		if (accounts.size() > MAX_ROWS) {
			Button up = Button.builder(Component.literal("\u25b2"), b -> { scroll--; rebuildWidgets(); }).bounds(left + inner + 4, panelTop + 34, 14, 14).build();
			up.active = scroll > 0;
			add(up);
			Button down = Button.builder(Component.literal("\u25bc"), b -> { scroll++; rebuildWidgets(); }).bounds(left + inner + 4, y - ROW_H + 6, 14, 14).build();
			down.active = scroll < accounts.size() - MAX_ROWS;
			add(down);
		}
		y += 8;

		boolean bridge = Bridge.available();
		int half = (inner - 4) / 2;
		Button ms = Button.builder(Component.literal("+ Microsoft account"), b -> addMicrosoft())
			.bounds(left, y, half, 20).build();
		ms.active = bridge && !busy;
		add(ms);
		boolean canOffline = list != null && list.hasMicrosoft();
		Button off = Button.builder(Component.literal("+ Offline account"), b -> {
			addingOffline = !addingOffline;
			rebuildWidgets();
		}).bounds(left + half + 4, y, half, 20)
			.tooltip(Tooltip.create(Component.literal(canOffline
				? "Add a name to play offline with."
				: "Add a Microsoft account that owns Minecraft first. Offline accounts are for playing without internet.")))
			.build();
		off.active = bridge && !busy && canOffline;
		add(off);
		y += 22;

		if (addingOffline && canOffline) {
			EditBox name = new EditBox(font, left, y + 2, inner - 64, 20, Component.literal("Offline name"));
			name.setMaxLength(16);
			name.setHint(Component.literal("Player name").withStyle(ChatFormatting.DARK_GRAY));
			name.setValue(offlineName);
			name.setResponder(v -> offlineName = v);
			add(name);
			setFocused(name);
			Button ok = Button.builder(Component.literal("Add"), b -> addOffline())
				.bounds(left + inner - 60, y + 2, 60, 20).build();
			ok.active = !busy;
			add(ok);
			y += 24;
		}

		add(Button.builder(Component.literal("Done"), b -> onClose())
			.bounds(cx - 50, panelBottom - 26, 100, 20).build());
	}

	private void switchTo(Bridge.Account a) {
		setStatus("Signing in as " + a.name() + "...", Theme.MUTED);
		rebuildWidgets();
		run(Bridge.use(a.id()), creds -> {
			Sessions.apply(Minecraft.getInstance(), creds);
			setStatus("You are now playing as " + creds.name() + ".", Theme.GREEN);
			run(Bridge.accounts(), l -> list = l);
		});
	}

	private void addMicrosoft() {
		setStatus("Finish signing in in the Microsoft window that opened.", Theme.PURPLE_LIGHT);
		rebuildWidgets();
		run(Bridge.addMicrosoft(), l -> {
			list = l;
			setStatus("Microsoft account added. Click it to play as it.", Theme.GREEN);
		});
	}

	private void addOffline() {
		String n = offlineName.trim();
		if (!n.matches("[A-Za-z0-9_]{3,16}")) {
			setStatus("Names are 3 to 16 letters, numbers or underscores.", Theme.RED);
			rebuildWidgets();
			return;
		}
		run(Bridge.addOffline(n), l -> {
			list = l;
			addingOffline = false;
			offlineName = "";
			setStatus("Offline account " + n + " added. Click it to play as it.", Theme.GREEN);
		});
	}

	private void removeAccount(Bridge.Account a) {
		run(Bridge.remove(a.id()), l -> {
			list = l;
			setStatus("Removed " + a.name() + ".", Theme.MUTED);
		});
	}

	@Override
	public void onClose() {
		Platform.setScreen(parent);
	}

	@Override
	protected void paintBackground(Gfx g) {
		int cx = width / 2;
		int x0 = cx - PANEL_W / 2, x1 = cx + PANEL_W / 2;
		g.panel(x0, panelTop, x1, panelBottom);
		g.accentBar(x0 + 1, panelTop + 1, x1 - 1, panelTop + 3);
	}

	@Override
	protected void paintForeground(Gfx g) {
		int cx = width / 2;
		int x0 = cx - PANEL_W / 2;
		g.image("textures/logo.png", x0 + 10, panelTop + 9, 14, 14);
		g.text("Accounts", x0 + 30, panelTop + 12, Theme.TEXT, true);
		String who = "Playing as " + Minecraft.getInstance().getUser().getName();
		g.text(who, x0 + PANEL_W - 10 - g.textWidth(who), panelTop + 12, Theme.MUTED, false);
		if (list != null && list.accounts().isEmpty()) {
			g.centeredText("No accounts in Epic Launcher yet.", cx, panelTop + 34 + 6, Theme.MUTED);
		}
		if (!Bridge.available()) {
			g.centeredText("Start Minecraft from Epic Launcher to switch accounts.", cx, panelTop + 34 + 6, Theme.ORANGE);
		} else if (status != null) {
			g.centeredText(status, cx, panelBottom + 6, statusColor);
		}
	}
}
