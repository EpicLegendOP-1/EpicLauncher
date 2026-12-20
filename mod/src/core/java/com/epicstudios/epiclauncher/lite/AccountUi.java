package com.epicstudios.epiclauncher.lite;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * The in-game account switcher for older Minecraft versions, drawn and handled without any
 * Minecraft widgets so the same code runs on 1.8.9 through 1.19. A tiny per-version screen
 * forwards drawing, clicks and keys here. Offline accounts follow the launcher's rule:
 * a Microsoft account that owns Minecraft has to be added first (the launcher enforces it).
 */
public final class AccountUi {
	public interface Host {
		String playerName();
		String playerUuid();
		/** Switches the running game to these credentials. */
		void apply(Link.Creds c) throws Exception;
		void close();
		void onMain(Runnable r);
	}

	public static final int KEY_BACKSPACE = 1, KEY_ENTER = 2, KEY_ESCAPE = 3;

	private static final int PANEL_W = 300, ROW_H = 24, MAX_ROWS = 6;

	private interface Action { void run(); }

	private static final class Btn {
		final int x, y, w, h;
		final String label;
		final boolean active;
		final Action action;
		Btn(int x, int y, int w, int h, String label, boolean active, Action action) {
			this.x = x; this.y = y; this.w = w; this.h = h; this.label = label; this.active = active; this.action = action;
		}
		boolean hit(int mx, int my) { return mx >= x && my >= y && mx < x + w && my < y + h; }
		void hitPaint(Draw g, int mx, int my) { g.button(x, y, w, h, label, hit(mx, my), active); }
	}

	private final Host host;
	private Link.Accounts accounts;
	private String status = "Loading accounts...";
	private int statusColor = Colors.MUTED;
	private boolean busy = true;
	private boolean addingOffline;
	private String offlineName = "";
	private int scroll;
	private final List<Btn> buttons = new ArrayList<Btn>();

	public AccountUi(Host host) {
		this.host = host;
		run(Link.accounts(), new Done<Link.Accounts>() { public void ok(Link.Accounts l) { accounts = l; setStatus(null, Colors.MUTED); } });
	}

	private interface Done<T> { void ok(T v); }

	private <T> void run(CompletableFuture<T> f, final Done<T> ok) {
		busy = true;
		f.whenComplete((v, err) -> host.onMain(() -> {
			busy = false;
			if (err != null) {
				Throwable c = err.getCause() != null ? err.getCause() : err;
				setStatus(c.getMessage() == null ? "Something went wrong." : c.getMessage(), Colors.RED);
			} else {
				ok.ok(v);
			}
		}));
	}

	private void setStatus(String s, int c) { status = s; statusColor = c; }

	private static String plain(String id) { return id == null ? "" : id.replace("-", "").toLowerCase(); }

	private boolean isCurrent(Link.Account a) { return plain(host.playerUuid()).equals(plain(a.id)); }

	public void paint(Draw g, int mx, int my) {
		buttons.clear();
		int w = g.width(), h = g.height();
		g.fill(0, 0, w, h, 0xB00A0B0F);
		int cx = w / 2, left = cx - PANEL_W / 2 + 10, inner = PANEL_W - 20;
		List<Link.Account> list = accounts == null ? new ArrayList<Link.Account>() : accounts.list;
		int rows = Math.min(MAX_ROWS, Math.max(1, list.size()));
		int contentH = 34 + rows * ROW_H + 8 + 22 + (addingOffline ? 24 : 0) + 30;
		int top = Math.max(8, h / 2 - contentH / 2), bottom = top + contentH;
		int x0 = cx - PANEL_W / 2, x1 = cx + PANEL_W / 2;
		g.panel(x0, top, x1, bottom);
		g.accentBar(x0 + 1, top + 1, x1 - 1, top + 3);
		g.logo(x0 + 10, top + 9, 14, 14);
		g.text("Accounts", x0 + 30, top + 12, Colors.TEXT, true);
		String who = "Playing as " + host.playerName();
		g.text(who, x1 - 10 - g.textWidth(who), top + 12, Colors.MUTED, false);

		int y = top + 34;
		scroll = Math.max(0, Math.min(scroll, list.size() - MAX_ROWS));
		for (int i = scroll; i < Math.min(list.size(), scroll + MAX_ROWS); i++) {
			final Link.Account a = list.get(i);
			boolean cur = isCurrent(a);
			String label = (cur ? "\u2714 " : "") + a.name + "  " + (a.microsoft() ? "Microsoft" : "Offline");
			buttons.add(new Btn(left, y, inner - 24, 20, label, !busy && !cur, () -> switchTo(a)));
			buttons.add(new Btn(left + inner - 20, y, 20, 20, "x", !busy && !cur, () -> remove(a)));
			y += ROW_H;
		}
		if (list.isEmpty()) {
			g.centeredText(Link.available() ? (accounts == null ? "" : "No accounts in Epic Launcher yet.") : "Start Minecraft from Epic Launcher to switch accounts.",
				cx, y + 6, Link.available() ? Colors.MUTED : Colors.ORANGE);
			y += ROW_H;
		}
		if (list.size() > MAX_ROWS) {
			buttons.add(new Btn(left + inner + 4, top + 34, 14, 14, "^", scroll > 0, () -> scroll--));
			buttons.add(new Btn(left + inner + 4, y - ROW_H + 6, 14, 14, "v", scroll < list.size() - MAX_ROWS, () -> scroll++));
		}
		y += 8;
		boolean bridge = Link.available();
		int half = (inner - 4) / 2;
		buttons.add(new Btn(left, y, half, 20, "+ Microsoft account", bridge && !busy, this::addMicrosoft));
		final boolean canOffline = accounts != null && accounts.hasMicrosoft();
		buttons.add(new Btn(left + half + 4, y, half, 20, "+ Offline account", bridge && !busy && canOffline, () -> addingOffline = !addingOffline));
		y += 22;
		if (addingOffline && canOffline) {
			int fw = inner - 64;
			g.fill(left, y + 2, left + fw, y + 22, 0xFF0B0C10);
			g.fill(left, y + 21, left + fw, y + 22, Colors.PURPLE);
			boolean caret = (System.currentTimeMillis() / 500) % 2 == 0;
			if (offlineName.isEmpty()) g.text("Player name", left + 5, y + 8, 0xFF5A606B, false);
			g.text(offlineName + (caret ? "_" : ""), left + 5, y + 8, Colors.TEXT, false);
			buttons.add(new Btn(left + inner - 60, y + 2, 60, 20, "Add", !busy, this::addOffline));
			y += 24;
		}
		buttons.add(new Btn(cx - 50, bottom - 26, 100, 20, "Done", true, host::close));

		for (Btn b : buttons) b.hitPaint(g, mx, my);
		if (!canOffline && bridge && accounts != null && status == null) {
			g.centeredText("Offline accounts need a Microsoft account that owns Minecraft first.", cx, bottom + 6, Colors.MUTED);
		} else if (status != null) {
			g.centeredText(status, cx, bottom + 6, statusColor);
		}
	}

	public boolean click(int mx, int my) {
		for (Btn b : new ArrayList<Btn>(buttons)) {
			if (b.active && b.hit(mx, my)) { b.action.run(); return true; }
		}
		return false;
	}

	/** Returns true when the key was used. */
	public boolean key(int key) {
		if (key == KEY_ESCAPE) { host.close(); return true; }
		if (!addingOffline) return false;
		if (key == KEY_BACKSPACE) { if (!offlineName.isEmpty()) offlineName = offlineName.substring(0, offlineName.length() - 1); return true; }
		if (key == KEY_ENTER) { addOffline(); return true; }
		return false;
	}

	public boolean type(char c) {
		if (!addingOffline) return false;
		if ((Character.isLetterOrDigit(c) || c == '_') && c < 128 && offlineName.length() < 16) { offlineName += c; return true; }
		return false;
	}

	private void switchTo(final Link.Account a) {
		setStatus("Signing in as " + a.name + "...", Colors.MUTED);
		run(Link.use(a.id), c -> {
			try {
				host.apply(c);
				setStatus("You are now playing as " + c.name + ".", Colors.GREEN);
			} catch (Throwable e) {
				setStatus("Could not switch: " + e, Colors.RED);
			}
			run(Link.accounts(), l -> accounts = l);
		});
	}

	private void addMicrosoft() {
		setStatus("Finish signing in in the Microsoft window that opened.", Colors.PURPLE_LIGHT);
		run(Link.addMicrosoft(), l -> { accounts = l; setStatus("Microsoft account added. Click it to play as it.", Colors.GREEN); });
	}

	private void addOffline() {
		final String n = offlineName.trim();
		if (!n.matches("[A-Za-z0-9_]{3,16}")) { setStatus("Names are 3 to 16 letters, numbers or underscores.", Colors.RED); return; }
		run(Link.addOffline(n), l -> {
			accounts = l; addingOffline = false; offlineName = "";
			setStatus("Offline account " + n + " added. Click it to play as it.", Colors.GREEN);
		});
	}

	private void remove(final Link.Account a) {
		run(Link.remove(a.id), l -> { accounts = l; setStatus("Removed " + a.name + ".", Colors.MUTED); });
	}
}
