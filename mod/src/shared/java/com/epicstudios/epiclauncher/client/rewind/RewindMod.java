package com.epicstudios.epiclauncher.client.rewind;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.Theme;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Key;
import com.epicstudios.epiclauncher.client.HudModule;
import com.epicstudios.epiclauncher.client.Setting;

/** Epic Rewind: record, clip and mark gameplay, then edit it from the main menu. */
public final class RewindMod extends HudModule {
	private final Key recordKey = key("rewind_record", "Start / stop recording", Game.F9);
	private final Key clipKey = key("rewind_clip", "Save the last seconds", Game.F8);
	private final Key markKey = key("rewind_mark", "Add a marker", Game.F7);
	private final Setting.Num clipLength = num("clip", "Clip length", 30, 10, 300, 5, " s");
	private final Setting.Bool dot = bool("dot", "Show REC while recording", true);
	public final Setting.Num keep = num("keep", "Keep unsaved sessions", 5, 1, 30, 1, "");
	public final Setting.Num disk = num("disk", "Most space to use", 3, 1, 50, 1, " GB");

	public RewindMod() {
		super("rewind", "Epic Rewind", "Record your gameplay and edit it from the main menu.", Category.REWIND, "history", true, 1, 2, 127, -3);
		action("open", "Recordings and editor", "Open", () -> Game.I.show(new RewindListPage(Game.I.screen())));
	}

	@Override
	public void onDisable() {
		Rewind.Take r = Rewind.I.recorder();
		if (r != null) r.close();
	}

	@Override
	public void tick() {
		Rewind.I.tick();
		Rewind.Take r = Rewind.I.recorder();
		while (recordKey.clicked()) {
			if (r == null) notReady();
			else if (r.clipping()) {
				String t = Recording.time(r.clipTicks());
				r.stopClip();
				Game.I.actionBar("Saved a " + t + " recording. Edit it from the main menu.");
			} else {
				r.startClip();
				Game.I.actionBar("Recording. Press " + recordKey.label() + " to stop.");
			}
		}
		while (clipKey.clicked()) {
			if (r == null) notReady();
			else Game.I.actionBar("Saved the last " + r.clipLast(clipLength.get().intValue() * 20) / 20 + " seconds.");
		}
		while (markKey.clicked()) {
			if (r == null) notReady();
			else {
				r.mark();
				Game.I.actionBar("Marker added.");
			}
		}
	}

	private static void notReady() {
		Game.I.actionBar("Rejoin the world to start recording.");
	}

	@Override
	public boolean boxed() {
		return enabled() && dot.on();
	}

	/** Only the REC sign goes away; recording keeps working. */
	@Override
	public void hide() {
		dot.set(false);
	}

	@Override
	public boolean hasContent() {
		Rewind.Take r = Rewind.I.recorder();
		return dot.on() && r != null && r.clipping();
	}

	/** REC and the time, while a recording runs. */
	@Override
	protected void draw(Gfx g, boolean sample) {
		Rewind.Take r = Rewind.I.recorder();
		String t = "REC " + Recording.time(r != null && r.clipping() ? r.clipTicks() : 240);
		box(g, g.textWidth(t) + 17, 13);
		if (System.currentTimeMillis() / 600 % 2 == 0) g.fill(5, 4, 10, 9, Theme.RED);
		g.text(t, 13, 3, color(), shadow.on());
	}
}
