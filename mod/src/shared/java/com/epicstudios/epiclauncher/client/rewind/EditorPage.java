package com.epicstudios.epiclauncher.client.rewind;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.Theme;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.HudModule;
import com.epicstudios.epiclauncher.client.Key;
import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.Style;
import com.epicstudios.epiclauncher.client.ui.Canvas;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

/** The Epic Rewind editor: the replay fills the screen, with tools and a timeline at the bottom. */
public class EditorPage extends Canvas {
	private static final int PANEL = 98, TOOLS = 21, LINE = 48;
	private static final float[] SPEEDS = {0.1f, 0.25f, 0.5f, 0.75f, 1, 1.5f, 2, 4, 8};
	private static final String[] MODE_ICONS = {"user", "footprints", "orbit", "plane"};
	private static final String[] MODE_TIPS = {"See what you saw", "Follow behind the player", "Fly around the player", "Fly anywhere: WASD, Space, Shift and drag to look"};

	private final Object parent;
	private final Recording recording;
	private final Recording.Clip clip;
	private Playback replay;
	private String failed;

	/** The part of the video the timeline shows, in ticks of the finished video. */
	private double viewStart, viewLen = 100;
	// at most one of these is selected
	private Project.Part part;
	private Project.Key key;
	private Project.Title title;
	private boolean typing;
	private long titleMade;
	/** The open box: nothing, speed, look, export or keys. */
	private static final int NONE = 0, SPEED = 1, LOOK = 2, EXPORT = 3, HELP = 4, MODS = 5, SHADERS = 6;
	private int box;
	private double scrub = -1;
	private static final int PLAYHEAD = 1, PART_START = 2, PART_END = 3, KEYFRAME = 4, TITLE_START = 5, TITLE_END = 6, TITLE = 7, CAMERA = 8;
	private int dragging;
	private double dragFrom, dragValue;
	private double lastX, lastY;
	private Exporter export;
	private String message;
	private long messageUntil;
	/** Minecraft's loading screen hid the message, so it is shown again. */
	private boolean covered;
	/** True while the tools are hidden, to watch the video in full. */
	private boolean watching;
	private long lastMove;
	private float movedX, movedY;
	private final Deque<String> undo = new ArrayDeque<String>(), redo = new ArrayDeque<String>();
	private String now;

	private EditorPage(Object parent, Recording recording, Recording.Clip clip) {
		super("Epic Rewind", 480, 270);
		this.parent = parent;
		this.recording = recording;
		this.clip = clip;
	}

	/** Leaves the menu and starts the replay. "clip" is null for the whole recording. */
	public static void open(Object parent, Recording r, Recording.Clip clip) {
		EditorPage s = new EditorPage(parent, r, clip);
		Game.I.show(s);
		Throwable problem;
		try {
			Playback p = Rewind.I.open(r, Project.load(r, clip));
			p.start(s);
			s.replay = p;
			s.now = p.project.json();
			s.fitAll();
			return;
		} catch (IOException e) {
			problem = e;
		} catch (RuntimeException e) {
			problem = e;
		} catch (Error e) { // also when there is not enough memory
			problem = e;
		}
		Game.I.warn("Epic Rewind could not open " + r.dir, problem);
		s.failed = Playback.reason(problem);
		Game.I.show(s);
	}

	/** The empty world at the start was left out; that is no edit of the player. */
	void trimmed() {
		now = replay.project.json();
		fitAll();
	}

	/** The replay had to stop. */
	void fail(String why) {
		replay = null;
		export = null;
		failed = why;
	}

	private Project project() {
		return replay.project;
	}

	/** The moment under the playhead, in ticks of the finished video. */
	private double at() {
		return scrub >= 0 ? scrub : project().toVideo(replay.position());
	}

	/** Zooms the timeline out to the whole video. */
	private void fitAll() {
		viewStart = 0;
		viewLen = Math.max(20, project().length() * 1.04);
	}

	private void zoom(double factor, double around) {
		double k = (around - viewStart) / viewLen;
		viewLen = clamp(viewLen * factor, 20, Math.max(40, project().length() * 1.3));
		viewStart = Math.max(0, Math.min(around - k * viewLen, Math.max(0, project().length() * 1.04 - viewLen)));
	}

	private static double clamp(double v, double a, double b) {
		return Math.max(a, Math.min(b, v));
	}

	@Override
	public boolean clear() {
		return true;
	}

	@Override
	public void init() {
		float gui = windowW / (float) Math.max(1, width);
		int k = (int) Math.max(1, Math.min(windowW / 480f, windowH / 270f));
		s = Math.min(k / gui, Math.min(width / 480f, height / 210f));
		cw = (int) (width / s);
		ch = (int) (height / s);
		ox = oy = 0;
	}

	@Override
	protected float appear() {
		return 1;
	}

	@Override
	public void paintBackground(Gfx g) {
		if (replay == null || export != null && !export.drawing() || !replay.ready() && !(export != null && Exporter.running() != null)) g.fill(0, 0, width, height, 0xFF101018);
	}

	@Override
	protected void paint(Gfx g) {
		clearHits();
		if (replay == null) {
			g.centeredText(g.fit(failed == null ? "Opening..." : failed, cw - 20), cw / 2, ch / 2 - 10, 0xFFFFFFFF);
			btn(g, "Back", cw / 2 - 30, ch / 2 + 6, 60, 17, true, b -> onClose());
			return;
		}
		if (export != null) {
			if (export.drawing()) overlay(g);
			else exporting(g);
			return;
		}
		if (dragging != PLAYHEAD) scrub = -1;
		if (mouseX != movedX || mouseY != movedY) {
			movedX = mouseX;
			movedY = mouseY;
			lastMove = System.currentTimeMillis();
		}
		moveCamera();
		overlay(g);
		if (replay.slowSeek()) {
			g.layer();
			int w = 140, x = (cw - w) / 2, y = ch / 2 - 50;
			g.round(x, y, x + w, y + 30, 0xE00B0C10);
			g.centeredText("Jumping there...", cw / 2, y + 7, Theme.TEXT);
			g.fill(x + 10, y + 21, x + w - 10, y + 23, Theme.LINE);
			g.fill(x + 10, y + 21, x + 10 + Math.round((w - 20) * replay.seekProgress()), y + 23, Style.accent());
		}
		if (watching) watchBar(g);
		else {
			panel(g);
			if (key != null) keyPanel(g);
			else if (title != null) titlePanel(g);
			if (box == SPEED) speedPanel(g);
			else if (box == LOOK) lookPanel(g);
			else if (box == EXPORT) exportPanel(g);
			else if (box == HELP) helpPanel(g);
			else if (box == MODS) modsPanel(g);
			else if (box == SHADERS) shaderPanel(g);
		}
		finishDrop();
		if (adding) say("Adding your files...");
		if (replay.notice != null) {
			say(replay.notice);
			replay.notice = null;
		}
		if (Rewind.I.loading()) covered = true;
		else if (covered) {
			covered = false;
			if (System.currentTimeMillis() < messageUntil + 60000) messageUntil = System.currentTimeMillis() + 3500;
		}
		if (message != null && System.currentTimeMillis() < messageUntil) {
			int w = g.textWidth(message) + 14, x = (cw - w) / 2;
			g.round(x, 8, x + w, 25, 0xE00B0C10);
			g.text(message, x + 7, 13, Theme.TEXT, false);
		}
	}

	private void say(String text) {
		message = text;
		messageUntil = System.currentTimeMillis() + 3500;
	}

	// ---- what also ends up in the video ----

	private void overlay(Gfx g) {
		Project p = project();
		double t = replay.position(), v = p.toVideo(t);
		if (p.tint > 0) g.fill(-1, -1, cw + 2, ch + 2, Project.TINT[p.tint]);
		if (p.bars) {
			int h = Math.round(ch * 0.115f);
			g.fill(-1, -1, cw + 2, h, 0xFF000000);
			g.fill(-1, ch - h, cw + 2, ch + 2, 0xFF000000);
		}
		for (Project.Title x : p.titles) {
			if (t < x.start || t > x.end) continue;
			float fade = (float) clamp(Math.min(t - x.start, x.end - t) / 8 + 0.05, 0, 1);
			// sized by the picture, so text looks the same at every export size
			float size = x.size * ch / 270f;
			int w = g.textWidth(x.text);
			float y = x.place == 0 ? ch * 0.16f : x.place == 1 ? ch / 2f - 4 * size : ch * 0.80f - 8 * size;
			g.push(cw / 2f - w * size / 2, y, size);
			if (x.box) g.round(-6, -4, w + 6, 12, Theme.alpha(0x0B0C10, Math.round(170 * fade)));
			g.text(x.text, 0, 0, Theme.alpha(x.color, Math.max(5, Math.round(255 * fade))), true);
			g.pop();
		}
		double black = 0;
		if (p.fadeIn) black = Math.max(black, 1 - v / 20);
		if (p.fadeOut) black = Math.max(black, 1 - (p.length() - v) / 20);
		if (p.fadeCuts) {
			double from = 0;
			for (Project.Part a : p.parts) {
				if (from > 0) black = Math.max(black, 1 - Math.abs(v - from) / 7);
				from += a.length();
			}
		}
		if (black > 0) {
			g.layer();
			g.fill(-1, -1, cw + 2, ch + 2, Theme.alpha(0, (int) Math.round(255 * Math.min(1, black))));
		}
	}

	// ---- watching the whole video ----

	private void watch(boolean on) {
		watching = on;
		select(null, null, null);
		lastMove = System.currentTimeMillis();
		if (!on) return;
		go(0);
		replay.speed = 1;
		if (!project().keys.isEmpty()) replay.director = true;
		replay.paused = false;
	}

	private void watchBar(Gfx g) {
		if (!replay.paused && System.currentTimeMillis() - lastMove > 1800 && dragging != PLAYHEAD) return;
		g.layer();
		int y = ch - 24;
		g.gradient(0, y - 14, cw + 1, ch + 1, 0x00000000, 0xD0000000);
		iconButton(g, replay.paused ? "play" : "pause", 8, y + 2, 17, 17, 0xFFFFFFFF);
		hit(8, y + 2, 25, y + 19, b -> play());
		String t = time(at()) + " / " + time(project().length());
		g.text(t, 30, y + 7, Theme.TEXT, false);
		int x0 = barStart = 38 + g.textWidth(t), x1 = barEnd = cw - 88;
		float f = (float) clamp(at() / project().length(), 0, 1);
		g.fill(x0, y + 9, x1, y + 12, 0x60FFFFFF);
		g.fill(x0, y + 9, x0 + Math.round((x1 - x0) * f), y + 12, Style.accent());
		int k = x0 + Math.round((x1 - x0) * f);
		g.round(k - 3, y + 7, k + 4, y + 14, 0xFFFFFFFF);
		hit(x0 - 3, y + 2, x1 + 3, y + 19, b -> {
			dragging = PLAYHEAD;
			scrub = 0;
		});
		btn(g, "Show tools", cw - 78, y + 2, 70, 17, false, b -> watch(false));
	}

	private int barStart, barEnd;

	// ---- tools ----

	private void btn(Gfx g, String label, int x, int y, int w, int h, boolean on, Click run) {
		button(g, label, x, y, w, h, on);
		hit(x, y, x + w, y + h, run);
	}

	/** Scale of the smallest text: half size, but never less than one real pixel per dot of a letter. */
	private float tiny() {
		float px = windowW / (float) cw;
		return Math.max(1, Math.round(px / 2)) / px;
	}

	private int small(Gfx g, String icon, int x, int y, String tip, Click run) {
		if (iconButton(g, icon, x, y, 15, 15, Theme.TEXT)) tooltip = tip;
		hit(x, y, x + 15, y + 15, run);
		return x + 17;
	}

	/** A big button with a picture and a word below it. */
	private int tool(Gfx g, String icon, String label, int x, boolean on, boolean usable, String tip, Click run) {
		int y = ch - PANEL + TOOLS, w = Math.max(30, (int) (g.textWidth(label) * tiny()) + 5), h = 24;
		boolean hover = usable && over(x, y, x + w, y + h);
		if (on) g.round(x, y, x + w, y + h, Theme.alpha(Style.accent(), 0x80));
		else if (hover) g.round(x, y, x + w, y + h, 0x28FFFFFF);
		int c = !usable ? 0xFF565C68 : on || hover ? 0xFFFFFFFF : Theme.TEXT;
		g.icon(icon, x + w / 2 - 6, y + 3, 12, c);
		g.push(x + w / 2, y + (tiny() > 0.8f ? 15 : 17), tiny());
		g.text(label, -g.textWidth(label) / 2, 1, !usable ? c : on || hover ? 0xFFFFFFFF : 0xFFC3C8D1, false);
		g.pop();
		if (over(x, y, x + w, y + h)) tooltip = tip;
		if (usable) hit(x, y, x + w, y + h, run);
		return x + w + 1;
	}

	private static String time(double ticks) {
		int tenths = (int) Math.max(0, Math.floor(ticks / 2 + 0.001));
		return tenths / 600 + ":" + (tenths / 100 % 6) + tenths / 10 % 10 + "." + tenths % 10;
	}

	private int px(double v) {
		return (int) Math.round(8 + (v - viewStart) / viewLen * (cw - 16));
	}

	private double videoAt(double x) {
		return viewStart + (x - 8) / (cw - 16) * viewLen;
	}

	private void panel(Gfx g) {
		final Project p = project();
		int y = ch - PANEL;
		btn(g, "Exit", 6, 6, 34, 15, false, b -> onClose());
		if (over(6, 6, 40, 21)) tooltip = "Back to your recordings. Your edit is saved.";
		int r = cw - 6;
		btn(g, "Export", r - 48, 6, 48, 15, true, b -> open(EXPORT));
		btn(g, "Look", r - 86, 6, 35, 15, box == LOOK, b -> open(LOOK));
		btn(g, "Keys", r - 124, 6, 35, 15, box == HELP, b -> open(HELP));
		btn(g, "Mods", r - 162, 6, 35, 15, box == MODS, b -> open(MODS));
		if (over(r - 162, 6, r - 127, 21)) tooltip = "Choose which Epic Client mods the video shows, like FPS or armor.";
		btn(g, "Shaders", r - 218, 6, 53, 15, box == SHADERS, b -> open(SHADERS));
		if (over(r - 218, 6, r - 165, 21)) tooltip = "Looks, shader packs and resource packs. They are only on in here, so your game stays as fast as it is.";
		g.layer();
		g.fill(0, y, cw + 1, ch + 1, Theme.alpha(Style.bg(), 0xF4));
		g.fill(0, y, cw + 1, y + 1, Style.accent());

		// first row: time, playing and the view of the timeline
		String t = time(at());
		g.text(t, 8, y + 7, 0xFFFFFFFF, false);
		g.text(" / " + time(p.length()), 8 + g.textWidth(t), y + 7, Theme.MUTED, false);
		int x = cw / 2 - 50;
		x = small(g, "skip-back", x, y + 3, "Go to the start (Home)", b -> go(0));
		x = small(g, "step-back", x, y + 3, "One second back (Left)", b -> go(at() - 20));
		g.round(x + 1, y + 2, x + 30, y + 19, Style.accent());
		iconButton(g, replay.paused ? "play" : "pause", x + 1, y + 2, 29, 17, 0xFFFFFFFF);
		hit(x + 1, y + 2, x + 30, y + 19, b -> play());
		x += 33;
		x = small(g, "step-forward", x, y + 3, "One second ahead (Right)", b -> go(at() + 20));
		small(g, "skip-forward", x, y + 3, "Go to the end (End)", b -> go(p.length()));
		x = cw - 130;
		String sp = "Play " + trim(replay.speed) + "x";
		btn(g, sp, x, y + 3, 44, 15, replay.speed != 1, b -> replay.speed = next(replay.speed, b == 1 ? -1 : 1));
		if (over(x, y + 3, x + 44, y + 18)) tooltip = "Only changes the preview. Use Speed to change the video.";
		x += 50;
		x = small(g, "zoom-out", x, y + 3, "Show more of the timeline", b -> zoom(1.5, at()));
		x = small(g, "zoom-in", x, y + 3, "Show less of the timeline", b -> zoom(1 / 1.5, at()));
		x = small(g, "fold-horizontal", x, y + 3, "Show the whole video", b -> fitAll());
		small(g, "maximize", x, y + 3, "Hide the tools and watch the video (H)", b -> watch(true));

		// second row: editing
		x = 7;
		x = tool(g, "undo-2", "Undo", x, false, !undo.isEmpty(), "Undo (Ctrl + Z)", b -> undo(undo, redo));
		x = tool(g, "redo-2", "Redo", x, false, !redo.isEmpty(), "Redo (Ctrl + Y)", b -> undo(redo, undo));
		x = line(g, x);
		x = tool(g, "scissors", "Split", x, false, true, "Cut in two at the white line (S)", b -> split());
		x = tool(g, "arrow-left-to-line", "Trim left", x, false, true, "Remove what is left of the white line (Q)", b -> trimLeft());
		x = tool(g, "arrow-right-to-line", "Trim right", x, false, true, "Remove what is right of the white line (E)", b -> trimRight());
		x = tool(g, "trash-2", "Delete", x, false, true, "Remove what is selected (Delete)", b -> delete());
		x = tool(g, "gauge", "Speed", x, box == SPEED, true, "Slow motion or fast forward for this part", b -> open(SPEED));
		x = line(g, x);
		x = tool(g, "type", "Text", x, false, true, "Put text on the video (T)", b -> addTitle());
		x = tool(g, "diamond-plus", "Key", x, false, true, "Save this camera here (K). The camera glides between keyframes.", b -> addKey());
		x = line(g, x);
		for (int i = 0; i < 4; i++) {
			final int m = i;
			x = tool(g, MODE_ICONS[i], Project.MODES[i], x, !replay.director && replay.manual.mode == i, true, MODE_TIPS[i], b -> mode(m));
		}
		tool(g, "spline", "Path", x, replay.director, !p.keys.isEmpty(), "Play the camera moves you made with Key", b -> replay.director = true);

		timeline(g, y + LINE);
	}

	private int line(Gfx g, int x) {
		g.fill(x + 2, ch - PANEL + TOOLS + 4, x + 3, ch - PANEL + TOOLS + 20, 0x30FFFFFF);
		return x + 6;
	}

	/** Rows, from the top of the timeline. */
	private static final int TITLES = 10, PARTS = 20, PARTS_END = 42;

	private void timeline(Gfx g, int y) {
		Project p = project();
		g.clip(0, y - 1, cw + 1, ch + 1);
		double step = 20;
		for (double s : new double[] {10, 20, 100, 200, 600, 1200, 6000, 12000, 36000}) {
			step = s;
			if ((cw - 16) / (viewLen / s) >= 42) break;
		}
		for (double t = Math.ceil(viewStart / step) * step; t <= viewStart + viewLen; t += step) {
			int lx = px(t);
			g.fill(lx, y + 1, lx + 1, y + PARTS_END, 0x18FFFFFF);
			g.push(lx + 2, y + 2, tiny());
			g.text(step < 20 ? time(t) : Recording.time((int) Math.round(t)), 0, 0, Theme.MUTED, false);
			g.pop();
		}
		double from = 0;
		for (int i = 0; i < p.parts.size(); i++) {
			Project.Part a = p.parts.get(i);
			int x0 = px(from), x1 = Math.max(x0 + 2, px(from + a.length()) - 1);
			from += a.length();
			if (x1 < 0 || x0 > cw) continue;
			boolean on = a == part, hover = over(x0, y + PARTS, x1, y + PARTS_END);
			int c = Theme.mix(Style.accent(), 0xFF000000, i % 2 == 0 ? 0.45f : 0.56f);
			g.round(x0, y + PARTS, x1, y + PARTS_END, hover || on ? Theme.mix(c, 0xFFFFFFFF, 0.12f) : c);
			int vis = Math.max(x0, 0), room = Math.min(x1, cw) - vis - 8;
			if (room > 24) {
				g.text(g.fit("Part " + (i + 1), room), vis + 5, y + PARTS + 3, 0xFFFFFFFF, false);
				g.push(vis + 5, y + PARTS + 14, tiny());
				g.text(time(a.length()) + (a.speed == 1 ? "" : "    " + trim(a.speed) + "x speed"), 0, 0, a.speed == 1 ? 0xFFD5D8DE : 0xFFFFD98A, false);
				g.pop();
			}
			for (int m : recording.meta.markers) if (m >= a.start && m < a.end) {
				int q = px(p.toVideo(m));
				g.fill(q, y + PARTS, q + 1, y + PARTS_END, 0xFFFFC857);
			}
			if (!on) continue;
			g.roundLine(x0, y + PARTS, x1, y + PARTS_END, 0xFFFFFFFF);
			g.fill(x0, y + PARTS + 1, x0 + 3, y + PARTS_END - 1, 0xFFFFFFFF);
			g.fill(x1 - 3, y + PARTS + 1, x1, y + PARTS_END - 1, 0xFFFFFFFF);
		}
		for (Project.Title t : p.titles) {
			int a = px(p.toVideo(t.start)), b = Math.max(a + 3, px(p.toVideo(t.end)));
			g.fill(a, y + TITLES, b, y + TITLES + 9, t == title ? Style.accent2() : Theme.alpha(Style.accent2(), 0x90));
			if (b - a > 14) g.text(g.fit(t.text, b - a - 4), a + 2, y + TITLES + 1, 0xFFFFFFFF, false);
		}
		for (Project.Key k : p.keys) diamond(g, px(p.toVideo(k.t)), y + PARTS_END - 5, k == key ? 0xFFFFFFFF : Style.accent3());
		int hx = px(at());
		g.fill(hx, y, hx + 1, y + PARTS_END + 3, 0xFFFFFFFF);
		g.fill(hx - 3, y, hx + 4, y + 4, 0xFFFFFFFF);
		g.fill(hx - 2, y + 4, hx + 3, y + 5, 0xFFFFFFFF);
		g.endClip();
	}

	private static void diamond(Gfx g, int x, int y, int c) {
		for (int i = 0; i < 4; i++) g.fill(x - i, y - 3 + i, x + i + 1, y + 4 - i, c);
	}

	// ---- boxes above the tools ----

	private void open(int which) {
		int was = box;
		if (which != SPEED) select(null, null, null);
		else {
			key = null;
			title = null;
			if (part == null) part = project().partAt(replay.position());
		}
		box = was == which ? NONE : which;
		if (box == MODS) listMods();
		if (box == SHADERS) tab(tab);
	}

	private void select(Project.Part p, Project.Key k, Project.Title t) {
		if (typing) saved();
		part = p;
		key = k;
		title = t;
		typing = false;
		box = NONE;
	}

	private int box(Gfx g, int w, int h, String head) {
		int x = cw - w - 6, y = ch - PANEL - h - 6;
		g.layer();
		g.round(x, y, x + w, y + h, Theme.alpha(Style.bg(), 0xF8));
		g.roundLine(x, y, x + w, y + h, Theme.alpha(Style.accent(), 0x80));
		g.text(head, x + 8, y + 7, 0xFFFFFFFF, false);
		hit(x, y, x + w, y + h, b -> {});
		iconButton(g, "x", x + w - 18, y + 4, 13, 13, Theme.MUTED);
		hit(x + w - 18, y + 4, x + w - 5, y + 17, b -> select(null, null, null));
		return y;
	}

	private void row(Gfx g, int x, int y, int w, String label, String value, Click run) {
		g.text(label, x, y + 4, Theme.MUTED, false);
		int bw = Math.max(46, g.textWidth(value) + 10);
		btn(g, value, x + w - bw, y, bw, 15, false, run);
	}

	private void speedPanel(Gfx g) {
		if (part == null) {
			box = NONE;
			return;
		}
		int w = 206, y = box(g, w, 62, "Speed of part " + (project().parts.indexOf(part) + 1)), x = cw - w + 2;
		int bw = (w - 16 - 8 * 2) / 9;
		for (int i = 0; i < SPEEDS.length; i++) {
			final float s = SPEEDS[i];
			String l = trim(s);
			int bx = x + i * (bw + 2);
			btn(g, "", bx, y + 21, bw, 16, Math.abs(part.speed - s) < 0.01f, b -> {
				part.speed = s;
				saved();
			});
			g.push(bx + bw / 2f, y + 27, tiny());
			g.text(l + "x", -g.textWidth(l + "x") / 2, 0, 0xFFFFFFFF, false);
			g.pop();
		}
		g.text("Slow motion", x, y + 45, Theme.MUTED, false);
		g.text("Faster", x + w - 16 - g.textWidth("Faster"), y + 45, Theme.MUTED, false);
	}

	private void keyPanel(Gfx g) {
		int w = 150, y = box(g, w, 80, "Keyframe " + (project().keys.indexOf(key) + 1)), x = cw - w + 2;
		final Project.Key k = key;
		row(g, x, y + 20, w - 16, "Camera", Project.MODES[k.mode], b -> {
			k.mode = (k.mode + (b == 1 ? 3 : 1)) % 4;
			saved();
		});
		row(g, x, y + 38, w - 16, "Zoom (FOV)", String.valueOf(Math.round(k.fov)), b -> {
			k.fov = (float) clamp(k.fov + (b == 1 ? 5 : -5), 10, 120);
			saved();
		});
		btn(g, "Use this view", x, y + 58, 76, 15, false, b -> {
			k.copyFrom(view());
			saved();
			say("Keyframe updated.");
		});
		btn(g, "Delete", x + 80, y + 58, 54, 15, false, b -> delete());
	}

	private static final int[] COLOURS = {0xFFFFFF, 0xFFD54A, 0xFF9A3C, 0xFF4F6D, 0xEC4899, 0x8B5CF6, 0x4DA3FF, 0x3BD97B};

	private void titlePanel(Gfx g) {
		int w = 200, y = box(g, w, 116, "Text"), x = cw - w + 2;
		final Project.Title t = title;
		boolean caret = typing && System.currentTimeMillis() / 500 % 2 == 0;
		g.round(x, y + 19, x + w - 16, y + 34, Style.card());
		g.roundLine(x, y + 19, x + w - 16, y + 34, typing ? Style.accent() : Theme.LINE);
		String shown = t.text;
		while (g.textWidth(shown) > w - 30 && shown.length() > 1) shown = shown.substring(1);
		g.text(shown + (caret ? "_" : ""), x + 5, y + 23, Theme.TEXT, false);
		hit(x, y + 19, x + w - 16, y + 34, b -> typing = true);
		for (int i = 0; i < COLOURS.length; i++) {
			final int c = COLOURS[i];
			int bx = x + i * 14;
			if (t.color == c) g.round(bx - 1, y + 38, bx + 12, y + 51, 0xFFFFFFFF);
			g.fill(bx, y + 39, bx + 11, y + 50, 0xFF000000 | c);
			hit(bx, y + 38, bx + 13, y + 51, b -> {
				t.color = c;
				saved();
			});
		}
		btn(g, "Box", x + w - 58, y + 37, 42, 15, t.box, b -> {
			t.box = !t.box;
			saved();
		});
		row(g, x, y + 56, w - 16, "Size", trim(t.size), b -> {
			t.size = (float) clamp(t.size + (b == 1 ? -0.5f : 0.5f), 1, 6);
			saved();
		});
		row(g, x, y + 74, w - 16, "Place", new String[] {"Top", "Middle", "Bottom"}[t.place], b -> {
			t.place = (t.place + (b == 1 ? 2 : 1)) % 3;
			saved();
		});
		g.text("Drag it on the timeline", x, y + 98, Theme.MUTED, false);
		btn(g, "Delete", x + w - 70, y + 94, 54, 15, false, b -> delete());
	}

	private void lookPanel(Gfx g) {
		int w = 160, y = box(g, w, 150, "Look"), x = cw - w + 2;
		final Project p = project();
		check(g, x, y + 20, w - 16, "Show HUD (player view)", p.hud, () -> p.hud = !p.hud);
		check(g, x, y + 38, w - 16, "Cinematic bars", p.bars, () -> p.bars = !p.bars);
		check(g, x, y + 56, w - 16, "Fade in", p.fadeIn, () -> p.fadeIn = !p.fadeIn);
		check(g, x, y + 74, w - 16, "Fade out", p.fadeOut, () -> p.fadeOut = !p.fadeOut);
		check(g, x, y + 92, w - 16, "Fade between parts", p.fadeCuts, () -> p.fadeCuts = !p.fadeCuts);
		check(g, x, y + 110, w - 16, "Menus and mouse", p.menus, () -> p.menus = !p.menus);
		row(g, x, y + 128, w - 16, "Color", Project.TINTS[p.tint], b -> {
			p.tint = step(p.tint, b, Project.TINTS.length);
			saved();
		});
	}

	private final List<Module> mods = new ArrayList<Module>();
	private int modsPage;
	private static final int MOD_ROWS = 7;

	/** The mods that are on come first; the order stays while the box is open. */
	private void listMods() {
		mods.clear();
		modsPage = 0;
		for (int pass = 0; pass < 2; pass++) for (Module m : Modules.ALL) if (Playback.visible(m) && m.enabled() == (pass == 0)) mods.add(m);
	}

	private void modsPanel(Gfx g) {
		int w = 266, y = box(g, w, 28 + MOD_ROWS * 15 + 20, "Mods in this video"), x = cw - w + 2, col = (w - 22) / 2;
		int pages = (mods.size() + MOD_ROWS * 2 - 1) / (MOD_ROWS * 2);
		for (int i = 0; i < MOD_ROWS * 2 && modsPage * MOD_ROWS * 2 + i < mods.size(); i++) {
			final Module m = mods.get(modsPage * MOD_ROWS * 2 + i);
			int mx = x + i / MOD_ROWS * (col + 6), my = y + 22 + i % MOD_ROWS * 15;
			boolean on = m.enabled();
			g.text(g.fit(m.name, col - 26), mx, my + 3, on ? 0xFFFFFFFF : Theme.MUTED, false);
			toggle(g, mx + col - 20, my + 1, on ? 1 : 0);
			if (over(mx, my, mx + col, my + 14)) tooltip = m.description;
			hit(mx, my, mx + col, my + 14, b -> showMod(m, !m.enabled()));
		}
		int by = y + 28 + MOD_ROWS * 15;
		small(g, "step-back", x, by, "Previous page", b -> modsPage = (modsPage + pages - 1) % pages);
		g.text(modsPage + 1 + " / " + pages, x + 20, by + 4, Theme.MUTED, false);
		small(g, "step-forward", x + 52, by, "Next page", b -> modsPage = (modsPage + 1) % pages);
		btn(g, "As recorded", x + w - 90, by, 74, 15, false, b -> {
			project().mods.clear();
			saved();
		});
	}

	private void showMod(Module m, boolean on) {
		Project p = project();
		p.mods.remove(m.id);
		if (m.enabled() != on) p.mods.put(m.id, on);
		if (on && m instanceof HudModule) {
			m.onEnable(); // finds a free place
			if (m.keys.isEmpty()) m.tick();
		}
		if (!p.hud) p.hud = true;
		saved();
	}

	/** The tabs of the Shaders box. */
	private static final String[] TABS = {"Looks", "Shader packs", "Resource packs"};
	private static final int LOOKS = 0, SHADER_PACKS = 1, RESOURCE_PACKS = 2;
	private static final int PACK_ROWS = 5, PACK_BOX = 270;
	private int tab, packsPage;
	/** The packs in the folder of the open tab, and the resource packs that are on without a choice for this video. */
	private List<String> packs = new ArrayList<String>(), own = new ArrayList<String>();
	private long listed;

	/** Shader packs exist since 1.16.5. */
	private static boolean modern() {
		return !Game.I.version().matches("1\\.(7|8|12).*");
	}

	private void tab(int t) {
		tab = t;
		packsPage = 0;
		listed = 0;
	}

	/** Looks again every second, so files the player puts into the folder show up. */
	private void listPacks() {
		if (System.currentTimeMillis() - listed < 1000) return;
		listed = System.currentTimeMillis();
		packs = tab == RESOURCE_PACKS ? PackFiles.list() : ShaderPacks.list();
		own = Rewind.I.packs();
		packsPage = Math.max(0, Math.min(packsPage, pages() - 1));
	}

	private int pages() {
		return Math.max(1, (packs.size() + PACK_ROWS - 1) / PACK_ROWS);
	}

	private void shaderPanel(Gfx g) {
		int w = PACK_BOX, y = box(g, w, 134, ""), x = cw - w + 2;
		boolean modern = modern();
		for (int i = 0, tx = x; i < TABS.length; i++) {
			if (i == SHADER_PACKS && !modern) continue;
			final int t = i, tw = g.textWidth(TABS[i]) + 14;
			btn(g, TABS[i], tx, y + 5, tw, 15, tab == i, b -> tab(t));
			tx += tw + 4;
		}
		if (tab == LOOKS) looks(g, x, y + 27, w - 16);
		else if (tab == SHADER_PACKS && !ShaderPacks.available()) needsIris(g, x, y + 30, w - 16);
		else packList(g, x, y + 25, w - 16);
	}

	private void looks(Gfx g, int x, int y, int w) {
		int col = (w - 6) / 2;
		for (int i = 0; i <= Project.SHADERS.length; i++) {
			String name = i == 0 ? "None" : Project.SHADERS[i - 1];
			final String id = i == 0 ? "" : name.toLowerCase(Locale.ROOT).replace(' ', '_');
			btn(g, name, x + i % 2 * (col + 6), y + i / 2 * 18, col, 15, project().shader.equals(id), b -> shader(id));
		}
	}

	private void packList(Gfx g, int x, int y, int w) {
		listPacks();
		boolean shaders = tab == SHADER_PACKS;
		if (packs.isEmpty()) {
			g.roundLine(x, y + 2, x + w, y + 72, Theme.alpha(Style.accent(), 0x80));
			g.centeredText(modern() ? "Drop your " + (shaders ? "shader" : "resource") + " packs here" : "Put your resource packs in the folder", x + w / 2, y + 26, Theme.TEXT);
			g.centeredText(modern() ? "A .zip file or a folder, from your desktop or downloads" : "They show up here right away", x + w / 2, y + 39, Theme.MUTED);
		} else {
			for (int i = 0; i < PACK_ROWS && packsPage * PACK_ROWS + i < packs.size(); i++) {
				final String file = packs.get(packsPage * PACK_ROWS + i);
				int ry = y + i * 15;
				boolean on = shaders ? project().shader.equals("pack:" + file) : packsOn().contains(file);
				g.text(g.fit(file.replaceAll("\\.zip$", ""), w - 26), x, ry + 3, on ? 0xFFFFFFFF : Theme.MUTED, false);
				toggle(g, x + w - 20, ry + 1, on ? 1 : 0);
				hit(x, ry, x + w, ry + 14, b -> {
					if (shaders) shader(on ? "" : "pack:" + file);
					else resourcePack(file, !on);
				});
			}
			if (modern()) g.text("Drop a .zip on the game to add it. " + (shaders ? "" : "The last one wins."), x, y + 77, Theme.MUTED, false);
			else g.text("The pack you turn on last wins.", x, y + 77, Theme.MUTED, false);
		}
		int by = y + 90;
		if (packs.size() > PACK_ROWS) {
			small(g, "step-back", x, by, "Previous page", b -> packsPage = (packsPage + pages() - 1) % pages());
			g.text(packsPage + 1 + " / " + pages(), x + 20, by + 4, Theme.MUTED, false);
			small(g, "step-forward", x + 52, by, "Next page", b -> packsPage = (packsPage + 1) % pages());
		}
		if (!shaders) {
			btn(g, "Same as my game", x + w - 176, by, 98, 15, project().packs == null, b -> {
				project().packs = null;
				saved();
			});
			if (over(x + w - 176, by, x + w - 78, by + 15)) tooltip = "Use the resource packs that are on in Minecraft.";
		}
		btn(g, "Open folder", x + w - 74, by, 74, 15, false, b -> openPacks());
	}

	private void openPacks() {
		java.nio.file.Path f = tab == SHADER_PACKS ? PackFiles.shaderFolder() : PackFiles.packFolder();
		try {
			java.nio.file.Files.createDirectories(f);
			Rewind.I.openFolder(f);
		} catch (IOException e) {
			say("The folder could not be opened.");
		}
	}

	private List<String> packsOn() {
		return project().packs == null ? own : project().packs;
	}

	private void resourcePack(String file, boolean on) {
		List<String> l = new ArrayList<String>(packsOn());
		l.remove(file);
		if (on) l.add(file);
		project().packs = l;
		saved();
	}

	// ---- Iris ----

	private static final int IDLE = 0, WORKING = 1, READY = 2;
	/** Kept while the game runs: a new mod is only there after a restart. */
	private static volatile int irisState;
	private static volatile String irisProblem;

	private void needsIris(Gfx g, int x, int y, int w) {
		boolean picked = project().shader.startsWith("pack:");
		if (irisState == READY) {
			g.text("Iris is added.", x, y, 0xFFFFFFFF, false);
			g.text("Restart Minecraft and open this recording again.", x, y + 12, Theme.MUTED, false);
			if (picked) g.text("Your shader pack is on then.", x, y + 23, Theme.MUTED, false);
			return;
		}
		g.text(picked ? "Your shader pack is saved. It needs the mod Iris." : "Shader packs need the mod Iris.", x, y, 0xFFFFFFFF, false);
		if (!Rewind.I.launcher()) {
			g.text("Add it to this version from Discover.", x, y + 12, Theme.MUTED, false);
			return;
		}
		g.text("Epic Client can add it to this version for you.", x, y + 12, Theme.MUTED, false);
		btn(g, irisState == WORKING ? "Adding Iris..." : "Add Iris", x, y + 28, 90, 16, true, b -> addIris());
		String why = irisProblem;
		if (why == null) return;
		int line = y + 52;
		for (String sentence : why.split("(?<=\\.) ")) {
			g.text(g.fit(sentence, w), x, line, Theme.RED, false);
			line += 11;
		}
	}

	private static void addIris() {
		if (irisState != IDLE) return;
		irisState = WORKING;
		irisProblem = null;
		final com.google.gson.JsonObject o = new com.google.gson.JsonObject();
		o.addProperty("dir", Rewind.I.gameDir().toAbsolutePath().normalize().toString());
		background(() -> {
			try {
				Rewind.I.send("/iris", o.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8), "application/json");
				irisState = READY;
			} catch (IOException e) {
				irisProblem = e.getMessage();
				irisState = IDLE;
			}
		});
	}

	private static void background(Runnable run) {
		Thread t = new Thread(run, "Epic Rewind packs");
		t.setDaemon(true);
		t.start();
	}

	// ---- packs dropped on the window ----

	private boolean adding;
	private volatile PackFiles.Added added;

	@Override
	public void onDrop(final List<java.nio.file.Path> files) {
		if (replay == null || export != null || files.isEmpty()) return;
		if (adding) {
			say("Still adding the last files. Try again in a moment.");
			return;
		}
		if (watching) watch(false);
		adding = true;
		final boolean modern = modern();
		background(() -> added = PackFiles.add(files, modern));
	}

	/** Turns on what was dropped, once it is in Minecraft's folder. */
	private void finishDrop() {
		PackFiles.Added a = added;
		if (a == null) return;
		added = null;
		adding = false;
		int n = a.shaders.size() + a.packs.size();
		if (n > 0) {
			select(null, null, null);
			box = SHADERS;
			tab(a.shaders.isEmpty() ? RESOURCE_PACKS : SHADER_PACKS);
			listPacks();
			if (!a.shaders.isEmpty()) {
				project().shader = "pack:" + a.shaders.get(a.shaders.size() - 1);
				replay.newFiles(true);
			}
			if (!a.packs.isEmpty()) {
				List<String> l = new ArrayList<String>(packsOn());
				l.removeAll(a.packs);
				l.addAll(a.packs);
				project().packs = l;
				replay.newFiles(false);
			}
			saved();
		}
		if (a.problem != null) say(a.problem);
		else if (a.shaders.isEmpty() || ShaderPacks.available()) say(n == 1 ? (a.shaders.isEmpty() ? a.packs : a.shaders).get(0).replaceAll("\\.zip$", "") + " is on." : n + " packs added.");
	}

	private void shader(String id) {
		project().shader = id;
		saved();
	}

	private void check(Gfx g, int x, int y, int w, String label, boolean on, Runnable run) {
		g.text(label, x, y + 3, Theme.TEXT, false);
		toggle(g, x + w - 20, y + 1, on ? 1 : 0);
		hit(x, y, x + w, y + 14, b -> {
			run.run();
			saved();
		});
	}

	private void exportPanel(Gfx g) {
		int w = 176, y = box(g, w, 172, "Export video"), x = cw - w + 2;
		final Project p = project();
		row(g, x, y + 20, w - 16, "Size", Exporter.SIZE_NAMES[p.size], b -> p.size = step(p.size, b, Exporter.SIZES.length));
		row(g, x, y + 38, w - 16, "Frames per second", String.valueOf(p.fps), b -> p.fps = p.fps == 60 ? 30 : p.fps == 30 ? 120 : 60);
		row(g, x, y + 56, w - 16, "Quality", Exporter.QUALITY[p.quality], b -> p.quality = step(p.quality, b, 3));
		final boolean can = Rewind.I.launcher();
		row(g, x, y + 74, w - 16, "Game sound", can && p.sound ? "On" : "Off", b -> {
			if (can) p.sound = !p.sound;
			else say("Open Epic Client to save videos with sound.");
		});
		y += 18;
		g.text("Save to", x, y + 77, Theme.TEXT, false);
		String problem = VideoFolder.problem(), folder = VideoFolder.get().toString();
		// the end of a long path says the most
		while (g.textWidth(folder) > w - 16 && folder.length() > 8) folder = "..." + folder.substring(folder.startsWith("...") ? 5 : 2);
		g.text(problem == null ? folder : g.fit(problem, w - 16), x, y + 88, problem == null ? Theme.MUTED : Theme.RED, false);
		if (Rewind.I.launcher()) {
			boolean own = !VideoFolder.standard();
			int bw = own ? (w - 20) / 2 : w - 16;
			btn(g, VideoFolder.picking() ? "Pick a folder..." : "Change folder", x, y + 99, bw, 14, false, b -> VideoFolder.pick());
			if (own) btn(g, "Use Captures", x + bw + 4, y + 99, bw, 14, false, b -> VideoFolder.reset());
		}
		g.text(String.format(Locale.ROOT, "%.1f seconds", p.seconds()), x, y + 120, Theme.MUTED, false);
		if (can) { // FFmpeg picks the size on its own
			String size = "Up to " + megabytes(Exporter.size(p));
			g.text(size, x + w - 16 - g.textWidth(size), y + 120, Theme.TEXT, false);
		}
		btn(g, "Start export", x, y + 132, w - 16, 16, true, b -> startExport());
	}

	private void helpPanel(Gfx g) {
		String[] lines = {"Space  play or pause", "Left / Right  one second", ", and .  one frame", "S  split", "Q / E  trim left or right", "Delete  remove selected", "Ctrl + Z / Y  undo, redo",
			"T  add text", "K  add a camera keyframe", "H  hide the tools and watch", "WASD, Space, Shift  fly (Free)", "Drag the view  look around", "Scroll the timeline  zoom"};
		int w = 200, h = 22 + lines.length * 10, y = box(g, w, h, "Keys"), x = cw - w + 2;
		for (int i = 0; i < lines.length; i++) g.text(lines[i], x, y + 20 + i * 10, Theme.MUTED, false);
	}

	private static String megabytes(long bytes) {
		double mb = bytes / 1048576.0;
		return mb >= 1000 ? String.format(Locale.ROOT, "%.1f GB", mb / 1024) : Math.max(1, Math.round(mb)) + " MB";
	}

	private static int step(int v, int button, int n) {
		return (v + (button == 1 ? n - 1 : 1)) % n;
	}

	private static String trim(float v) {
		return v == Math.round(v) ? String.valueOf(Math.round(v)) : String.valueOf(Math.round(v * 100) / 100f);
	}

	private static float next(float v, int by) {
		int i = 0;
		while (i < SPEEDS.length - 1 && SPEEDS[i] < v - 0.001) i++;
		return SPEEDS[(i + by + SPEEDS.length) % SPEEDS.length];
	}

	// ---- actions ----

	/** Saves the edit and remembers the state before it for undo. */
	private void saved() {
		String j = project().json();
		if (!j.equals(now)) {
			undo.push(now);
			if (undo.size() > 100) undo.removeLast();
			redo.clear();
			now = j;
		}
		project().save(recording, clip);
	}

	private void undo(Deque<String> from, Deque<String> to) {
		if (from.isEmpty()) return;
		double t = replay.position();
		to.push(now);
		now = from.pop();
		select(null, null, null);
		replay.project = Project.parse(now, recording.meta.ticks);
		if (project().keys.isEmpty()) replay.director = false;
		project().save(recording, clip);
		// stay at the same place, unless it is cut away now
		Project.Part p = project().partAt(t);
		if (t < p.start || t > p.end) go(project().toVideo(t));
	}

	/** Jumps to a moment of the video. */
	private void go(double video) {
		replay.seek(project().toSource(clamp(video, 0, project().length())));
	}

	private void play() {
		if (replay.paused && at() >= project().length() - 0.5) go(0);
		replay.paused = !replay.paused;
	}

	private void split() {
		double t = replay.position();
		Project.Part p = project().partAt(t);
		if (t < p.start + 1 || t > p.end - 1) {
			say("Move the white line into a part first.");
			return;
		}
		List<Project.Part> l = project().parts;
		Project.Part b = new Project.Part(t, p.end, p.speed);
		p.end = t;
		l.add(l.indexOf(p) + 1, b);
		select(b, null, null);
		saved();
		say("Split. Click a part to select it, then press Delete to remove it.");
	}

	private void trimLeft() {
		double t = replay.position();
		Project.Part p = project().partAt(t);
		if (t < p.start + 1 || t > p.end - 1) return;
		p.start = t;
		select(p, null, null);
		saved();
	}

	private void trimRight() {
		double t = replay.position();
		Project.Part p = project().partAt(t);
		if (t < p.start + 1 || t > p.end - 1) return;
		p.end = t;
		select(p, null, null);
		saved();
		replay.paused = true;
		go(project().toVideo(p.end) - 0.1);
	}

	private void delete() {
		Project p = project();
		if (key != null) {
			p.keys.remove(key);
			if (p.keys.isEmpty()) replay.director = false;
		} else if (title != null) p.titles.remove(title);
		else if (part == null) {
			say("Click a part, a text or a keyframe on the timeline first.");
			return;
		} else if (p.parts.size() == 1) {
			say("This is the only part. Split it first to remove a piece.");
			return;
		} else {
			double at = p.toVideo(part.start);
			p.parts.remove(part);
			replay.paused = true;
			go(Math.min(at, p.length() - 0.1));
		}
		typing = false;
		select(null, null, null);
		saved();
	}

	/** The camera as it is on screen right now, whichever mode made it. */
	private Project.Pose view() {
		Project.Pose p = new Project.Pose().copyFrom(replay.pose(0));
		double[] c = replay.camera(0);
		if (c == null) c = replay.ready() ? replay.eye(1) : new double[] {p.x, p.y, p.z};
		p.x = c[0];
		p.y = c[1];
		p.z = c[2];
		if (p.mode == Project.FREE && c.length > 3) {
			p.yaw = (float) c[3];
			p.pitch = (float) c[4];
		}
		return p;
	}

	private void mode(int m) {
		Project.Pose v = replay.manual;
		if (m == Project.FREE && replay.ready()) {
			// starts from what is on screen
			double[] c = replay.camera(0), e = replay.eye(1);
			v.yaw = c == null ? replay.yaw() : (float) c[3];
			v.pitch = c == null ? replay.pitch() : (float) c[4];
			v.x = c == null ? e[0] : c[0];
			v.y = c == null ? e[1] : c[1];
			v.z = c == null ? e[2] : c[2];
			if (c == null) {
				// from the player's own eyes the view would start inside their head
				double[] d = Playback.direction(v.yaw, v.pitch);
				v.x -= d[0] * 3.5;
				v.y = Math.max(e[1], v.y - d[1] * 3.5);
				v.z -= d[2] * 3.5;
			}
		} else if (m == Project.CHASE) {
			v.yaw = 0;
			v.pitch = 12;
		} else if (m == Project.ORBIT && replay.ready() && v.mode != Project.ORBIT) {
			v.yaw = replay.yaw() + 180;
			v.pitch = 15;
		}
		v.mode = m;
		replay.director = false;
	}

	private void addKey() {
		if (!replay.ready()) return;
		Project p = project();
		double t = replay.position();
		Project.Key k = null;
		for (Project.Key o : p.keys) if (Math.abs(o.t - t) < 1) k = o;
		Project.Pose v = view();
		if (k == null) {
			k = new Project.Key();
			k.t = t;
			p.keys.add(k);
		}
		k.copyFrom(v);
		p.sort();
		select(null, k, null);
		saved();
		say(p.keys.size() == 1 ? "Keyframe added. Move on, change the camera and add another." : "Keyframe added.");
	}

	private void addTitle() {
		Project.Title t = new Project.Title();
		t.start = replay.position();
		t.end = Math.min(recording.meta.ticks, t.start + 60);
		if (t.end - t.start < 10) t.start = Math.max(0, t.end - 20);
		// below, above or in the middle: wherever no other text is at that moment
		for (int place : new int[] {2, 0, 1}) {
			boolean free = true;
			for (Project.Title o : project().titles) if (o.place == place && o.start < t.end && o.end > t.start) free = false;
			if (!free) continue;
			t.place = place;
			break;
		}
		project().titles.add(t);
		select(null, null, t);
		saved();
		typing = true;
		titleMade = System.currentTimeMillis();
	}

	// ---- export ----

	private void startExport() {
		if (!replay.ready()) {
			say("The replay is still loading. Try again in a moment.");
			return;
		}
		if (Rewind.I.loading()) {
			say("The resource packs are still loading. Try again in a moment.");
			return;
		}
		select(null, null, null);
		saved();
		if (!project().keys.isEmpty()) replay.director = true;
		try {
			export = Exporter.start(replay, this);
		} catch (IOException e) {
			say(e.getMessage() == null ? "The export could not start." : e.getMessage());
		}
	}

	private void exporting(Gfx g) {
		if (!export.finished()) export.begin();
		g.fill(-1, -1, cw + 2, ch + 2, 0xFF101018);
		boolean done = export.finished();
		String error = export.error();
		g.centeredText(!done ? "Making your video" : error == null ? "Your video is ready" : error, cw / 2, 12, 0xFFFFFFFF);
		// the video plays here while it is made
		int room = ch - 118, w = Math.min(cw - 40, room * export.previewW() / export.previewH()), h = w * export.previewH() / export.previewW();
		int x = (cw - w) / 2, y = 28 + (room - h) / 2;
		g.fill(x - 1, y - 1, x + w + 1, y + h + 1, Theme.LINE);
		g.fill(x, y, x + w, y + h, 0xFF000000);
		if (export.showPreview()) g.preview(x, y, w, h);
		else if (!done) g.centeredText("Getting ready...", cw / 2, y + h / 2 - 4, Theme.MUTED);

		int bw = 300, bx = (cw - bw) / 2, by = ch - 80;
		float f = export.progress();
		g.round(bx, by, bx + bw, by + 6, Theme.LINE);
		g.round(bx, by, bx + Math.max(6, Math.round(bw * f)), by + 6, error == null ? Style.accent() : Theme.RED);
		String percent = Math.round(f * 100) + "%";
		int left = export.secondsLeft();
		String when = done ? error == null ? "Done in " + time(export.elapsed() * 20) : "" : left < 0 ? "Working out the time..." : "About " + Recording.time(left * 20) + " left";
		String part = time(export.doneSeconds() * 20) + " of " + time(export.totalSeconds() * 20);
		g.text(percent, bx, by + 11, 0xFFFFFFFF, false);
		g.centeredText(when, cw / 2, by + 11, 0xFFFFFFFF);
		g.text(part, bx + bw - g.textWidth(part), by + 11, Theme.MUTED, false);
		String fast = String.format(Locale.ROOT, "%s    %.0f frames per second    %.1fx real time", export.describe(), export.rate(), export.speed());
		g.centeredText(fast, cw / 2, by + 25, Theme.MUTED);
		if (!done) {
			btn(g, "Cancel", cw / 2 - 40, by + 44, 80, 17, false, b -> export.cancel());
			return;
		}
		if (error == null) {
			g.centeredText(g.fit(export.file.getFileName().toString(), bw), cw / 2, by + 36, Theme.MUTED);
			if (export.silent()) g.centeredText("This PC could not save the sound.", cw / 2, by + 70, Theme.MUTED);
			btn(g, "Open folder", cw / 2 - 100, by + 50, 95, 17, true, b -> Rewind.I.openFolder(Exporter.folder()));
		}
		btn(g, "Back to editor", error == null ? cw / 2 + 5 : cw / 2 - 48, by + 50, 95, 17, error != null, b -> {
			export = null;
			go(0);
		});
	}

	// ---- camera ----

	private float flySpeed = 10;

	private void moveCamera() {
		if (typing || replay.director || replay.manual.mode != Project.FREE || !replay.ready()) return;
		Game m = Game.I;
		double f = axis(m.forward(), m.back()), s = axis(m.left(), m.right()), u = axis(m.jump(), m.sneak());
		if (f == 0 && s == 0 && u == 0) return;
		Project.Pose p = replay.manual;
		double yaw = Math.toRadians(p.yaw), d = dt * flySpeed;
		p.x += (-Math.sin(yaw) * f + Math.cos(yaw) * s) * d;
		p.z += (Math.cos(yaw) * f + Math.sin(yaw) * s) * d;
		p.y += u * d;
	}

	/** Movement keys are not "down" for the game while a screen is open, so the keyboard is asked directly. */
	private static double axis(Key a, Key b) {
		return (a.held() ? 1 : 0) - (b.held() ? 1 : 0);
	}

	// ---- input ----

	@Override
	public boolean onClick(double sx, double sy, int button) {
		double x = canvasX(sx), y = canvasY(sy);
		if (typing) {
			typing = false;
			saved();
		}
		if (clickAt(x, y, button) || replay == null || export != null) return true;
		if (watching) {
			play();
			return true;
		}
		if (y >= ch - PANEL + LINE - 2) {
			timelineClick(x, y);
			return true;
		}
		if (y < ch - PANEL) {
			select(null, null, null);
			if (replay.director || replay.manual.mode == Project.PLAYER) return true;
			dragging = CAMERA;
			lastX = x;
			lastY = y;
		}
		return true;
	}

	private void timelineClick(double x, double y) {
		Project p = project();
		int ty = ch - PANEL + LINE;
		dragFrom = videoAt(x);
		if (y >= ty + PARTS_END - 10) for (Project.Key k : p.keys) if (Math.abs(px(p.toVideo(k.t)) - x) <= 4) {
			select(null, k, null);
			dragging = KEYFRAME;
			return;
		}
		if (y >= ty + TITLES && y < ty + TITLES + 9) for (Project.Title t : p.titles) {
			int a = px(p.toVideo(t.start)), b = Math.max(a + 3, px(p.toVideo(t.end)));
			if (x < a - 2 || x > b + 2) continue;
			select(null, null, t);
			dragging = x < a + 4 ? TITLE_START : x > b - 4 ? TITLE_END : TITLE;
			dragValue = p.toVideo(t.start);
			return;
		}
		if (y >= ty + PARTS && y < ty + PARTS_END) {
			double from = 0;
			for (Project.Part a : p.parts) {
				int x0 = px(from), x1 = px(from + a.length());
				from += a.length();
				if (x < x0 || x >= x1) continue;
				boolean was = part == a;
				boolean speed = box == SPEED;
				select(a, null, null);
				if (speed) box = SPEED;
				// the edges of a selected part can be dragged, as in other video editors
				if (was && x < x0 + 5) {
					dragging = PART_START;
					dragValue = a.start;
				} else if (was && x > x1 - 6) {
					dragging = PART_END;
					dragValue = a.end;
				}
				if (dragging != 0) return;
				break;
			}
		} else select(null, null, null);
		dragging = PLAYHEAD;
		scrub = clamp(videoAt(x), 0, p.length());
	}

	@Override
	public void paintForeground(Gfx g) {
		mx = canvasX(mouseX);
		my = canvasY(mouseY);
		if (dragging != 0 && replay != null) drag();
		super.paintForeground(g);
	}

	private void drag() {
		Project p = project();
		double v = videoAt(mx), len = p.length(), d = v - dragFrom, end = recording.meta.ticks;
		int i = part == null ? -1 : p.parts.indexOf(part);
		if (dragging == PLAYHEAD) {
			scrub = clamp(watching ? (mx - barStart) / Math.max(1, barEnd - barStart) * len : v, 0, len);
		} else if (dragging == PART_START && i >= 0) {
			part.start = clamp(dragValue + d * part.speed, i > 0 ? p.parts.get(i - 1).end : 0, part.end - 4);
		} else if (dragging == PART_END && i >= 0) {
			part.end = clamp(dragValue + d * part.speed, part.start + 4, i + 1 < p.parts.size() ? p.parts.get(i + 1).start : end);
		} else if (dragging == KEYFRAME && key != null) {
			key.t = p.toSource(clamp(v, 0, len));
			p.sort();
		} else if (dragging == TITLE_START) title.start = Math.min(p.toSource(clamp(v, 0, len)), title.end - 5);
		else if (dragging == TITLE_END) title.end = Math.max(p.toSource(clamp(v, 0, len)), title.start + 5);
		else if (dragging == TITLE) {
			double l = title.end - title.start;
			title.start = clamp(p.toSource(clamp(dragValue + d, 0, len)), 0, Math.max(0, end - l));
			title.end = title.start + l;
		} else if (dragging == CAMERA) {
			Project.Pose m = replay.manual;
			float k = m.mode == Project.FREE ? 0.4f : 0.6f;
			m.yaw += (float) (mx - lastX) * k;
			m.pitch = (float) clamp(m.pitch + (my - lastY) * k, -89, 89);
			lastX = mx;
			lastY = my;
		}
	}

	@Override
	public boolean onRelease(double sx, double sy, int button) {
		int was = dragging;
		dragging = 0;
		if (was == 0 || replay == null) return false;
		if (was == PLAYHEAD && scrub >= 0) go(scrub);
		else if (was != CAMERA && was != PLAYHEAD) saved();
		// show the frame where the part starts or ends now
		if (was == PART_START && part != null) go(project().toVideo(part.start));
		if (was == PART_END && part != null) go(project().toVideo(part.end - 0.1));
		return true;
	}

	@Override
	public boolean onScroll(double sx, double sy, double amount) {
		if (replay == null || export != null) return false;
		if (box == MODS && canvasX(sx) > cw - 272 && canvasY(sy) < ch - PANEL) {
			int pages = (mods.size() + MOD_ROWS * 2 - 1) / (MOD_ROWS * 2);
			modsPage = Math.max(0, Math.min(pages - 1, modsPage + (amount > 0 ? -1 : 1)));
			return true;
		}
		if (box == SHADERS && tab != LOOKS && canvasX(sx) > cw - PACK_BOX - 6 && canvasY(sy) < ch - PANEL) {
			packsPage = Math.max(0, Math.min(pages() - 1, packsPage + (amount > 0 ? -1 : 1)));
			return true;
		}
		if (!watching && canvasY(sy) >= ch - PANEL) {
			zoom(amount > 0 ? 0.8 : 1.25, videoAt(canvasX(sx)));
			return true;
		}
		Project.Pose m = replay.manual;
		if (m.mode == Project.FREE) {
			flySpeed = (float) clamp(flySpeed * (amount > 0 ? 1.25 : 0.8), 1, 100);
			say("Fly speed " + Math.round(flySpeed));
		} else m.dist = (float) clamp(m.dist * (amount > 0 ? 0.88 : 1.14), 1, 40);
		return true;
	}

	@Override
	public boolean onType(String text) {
		if (!typing || title == null || title.text.length() >= 60) return typing;
		if (System.currentTimeMillis() - titleMade < 60) return true; // the T that made it
		if (title.text.equals(Project.Title.EXAMPLE)) title.text = "";
		title.text += text;
		return true;
	}

	@Override
	public boolean onKey(Key.Press p) {
		if (replay == null) return false;
		if (export != null) return true; // Esc must not leave a half-made video
		int k = p.code;
		if (typing && title != null) {
			if (k == Key.Press.BACKSPACE && title.text.equals(Project.Title.EXAMPLE)) title.text = "";
			else if (k == Key.Press.BACKSPACE && !title.text.isEmpty()) title.text = title.text.substring(0, title.text.offsetByCodePoints(title.text.length(), -1));
			else if (k == Key.Press.ENTER || k == Key.Press.ESCAPE) {
				typing = false;
				if (title.text.trim().isEmpty()) delete();
				else saved();
			}
			return true;
		}
		boolean fly = replay.manual.mode == Project.FREE && !replay.director;
		if (watching && (k == Key.Press.ESCAPE || k == 'H')) watch(false);
		else if (k == 'H') watch(true);
		else if (k == Key.Press.ESCAPE && (key != null || title != null || part != null || box != NONE)) select(null, null, null);
		else if (p.ctrl && k == 'Z') undo(undo, redo);
		else if (p.ctrl && k == 'Y') undo(redo, undo);
		else if (k == Key.Press.SPACE && !fly || k == 'P') play();
		else if (k == Key.Press.LEFT) go(at() - 20);
		else if (k == Key.Press.RIGHT) go(at() + 20);
		else if (k == Key.Press.HOME) go(0);
		else if (k == Key.Press.END) go(project().length());
		else if (k == Key.Press.COMMA) go(at() - 0.34);
		else if (k == Key.Press.PERIOD) go(at() + 0.34);
		else if (watching) return false;
		else if (k == 'K') addKey();
		else if (k == 'T') addTitle();
		else if (k == 'S' && !fly) split();
		else if (k == 'Q') trimLeft();
		else if (k == 'E') trimRight();
		else if (k == Key.Press.DELETE || k == Key.Press.BACKSPACE) delete();
		else return false;
		return true;
	}

	@Override
	public void onClose() {
		if (export != null && !export.finished()) return;
		if (replay != null) {
			if (typing) saved();
			project().save(recording, clip);
			Playback r = replay;
			replay = null;
			r.close();
		}
		Game.I.show(parent);
	}
}
