package com.epicstudios.epiclauncher.client.ui;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.Theme;
import com.epicstudios.epiclauncher.client.Friends;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Key;
import com.epicstudios.epiclauncher.client.Style;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.Map;

/** For the maker of Epic Client: everyone who is on a server right now, with a button that makes their game leave it. */
public class KickPage extends Canvas {
	private static final int W = 320, H = 250, X0 = 10, X1 = W - 10, TOP = 58, ROW = 30;
	/** How long "Sent" shows after a click. The button stays, so the same player can be kicked again right away. */
	private static final long SENT_MS = 3_000;

	private final Object parent;
	/** Told to the player who is kicked next; stays for the ones after. */
	private static String reason = "";
	private static final Map<String, Long> kicked = new HashMap<String, Long>();
	private boolean typing;

	public KickPage(Object parent) {
		super("Kick", W, H);
		this.parent = parent;
		Friends.clearProblem();
	}

	@Override
	protected void paint(Gfx g) {
		Friends.lookAtPlayers();
		clearHits();
		g.round(-1, -1, W + 1, H + 1, Theme.alpha(Style.accent(), 0x50));
		g.round(0, 0, W, H, Style.bg());
		iconButton(g, "arrow-left", X0 - 2, 7, 16, 16, Theme.TEXT);
		hit(X0 - 2, 7, X0 + 14, 23, b -> onClose());
		g.text("Kick a player", X0 + 20, 12, 0xFFFFFFFF, false);
		g.fill(1, 29, W - 1, 30, 0x28FFFFFF);
		JsonObject s = Friends.state();
		if (!Friends.maker()) {
			g.centeredText(s == null ? "Epic Client is not running." : "Only for the maker of Epic Client.", W / 2, 120, Theme.MUTED);
			return;
		}
		field(g);
		scrollArea(TOP, H - 22, W - 13);
		g.clip(0, viewTop, W, viewBottom);
		int y = TOP - Math.round(scroll), start = y;
		for (JsonElement e : Friends.list("players")) y = player(g, e.getAsJsonObject(), y);
		if (y == start) g.text(Friends.yes(s, "playersKnown") ? "Nobody is on a server right now." : "Loading...", X0 + 4, y + 8, Theme.MUTED, false);
		contentH = y - start;
		g.endClip();
		scrollBar(g);
		String bad = Friends.problem() != null ? Friends.problem() : Friends.text(s, "playersProblem");
		g.text(g.fit(bad != null ? bad : "Their game leaves within half a minute. They can join again.", X1 - X0), X0, H - 15, bad != null ? 0xFFFCA5A5 : Theme.MUTED, false);
	}

	private void field(Gfx g) {
		int y = 36;
		g.round(X0, y, X1, y + 16, 0xFF12141A);
		g.roundLine(X0, y, X1, y + 16, typing ? Style.accent() : Theme.LINE);
		boolean hint = reason.isEmpty() && !typing;
		String v = typing && System.currentTimeMillis() / 500 % 2 == 0 ? reason + "_" : reason;
		while (g.textWidth(v) > X1 - X0 - 12) v = v.substring(1);
		g.text(hint ? "Reason, they see it (you can leave this empty)" : v, X0 + 6, y + 4, hint ? 0xFF6B7280 : Theme.TEXT, false);
		hit(X0, y, X1, y + 16, b -> typing = true);
	}

	private int player(Gfx g, final JsonObject p, int y) {
		int next = y + ROW, right = W - 16;
		if (y > viewBottom || next < viewTop) return next;
		final String id = Friends.text(p, "id"), server = Friends.text(p, "server");
		Long at = kicked.get(id);
		boolean sent = at != null && System.currentTimeMillis() - at < SENT_MS, can = Friends.yes(p, "can");
		g.round(X0, y, right, y + ROW - 3, inView() && over(X0, y, right, y + ROW - 3) ? Style.cardHover() : Style.card());
		int r = right - 5;
		if (can) {
			button(g, "Kick", r - 40, y + 6, 40, 15, true);
			hitIn(r - 40, y + 6, r, y + 21, b -> {
				kicked.put(id, System.currentTimeMillis());
				JsonObject o = new JsonObject();
				o.addProperty("id", id);
				o.addProperty("text", reason.trim());
				Friends.send("kickout", o);
			});
			r -= 46;
			if (sent) {
				g.text("Sent", r - g.textWidth("Sent"), y + 10, Theme.MUTED, false);
				r -= g.textWidth("Sent") + 6;
			}
		} else {
			String t = "Has " + Friends.text(p, "version") + ", needs 1.5.2";
			g.text(t, r - g.textWidth(t), y + 10, Theme.MUTED, false);
			r -= g.textWidth(t) + 6;
		}
		g.text(g.fit(Friends.text(p, "name") + ("msa".equals(Friends.text(p, "type")) ? "" : " (local)"), r - X0 - 10), X0 + 8, y + 5, 0xFFFFFFFF, false);
		g.text(g.fit(server == null ? "Server not known" : server, r - X0 - 10), X0 + 8, y + 15, Theme.GREEN, false);
		return next;
	}

	@Override
	public boolean onClick(double x, double y, int button) {
		typing = false;
		return clickAt(canvasX(x), canvasY(y), button);
	}

	@Override
	public boolean onKey(Key.Press p) {
		if (!typing) {
			if (Friends.kickKey() == null || !Friends.kickKey().matches(p)) return false;
			onClose();
			return true;
		}
		if (p.code == Key.Press.BACKSPACE && !reason.isEmpty()) reason = reason.substring(0, reason.offsetByCodePoints(reason.length(), -1));
		else if (p.code == Key.Press.ENTER || p.code == Key.Press.ESCAPE) typing = false;
		return true;
	}

	@Override
	public boolean onType(String text) {
		if (typing && reason.length() < 200) reason += text;
		return typing;
	}

	@Override
	public void onClose() { Game.I.show(parent); }
}
