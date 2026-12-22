package com.epicstudios.epiclauncher.client.rewind;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.Theme;
import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Setting;
import com.epicstudios.epiclauncher.client.Style;
import com.epicstudios.epiclauncher.platform.Platform;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.world.item.Items;

/** Epic Rewind: record, clip and mark gameplay, then edit it from the main menu. */
public final class RewindMod extends Module {
	private final KeyMapping recordKey = Platform.key("rewind_record", InputConstants.KEY_F9);
	private final KeyMapping clipKey = Platform.key("rewind_clip", InputConstants.KEY_F8);
	private final KeyMapping markKey = Platform.key("rewind_mark", InputConstants.KEY_F7);
	private final Setting.Num clipLength = num("clip", "Clip length", 30, 10, 300, 5, " s");
	private final Setting.Bool dot = bool("dot", "Show REC while recording", true);
	final Setting.Num keep = num("keep", "Keep unsaved sessions", 5, 1, 30, 1, "");
	final Setting.Num disk = num("disk", "Most space to use", 3, 1, 50, 1, " GB");

	public RewindMod() {
		super("rewind", "Epic Rewind", "Record your gameplay and edit it from the main menu.", Category.REWIND, Items.RECOVERY_COMPASS, true);
		keys.add(recordKey);
		keys.add(clipKey);
		keys.add(markKey);
		action("open", "Recordings and editor", "Open", () -> Platform.setScreen(new RewindListScreen(Platform.screen())));
	}

	@Override
	public void onDisable() {
		Recorder r = Recorder.active();
		if (r != null) r.close();
	}

	@Override
	public void tick() {
		if (Replay.active() != null) return;
		Recorder.tick(mc);
		Recorder r = Recorder.active();
		while (recordKey.consumeClick()) {
			if (r == null) notReady();
			else if (r.clipping()) {
				String t = Recording.time(r.clipTicks());
				r.stopClip();
				Platform.actionBar("Saved a " + t + " recording. Edit it from the main menu.");
			} else {
				r.startClip();
				Platform.actionBar("Recording. Press " + recordKey.getTranslatedKeyMessage().getString() + " to stop.");
			}
		}
		while (clipKey.consumeClick()) {
			if (r == null) notReady();
			else Platform.actionBar("Saved the last " + r.clipLast(clipLength.get().intValue() * 20) / 20 + " seconds.");
		}
		while (markKey.consumeClick()) {
			if (r == null) notReady();
			else {
				r.mark();
				Platform.actionBar("Marker added.");
			}
		}
	}

	private static void notReady() {
		Platform.actionBar("Rejoin the world to start recording.");
	}

	public void drawDot(Gfx g) {
		Recorder r = Recorder.active();
		if (r == null || !r.clipping() || !dot.on()) return;
		String t = "REC " + Recording.time(r.clipTicks());
		int w = g.textWidth(t) + 17, x = g.width() / 2 + 95, y = g.height() - 16;
		g.round(x, y, x + w, y + 13, Style.hudBackground());
		if (System.currentTimeMillis() / 600 % 2 == 0) g.fill(x + 5, y + 4, x + 10, y + 9, Theme.RED);
		g.text(t, x + 13, y + 3, 0xFFFFFFFF, true);
	}
}
