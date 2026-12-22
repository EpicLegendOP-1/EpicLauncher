package com.epicstudios.epiclauncher.client;

import com.epicstudios.epiclauncher.Gfx;
import net.minecraft.world.item.Item;

/**
 * A one-line HUD box such as "144 FPS". The text is rebuilt at most a few times a second,
 * not every frame, so these boxes stay almost free.
 */
public abstract class TextHud extends HudModule {
	private final Setting.Bool showLabel = bool("label", "Show label", true);
	private final Setting.Bool brackets = bool("brackets", "Brackets", false);
	private final String label;
	private String shown = "";
	private int shownWidth;
	private int wait;

	protected TextHud(String id, String name, String description, Item icon, boolean on, String label, int ax, int ay, float dx, float dy) {
		super(id, name, description, icon, on, ax, ay, dx, dy);
		this.label = label;
	}

	protected abstract String value();

	protected String sampleValue() {
		return value();
	}

	protected int everyTicks() {
		return 4;
	}

	@Override
	public void tick() {
		if (--wait <= 0) refresh();
	}

	/** Shows a new value on the next frame. */
	protected void refresh() {
		wait = everyTicks();
		String v;
		try {
			v = value();
		} catch (RuntimeException e) {
			v = "-";
		}
		setText(v);
	}

	private void setText(String v) {
		String s = v == null || v.isEmpty() ? "" : showLabel.on() && !label.isEmpty() ? join(v) : v;
		if (brackets.on() && !s.isEmpty()) s = "[" + s + "]";
		if (s.equals(shown)) return;
		shown = s;
		shownWidth = 0;
	}

	/** Puts the label with the value; a label starting with "~" goes after it ("144 FPS"). */
	private String join(String v) {
		return label.startsWith("~") ? v + " " + label.substring(1) : label + ": " + v;
	}

	@Override
	public boolean hasContent() {
		return !shown.isEmpty();
	}

	@Override
	protected void draw(Gfx g, boolean sample) {
		if (sample) {
			String v = null;
			if (mc.level != null) {
				try {
					v = value();
				} catch (RuntimeException ignored) {
					// fall through to the sample
				}
			}
			setText(v == null || v.isEmpty() ? sampleValue() : v);
		}
		if (shownWidth == 0) shownWidth = g.textWidth(shown);
		box(g, shownWidth + 9, 15);
		g.text(shown, 5, 4, color(), shadow.on());
	}
}
