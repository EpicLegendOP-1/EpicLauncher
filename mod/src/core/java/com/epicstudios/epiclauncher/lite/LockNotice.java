package com.epicstudios.epiclauncher.lite;

import com.epicstudios.epiclauncher.lock.Lock;

/** What a locked mod shows at the top left of the title screen. Plain shapes and text only. */
public final class LockNotice {
	private LockNotice() {}

	private static int width(Draw g) { return g.textWidth(Lock.DOWNLOAD) + 16; }

	private static boolean over(Draw g, double mx, double my) {
		return mx >= 6 && my >= 6 && mx < 6 + width(g) && my < 26;
	}

	public static void paint(Draw g, int mx, int my) {
		boolean over = over(g, mx, my);
		g.button(6, 6, width(g), 20, Lock.DOWNLOAD, over, true);
		if (!over) return;
		g.fill(6, 28, 14 + g.textWidth(Lock.WHY), 42, 0xF0101014);
		g.text(Lock.WHY, 10, 31, 0xFFFFFFFF, true);
	}

	/** True if the click was on the button. */
	public static boolean click(Draw g, double mx, double my, int button) {
		if (button != 0 || !over(g, mx, my)) return false;
		Lock.download();
		return true;
	}
}
