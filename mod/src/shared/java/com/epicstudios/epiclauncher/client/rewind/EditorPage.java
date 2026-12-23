package com.epicstudios.epiclauncher.client.rewind;

import com.epicstudios.epiclauncher.EpicLauncherMod;
import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.Theme;
import com.epicstudios.epiclauncher.client.Style;
import com.epicstudios.epiclauncher.client.ui.Canvas;
import com.epicstudios.epiclauncher.platform.Platform;
import com.epicstudios.epiclauncher.platform.RewindPlatform;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.phys.Vec3;

/** The Epic Rewind editor: the replay fills the screen, with a timeline and tools at the bottom. */
public class EditorScreen extends Canvas {
	private static final int PANEL = 66, LINE = 30;
	private static final float[] SPEEDS = {0.1f, 0.25f, 0.5f, 1, 2, 4, 8};

	private final Screen parent;
	private final Recording recording;
	private Replay replay;
	private String failed;

	private interface Click {
		void run(int button);
	}

	private record Hit(int x0, int y0, int x1, int y1, Click run) {}

	private final List<Hit> hits = new ArrayList<>();
	/** The part of the recording the timeline shows. */
	private double viewStart, viewEnd;
	private Project.Key key;
	private Project.Title title;
	private boolean typing;
	private boolean options, exportOpen, help;
	private double scrub = -1;
	private int dragging; // 1 playhead, 2 in, 3 out, 4 keyframe, 5 title start, 6 title end, 7 whole title, 8 camera
	private double dragOffset;
	private double lastX, lastY;
	private Exporter export;
	private String message;
	private long messageUntil;
	private Path exported;

	public EditorScreen(Screen parent, Recording recording) {
		super("Epic Rewind", 480, 270);
		this.parent = parent;
		this.recording = recording;
	}

	/** Leaves the menu and starts the replay. */
	public static void open(Screen parent, Recording r, Recording.Clip clip) {
		EditorScreen s = new EditorScreen(parent, r);
		Platform.setScreen(s);
		try {
			s.replay = Replay.open(r, s);
			if (clip != null) {
				s.replay.project.in = Math.max(0, Math.min(clip.start, r.meta.ticks - 1));
				s.replay.project.out = Math.max(s.replay.project.in + 1, Math.min(clip.end, r.meta.ticks));
				s.replay.seek(s.replay.project.in);
			}
			s.fit();
		} catch (IOException | RuntimeException e) {
			EpicLauncherMod.LOG.warn("Epic Rewind could not open {}", r.dir, e);
			s.replay = null;
			s.failed = "This recording could not be opened.";
			Platform.setScreen(s);
		}
	}

	/** Zooms the timeline to the selected part. */
	private void fit() {
		Project p = replay.project;
		double pad = Math.max(20, (p.out - p.in) * 0.08);
		viewStart = Math.max(0, p.in - pad);
		viewEnd = Math.min(Math.max(1, recording.meta.ticks), p.out + pad);
	}

	/** Packets and focus changes can swap the screen; the editor comes back until it is closed. */
	void keepOpen() {
		if (Platform.screen() != this) Platform.setScreen(this);
	}

	@Override
	protected void init() {
		var win = mc.getWindow();
		float gui = win.getWidth() / (float) Math.max(1, width);
		int k = (int) Math.max(1, Math.min(win.getWidth() / 480f, win.getHeight() / 270f));
		s = Math.min(k / gui, Math.min(width / 480f, height / 200f));
		cw = (int) (width / s);
		ch = (int) (height / s);
		ox = oy = 0;
	}

	@Override
	protected float appear() {
		return 1;
	}

	@Override
	protected void paintBackground(Gfx g) {
		if (replay == null || !replay.ready() && !(export != null && Exporter.running() != null)) g.fill(0, 0, width, height, 0xFF101018);
	}

	@Override
	protected void paint(Gfx g) {
		hits.clear();
		if (replay == null) {
			g.centeredText(failed == null ? "Opening..." : failed, cw / 2, ch / 2 - 10, 0xFFFFFFFF);
			btn(g, "Back", cw / 2 - 30, ch / 2 + 6, 60, 17, true, b -> onClose());
			return;
		}
		if (export != null) {
			if (export.drawing()) {
				overlay(g);
				return;
			}
			exporting(g);
			return;
		}
		if (dragging != 1) scrub = -1;
		moveCamera();
		overlay(g);
		if (replay.seeking()) {
			g.layer();
			int w = 140, x = (cw - w) / 2, y = ch / 2 - 40;
			g.round(x, y, x + w, y + 30, 0xE00B0C10);
			g.centeredText("Jumping there...", cw / 2, y + 7, Theme.TEXT);
			g.fill(x + 10, y + 21, x + w - 10, y + 23, Theme.LINE);
			g.fill(x + 10, y + 21, x + 10 + Math.round((w - 20) * replay.seekProgress()), y + 23, Style.accent());
		}
		panel(g);
		if (key != null) keyPanel(g);
		else if (title != null) titlePanel(g);
		if (options) optionsPanel(g);
		if (exportOpen) exportPanel(g);
		if (help) helpPanel(g);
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
		Project p = replay.project;
		double t = replay.position();
		if (p.bars) {
			int h = Math.round(ch * 0.115f);
			g.fill(-1, -1, cw + 2, h, 0xFF000000);
			g.fill(-1, ch - h, cw + 2, ch + 2, 0xFF000000);
		}
		for (Project.Title x : p.titles) {
			if (t < x.start || t > x.end) continue;
			float fade = (float) Math.max(0, Math.min(1, Math.min(t - x.start, x.end - t) / 8 + 0.05));
			// sized by the picture, so text looks the same at every export size
			float size = x.size * ch / 270f;
			int w = g.textWidth(x.text);
			float y = x.place == 0 ? ch * 0.16f : x.place == 1 ? ch / 2f - 4 * size : ch * 0.80f - 8 * size;
			g.push(cw / 2f - w * size / 2, y, size);
			g.text(x.text, 0, 0, Theme.alpha(0xFFFFFF, Math.max(5, Math.round(255 * fade))), true);
			g.pop();
		}
		float black = 0;
		if (p.fadeIn) black = Math.max(black, (float) (1 - (t - p.in) / 20));
		if (p.fadeOut) black = Math.max(black, (float) (1 - (p.out - t) / 20));
		if (black > 0) {
			g.layer();
			g.fill(-1, -1, cw + 2, ch + 2, Theme.alpha(0, Math.round(255 * Math.min(1, black))));
		}
	}

	// ---- tools ----

	private void btn(Gfx g, String label, int x, int y, int w, int h, boolean on, Click run) {
		button(g, label, x, y, w, h, on);
		hits.add(new Hit(x, y, x + w, y + h, run));
	}

	private int btn(Gfx g, String label, int x, int y, boolean on, String tip, Click run) {
		int w = g.textWidth(label) + 8;
		btn(g, label, x, y, w, 15, on, run);
		if (tip != null && over(x, y, x + w, y + 15)) tooltip = tip;
		return x + w + 3;
	}

	private int px(double t) {
		return (int) Math.round(8 + (t - viewStart) / Math.max(1, viewEnd - viewStart) * (cw - 16));
	}

	private double at(double x) {
		return viewStart + (x - 8) / (cw - 16) * Math.max(1, viewEnd - viewStart);
	}

	private void panel(Gfx g) {
		Project p = replay.project;
		int y = ch - PANEL;
		g.layer();
		g.fill(0, y, cw + 1, ch + 1, Theme.alpha(Style.bg(), 0xF4));
		g.fill(0, y, cw + 1, y + 1, Style.accent());
		int x = 6, by = y + 6;
		x = btn(g, "<", x, by, false, "5 seconds back", b -> go(replay.position() - 100));
		x = btn(g, replay.paused ? "Play" : "Pause", x, by, true, "Space", b -> play());
		x = btn(g, ">", x, by, false, "5 seconds ahead", b -> go(replay.position() + 100));
		String sp = trim(replay.speed) + "x";
		x = btn(g, sp, x, by, replay.speed != 1, "Preview speed. Use a keyframe's speed for slow motion in the video.", b -> speed(b == 1 ? -1 : 1));
		x += 4;
		for (int i = 0; i < 4; i++) {
			int m = i;
			x = btn(g, Project.MODES[i], x, by, !replay.director && replay.manual.mode == i,
				new String[] {"See what you saw", "Follow behind the player", "Fly around the player", "Fly anywhere: WASD, Space, Shift and drag to look"}[i], b -> mode(m));
		}
		if (!p.keys.isEmpty()) x = btn(g, "Path", x, by, replay.director, "Play the camera moves you made", b -> replay.director = true);
		x += 4;
		x = btn(g, "+ Key", x, by, false, "Save this camera here (K). The camera glides between keyframes.", b -> addKey());
		btn(g, "+ Text", x, by, false, "Put text on the video", b -> addTitle());
		int r = cw - 6;
		r = right(g, "Export", r, by, true, "Save your clip as a video", b -> { options = help = false; exportOpen = !exportOpen; });
		btn(g, "Exit", 6, 6, false, "Back to your recordings. Your edit is saved.", b -> onClose());
		right(g, "Keys", cw - 6, 6, help, null, b -> { options = exportOpen = false; help = !help; });
		right(g, "Look", r, by, options, "HUD, bars and fades", b -> { exportOpen = help = false; options = !options; });

		// timeline
		int ty = y + LINE, tb = ch - 14;
		g.round(4, ty - 3, cw - 4, tb + 2, Style.card());
		int in = px(p.in), out = px(p.out);
		clipFill(g, in, ty - 3, out, tb + 2, Theme.alpha(Style.accent(), 0x38));
		double step = 20;
		for (double s : new double[] {20, 100, 200, 600, 1200, 6000, 12000}) {
			step = s;
			if ((cw - 16) / ((viewEnd - viewStart) / s) >= 42) break;
		}
		for (double t = Math.ceil(viewStart / step) * step; t <= viewEnd; t += step) {
			int lx = px(t);
			g.fill(lx, tb - 3, lx + 1, tb + 2, 0x50FFFFFF);
			String label = Recording.time((int) t);
			g.text(label, Math.max(4, Math.min(cw - 4 - g.textWidth(label), lx - g.textWidth(label) / 2)), tb + 4, Theme.MUTED, false);
		}
		for (Recording.Clip c : recording.meta.clips) clipFill(g, px(c.start), tb - 1, px(c.end), tb + 1, Theme.alpha(Style.accent2(), 0xC0));
		for (int m : recording.meta.markers) if (m >= viewStart && m <= viewEnd) g.fill(px(m), ty - 3, px(m) + 1, tb + 2, 0xFFFFC857);
		for (Project.Title t : p.titles) {
			int a = Math.max(5, px(t.start)), b = Math.min(cw - 5, px(t.end));
			if (b <= a) continue;
			g.fill(a, ty + 9, b, ty + 16, t == title ? Style.accent2() : Theme.alpha(Style.accent2(), 0x90));
			if (b - a > 14) g.text(g.fit(t.text, b - a - 4), a + 2, ty + 9, 0xFFFFFFFF, false);
		}
		for (Project.Key k : p.keys) if (k.t >= viewStart && k.t <= viewEnd) diamond(g, px(k.t), ty + 3, k == key ? 0xFFFFFFFF : Style.accent3());
		if (p.in >= viewStart) handle(g, in, ty, tb, false);
		if (p.out <= viewEnd) handle(g, out, ty, tb, true);
		double pos = scrub >= 0 ? scrub : replay.position();
		if (pos >= viewStart && pos <= viewEnd) {
			int hx = px(pos);
			g.fill(hx, ty - 5, hx + 1, tb + 2, 0xFFFFFFFF);
			g.fill(hx - 2, ty - 6, hx + 3, ty - 3, 0xFFFFFFFF);
		}
		String now = Recording.time((int) pos) + " / " + Recording.time(recording.meta.ticks);
		g.round(5, y - 15, 13 + g.textWidth(now), y - 2, 0xB00B0C10);
		g.text(now, 9, y - 12, Theme.TEXT, false);
	}

	private void clipFill(Gfx g, int x0, int y0, int x1, int y1, int c) {
		x0 = Math.max(4, x0);
		x1 = Math.min(cw - 4, Math.max(x0 + 1, x1));
		if (x1 > x0) g.fill(x0, y0, x1, y1, c);
	}

	private static void handle(Gfx g, int x, int y0, int y1, boolean end) {
		g.fill(end ? x : x - 3, y0 - 3, end ? x + 3 : x, y1 + 2, Style.accent());
	}

	private static void diamond(Gfx g, int x, int y, int c) {
		for (int i = 0; i < 4; i++) g.fill(x - i, y - 3 + i, x + i + 1, y + 4 - i, c);
	}

	private int right(Gfx g, String label, int right, int y, boolean on, String tip, Click run) {
		int w = g.textWidth(label) + 8;
		btn(g, label, right - w, y, on, tip, run);
		return right - w - 3;
	}

	private int box(Gfx g, int w, int h, String head) {
		int x = cw - w - 6, y = ch - PANEL - h - 6;
		g.layer();
		g.round(x, y, x + w, y + h, Theme.alpha(Style.bg(), 0xF8));
		g.roundLine(x, y, x + w, y + h, Theme.alpha(Style.accent(), 0x80));
		g.text(head, x + 8, y + 7, 0xFFFFFFFF, false);
		hits.add(new Hit(x, y, x + w, y + h, b -> {}));
		return y;
	}

	private void row(Gfx g, int x, int y, int w, String label, String value, Click run) {
		g.text(label, x, y + 4, Theme.MUTED, false);
		int bw = Math.max(46, g.textWidth(value) + 10);
		btn(g, value, x + w - bw, y, bw, 15, false, run);
	}

	private void keyPanel(Gfx g) {
		int w = 150, y = box(g, w, 98, "Keyframe " + (replay.project.keys.indexOf(key) + 1)), x = cw - w + 2;
		Project.Key k = key;
		row(g, x, y + 20, w - 16, "Camera", Project.MODES[k.mode], b -> { k.mode = (k.mode + (b == 1 ? 3 : 1)) % 4; saved(); });
		row(g, x, y + 38, w - 16, "Speed from here", trim(k.speed) + "x", b -> { k.speed = next(k.speed, b == 1 ? -1 : 1); saved(); });
		row(g, x, y + 56, w - 16, "Zoom (FOV)", String.valueOf(Math.round(k.fov)), b -> { k.fov = Math.clamp(k.fov + (b == 1 ? 5 : -5), 10, 120); saved(); });
		btn(g, "Use this view", x, y + 76, 76, 15, false, b -> {
			float speed = k.speed;
			k.copyFrom(view());
			k.speed = speed;
			saved();
			say("Keyframe updated.");
		});
		btn(g, "Delete", x + 80, y + 76, 54, 15, false, b -> delete());
	}

	private void titlePanel(Gfx g) {
		int w = 190, y = box(g, w, 98, "Text"), x = cw - w + 2;
		Project.Title t = title;
		boolean caret = typing && System.currentTimeMillis() / 500 % 2 == 0;
		g.round(x, y + 19, x + w - 16, y + 34, Style.card());
		g.roundLine(x, y + 19, x + w - 16, y + 34, typing ? Style.accent() : Theme.LINE);
		String shown = t.text;
		while (g.textWidth(shown) > w - 30 && shown.length() > 1) shown = shown.substring(1);
		g.text(shown + (caret ? "_" : ""), x + 5, y + 23, Theme.TEXT, false);
		hits.add(new Hit(x, y + 19, x + w - 16, y + 34, b -> typing = true));
		row(g, x, y + 38, w - 16, "Size", trim(t.size), b -> { t.size = Math.clamp(t.size + (b == 1 ? -0.5f : 0.5f), 1, 6); saved(); });
		row(g, x, y + 56, w - 16, "Place", new String[] {"Top", "Middle", "Bottom"}[t.place], b -> { t.place = (t.place + (b == 1 ? 2 : 1)) % 3; saved(); });
		g.text("Drag it on the timeline", x, y + 80, Theme.MUTED, false);
		btn(g, "Delete", x + w - 70, y + 76, 54, 15, false, b -> delete());
	}

	private void optionsPanel(Gfx g) {
		int w = 150, y = box(g, w, 96, "Look"), x = cw - w + 2;
		Project p = replay.project;
		check(g, x, y + 20, w - 16, "Show HUD (player view)", p.hud, () -> p.hud = !p.hud);
		check(g, x, y + 38, w - 16, "Cinematic bars", p.bars, () -> p.bars = !p.bars);
		check(g, x, y + 56, w - 16, "Fade in", p.fadeIn, () -> p.fadeIn = !p.fadeIn);
		check(g, x, y + 74, w - 16, "Fade out", p.fadeOut, () -> p.fadeOut = !p.fadeOut);
	}

	private void check(Gfx g, int x, int y, int w, String label, boolean on, Runnable run) {
		g.text(label, x, y + 3, Theme.TEXT, false);
		toggle(g, x + w - 20, y + 1, on ? 1 : 0);
		hits.add(new Hit(x, y, x + w, y + 14, b -> {
			run.run();
			saved();
		}));
	}

	private void exportPanel(Gfx g) {
		int w = 176, y = box(g, w, 112, "Export video"), x = cw - w + 2;
		Project p = replay.project;
		row(g, x, y + 20, w - 16, "Size", Exporter.SIZE_NAMES[p.size], b -> p.size = step(p.size, b, Exporter.SIZES.length));
		row(g, x, y + 38, w - 16, "Frames per second", String.valueOf(p.fps), b -> p.fps = p.fps == 60 ? 30 : p.fps == 30 ? 120 : 60);
		row(g, x, y + 56, w - 16, "Quality", Exporter.QUALITY[p.quality], b -> p.quality = step(p.quality, b, 3));
		g.text(String.format("%.1f seconds, no sound", p.seconds()), x, y + 78, Theme.MUTED, false);
		btn(g, "Start export", x, y + 90, w - 16, 16, true, b -> startExport());
	}

	private void helpPanel(Gfx g) {
		String[] lines = {"Space  play or pause", "Left / Right  one second", ", and .  one frame", "K  add a keyframe", "Delete  remove selected", "I / O  start and end of the clip",
			"WASD, Space, Shift  fly (Free)", "Drag the view  look around", "Scroll the view  distance, fly speed", "Scroll the timeline  zoom"};
		int w = 200, y = box(g, w, 22 + lines.length * 11, "Keys"), x = cw - w + 2;
		for (int i = 0; i < lines.length; i++) g.text(lines[i], x, y + 20 + i * 11, Theme.MUTED, false);
	}

	private static int step(int v, int button, int n) {
		return (v + (button == 1 ? n - 1 : 1)) % n;
	}

	private static String trim(float v) {
		return v == Math.round(v) ? String.valueOf(Math.round(v)) : String.valueOf(Math.round(v * 100) / 100f);
	}

	// ---- actions ----

	private void saved() {
		replay.project.save(recording);
	}

	private void go(double t) {
		replay.seek(t);
	}

	private void play() {
		if (replay.paused && replay.position() >= replay.project.out - 0.5) go(replay.project.in);
		replay.paused = !replay.paused;
	}

	private static float next(float v, int by) {
		int i = 0;
		while (i < SPEEDS.length - 1 && SPEEDS[i] < v - 0.001) i++;
		return SPEEDS[(i + by + SPEEDS.length) % SPEEDS.length];
	}

	private void speed(int by) {
		replay.speed = next(replay.speed, by);
	}

	/** The camera as it is on screen right now, whichever mode made it. */
	private Project.Pose view() {
		Project.Pose p = new Project.Pose().copyFrom(replay.pose(0));
		double[] c = replay.camera(0);
		if (c != null) {
			p.x = c[0];
			p.y = c[1];
			p.z = c[2];
			if (p.mode == Project.FREE) {
				p.yaw = (float) c[3];
				p.pitch = (float) c[4];
			}
		} else if (replay.ready()) {
			Vec3 e = replay.eye(1);
			p.x = e.x;
			p.y = e.y;
			p.z = e.z;
		}
		return p;
	}

	private void mode(int m) {
		Project.Pose v = replay.manual;
		if (m == Project.FREE && replay.ready()) {
			// starts from what is on screen
			double[] c = replay.camera(0);
			Vec3 e = replay.eye(1);
			v.x = c == null ? e.x : c[0];
			v.y = c == null ? e.y : c[1];
			v.z = c == null ? e.z : c[2];
			v.yaw = c == null ? mc.player.getYRot() : (float) c[3];
			v.pitch = c == null ? mc.player.getXRot() : (float) c[4];
			if (c == null) {
				// from the player's own eyes the view would start inside their head
				Vec3 back = Vec3.directionFromRotation(v.pitch, v.yaw).scale(3.5);
				v.x -= back.x;
				v.y = Math.max(e.y, v.y - back.y);
				v.z -= back.z;
			}
		} else if (m == Project.CHASE) {
			v.yaw = 0;
			v.pitch = 12;
		} else if (m == Project.ORBIT && replay.ready() && v.mode != Project.ORBIT) {
			v.yaw = mc.player.getYRot() + 180;
			v.pitch = 15;
		}
		v.mode = m;
		replay.director = false;
	}

	private void addKey() {
		if (!replay.ready()) return;
		Project p = replay.project;
		double t = replay.position();
		Project.Key k = null;
		for (Project.Key o : p.keys) if (Math.abs(o.t - t) < 1) k = o;
		Project.Pose v = view();
		if (k == null) {
			k = new Project.Key();
			k.t = t;
			k.speed = p.speedAt(t);
			p.keys.add(k);
		}
		k.copyFrom(v);
		p.sort();
		key = k;
		title = null;
		options = exportOpen = help = false;
		saved();
		say(p.keys.size() == 1 ? "Keyframe added. Move on, change the camera and add another." : "Keyframe added.");
	}

	private void addTitle() {
		Project.Title t = new Project.Title();
		t.start = replay.position();
		t.end = Math.min(recording.meta.ticks, t.start + 60);
		replay.project.titles.add(t);
		title = t;
		key = null;
		typing = true;
		options = exportOpen = help = false;
		saved();
	}

	private void delete() {
		if (key != null) replay.project.keys.remove(key);
		if (title != null) replay.project.titles.remove(title);
		if (replay.project.keys.isEmpty()) replay.director = false;
		key = null;
		title = null;
		typing = false;
		saved();
	}

	// ---- export ----

	private void startExport() {
		if (!replay.ready()) return;
		exportOpen = false;
		key = null;
		title = null;
		typing = false;
		saved();
		if (!replay.project.keys.isEmpty()) replay.director = true;
		try {
			export = Exporter.start(replay);
		} catch (IOException e) {
			say(e.getMessage() == null ? "The export could not start." : e.getMessage());
		}
	}

	private void exporting(Gfx g) {
		export.begin();
		g.fill(-1, -1, cw + 2, ch + 2, 0xFF101018);
		int w = 260, x = (cw - w) / 2, y = ch / 2 - 45;
		g.round(x, y, x + w, y + 90, Style.bg());
		g.roundLine(x, y, x + w, y + 90, Theme.alpha(Style.accent(), 0x80));
		if (export.finished()) {
			String error = export.error();
			g.centeredText(error == null ? "Your video is ready" : error, cw / 2, y + 16, 0xFFFFFFFF);
			if (error == null) g.centeredText(g.fit(export.file.getFileName().toString(), w - 20), cw / 2, y + 32, Theme.MUTED);
			if (error == null) btn(g, "Open folder", x + 30, y + 58, 95, 17, true, b -> RewindPlatform.openFolder(Exporter.folder()));
			btn(g, "Back to editor", error == null ? x + 135 : cw / 2 - 48, y + 58, 95, 17, error != null, b -> {
				export = null;
				go(replay.project.in);
			});
			return;
		}
		float f = export.progress();
		int left = export.secondsLeft();
		g.centeredText("Making your video", cw / 2, y + 12, 0xFFFFFFFF);
		g.fill(x + 16, y + 32, x + w - 16, y + 36, Theme.LINE);
		g.fill(x + 16, y + 32, x + 16 + Math.round((w - 32) * f), y + 36, Style.accent());
		g.centeredText(Math.round(f * 100) + "%" + (left < 0 ? "" : ", about " + Recording.time(left * 20 + 20) + " left"), cw / 2, y + 43, Theme.MUTED);
		btn(g, "Cancel", cw / 2 - 35, y + 64, 70, 17, false, b -> export.cancel());
	}

	// ---- camera ----

	private float flySpeed = 10;

	private void moveCamera() {
		if (typing || replay.director || replay.manual.mode != Project.FREE || !replay.ready()) return;
		double f = axis(mc.options.keyUp, mc.options.keyDown), s = axis(mc.options.keyLeft, mc.options.keyRight), u = axis(mc.options.keyJump, mc.options.keyShift);
		if (f == 0 && s == 0 && u == 0) return;
		Project.Pose p = replay.manual;
		double yaw = Math.toRadians(p.yaw), d = dt * flySpeed;
		p.x += (-Math.sin(yaw) * f + Math.cos(yaw) * s) * d;
		p.z += (Math.cos(yaw) * f + Math.sin(yaw) * s) * d;
		p.y += u * d;
	}

	/** Movement keys are not "down" for the game while a screen is open, so the keyboard is asked directly. */
	private static double axis(net.minecraft.client.KeyMapping a, net.minecraft.client.KeyMapping b) {
		return (RewindPlatform.held(a) ? 1 : 0) - (RewindPlatform.held(b) ? 1 : 0);
	}

	// ---- input ----

	@Override
	protected boolean onClick(double sx, double sy, int button) {
		double x = canvasX(sx), y = canvasY(sy);
		typing = false;
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit h = hits.get(i);
			if (x >= h.x0 && y >= h.y0 && x < h.x1 && y < h.y1) {
				click();
				h.run.run(button);
				return true;
			}
		}
		if (replay == null || export != null) return true;
		if (y >= ch - PANEL + LINE - 8) {
			timelineClick(x, y);
			return true;
		}
		if (y < ch - PANEL) {
			options = exportOpen = help = false;
			key = null;
			title = null;
			if (replay.director || replay.manual.mode == Project.PLAYER) return true;
			dragging = 8;
			lastX = x;
			lastY = y;
		}
		return true;
	}

	private void timelineClick(double x, double y) {
		Project p = replay.project;
		int ty = ch - PANEL + LINE;
		key = null;
		title = null;
		for (Project.Key k : p.keys) if (Math.abs(px(k.t) - x) <= 4 && y < ty + 9) {
			key = k;
			dragging = 4;
			options = exportOpen = help = false;
			return;
		}
		for (Project.Title t : p.titles) if (x >= px(t.start) - 2 && x <= px(t.end) + 2 && y >= ty + 8 && y < ty + 17) {
			title = t;
			dragging = x < px(t.start) + 4 ? 5 : x > px(t.end) - 4 ? 6 : 7;
			dragOffset = at(x) - t.start;
			options = exportOpen = help = false;
			return;
		}
		if (Math.abs(px(p.in) - 2 - x) <= 3) dragging = 2;
		else if (Math.abs(px(p.out) + 2 - x) <= 3) dragging = 3;
		else {
			dragging = 1;
			scrub = Math.clamp(at(x), 0, recording.meta.ticks - 1);
		}
	}

	@Override
	protected void paintForeground(Gfx g) {
		if (dragging != 0 && replay != null) drag();
		super.paintForeground(g);
	}

	private void drag() {
		Project p = replay.project;
		double x = canvasX(mouseX), y = canvasY(mouseY), t = Math.clamp(at(x), 0, recording.meta.ticks);
		switch (dragging) {
			case 1 -> scrub = Math.min(t, recording.meta.ticks - 1);
			case 2 -> p.in = (int) Math.min(t, p.out - 2);
			case 3 -> p.out = (int) Math.max(t, p.in + 2);
			case 4 -> {
				if (key != null) key.t = t;
				p.sort();
			}
			case 5 -> title.start = Math.min(t, title.end - 5);
			case 6 -> title.end = Math.max(t, title.start + 5);
			case 7 -> {
				double len = title.end - title.start;
				title.start = Math.clamp(at(x) - dragOffset, 0, Math.max(0, recording.meta.ticks - len));
				title.end = title.start + len;
			}
			case 8 -> {
				Project.Pose m = replay.manual;
				m.yaw += (float) (x - lastX) * (m.mode == Project.FREE ? 0.4f : 0.6f);
				m.pitch = Math.clamp(m.pitch + (float) (y - lastY) * (m.mode == Project.FREE ? 0.4f : 0.6f), -89, 89);
				lastX = x;
				lastY = y;
			}
			default -> {}
		}
	}

	@Override
	protected boolean onRelease(double sx, double sy, int button) {
		if (dragging == 0) return false;
		if (dragging == 1 && scrub >= 0) go(scrub);
		if (dragging >= 2 && dragging <= 7) saved();
		dragging = 0;
		return true;
	}

	@Override
	protected boolean onScroll(double sx, double sy, double amount) {
		if (replay == null || export != null) return false;
		if (canvasY(sy) >= ch - PANEL) {
			double c = at(canvasX(sx)), f = amount > 0 ? 0.8 : 1.25;
			double len = Math.clamp((viewEnd - viewStart) * f, 40, Math.max(41, recording.meta.ticks));
			double k = (c - viewStart) / Math.max(1, viewEnd - viewStart);
			viewStart = Math.clamp(c - k * len, 0, Math.max(0, Math.max(0, recording.meta.ticks - len)));
			viewEnd = viewStart + len;
			return true;
		}
		Project.Pose m = replay.manual;
		if (m.mode == Project.FREE) {
			flySpeed = (float) Math.clamp(flySpeed * (amount > 0 ? 1.25 : 0.8), 1, 100);
			say("Fly speed " + Math.round(flySpeed));
		} else m.dist = (float) Math.clamp(m.dist * (amount > 0 ? 0.88 : 1.14), 1, 40);
		return true;
	}

	@Override
	protected boolean onType(String text) {
		if (!typing || title == null || title.text.length() >= 60) return typing;
		title.text += text;
		return true;
	}

	@Override
	protected boolean onKey(int k, InputConstants.Key full) {
		if (replay == null) return false;
		if (export != null) return true; // Esc must not leave a half-made video
		if (typing && title != null) {
			if (k == InputConstants.KEY_BACKSPACE && !title.text.isEmpty()) title.text = title.text.substring(0, title.text.offsetByCodePoints(title.text.length(), -1));
			else if (k == InputConstants.KEY_RETURN || k == InputConstants.KEY_ESCAPE) {
				typing = false;
				if (title.text.isBlank()) delete();
				saved();
			}
			return true;
		}
		Project p = replay.project;
		boolean fly = replay.manual.mode == Project.FREE && !replay.director;
		if (k == InputConstants.KEY_ESCAPE && (key != null || title != null || options || exportOpen || help)) {
			key = null;
			title = null;
			options = exportOpen = help = false;
		} else if (k == InputConstants.KEY_SPACE && !fly || k == InputConstants.KEY_P) play();
		else if (k == InputConstants.KEY_LEFT) go(replay.position() - 20);
		else if (k == InputConstants.KEY_RIGHT) go(replay.position() + 20);
		else if (k == InputConstants.KEY_COMMA) go(replay.position() - 0.34);
		else if (k == InputConstants.KEY_PERIOD) go(replay.position() + 0.34);
		else if (k == InputConstants.KEY_K) addKey();
		else if (k == InputConstants.KEY_DELETE || k == InputConstants.KEY_BACKSPACE) delete();
		else if (k == InputConstants.KEY_I) {
			p.in = (int) Math.min(replay.position(), p.out - 2);
			saved();
		} else if (k == InputConstants.KEY_O) {
			p.out = (int) Math.max(replay.position(), p.in + 2);
			saved();
		} else return false;
		return true;
	}

	@Override
	public void onClose() {
		if (export != null && !export.finished()) return;
		if (replay != null) {
			Replay r = replay;
			replay = null;
			r.close();
		}
		Platform.setScreen(parent);
	}
}
