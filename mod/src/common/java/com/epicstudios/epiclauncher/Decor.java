package com.epicstudios.epiclauncher;

import com.epicstudios.epiclauncher.client.Style;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.epicstudios.epiclauncher.platform.Platform;
import net.minecraft.client.gui.screens.ChatScreen;

/** Extra drawing on the title screen and the in-game HUD. */
public final class Decor {
	private Decor() {}

	/** Tints the title screen background in the launcher's colours. */
	public static void titleBackground(Gfx g) {
		int w = g.width(), h = g.height();
		g.gradient(0, 0, w, h, 0x7A160E2E, 0xD00F1115);
		g.gradient(0, h - h / 3, w, h, 0x00000000, 0x40EC4899);
		g.accentBar(0, 0, w, 2);
	}

	public static void titleForeground(Gfx g) {
		// smaller here so it stays clear of the language button next to it
		float scale = 0.75f;
		g.push(2, g.height() - 11, scale);
		Watermark.draw(g, 0, 0, 1f);
		g.pop();
	}

	public static void hud(Gfx g) {
		if (!Style.WATERMARK.on() || Rewind.playing() || Platform.hudHidden() || Platform.screen() instanceof ChatScreen) return;
		Watermark.draw(g, 3, g.height() - 3, 0.85f);
	}
}
