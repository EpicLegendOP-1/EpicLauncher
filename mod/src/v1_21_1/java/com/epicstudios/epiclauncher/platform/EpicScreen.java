package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.Gfx;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringUtil;

/** Screen base for Minecraft 1.21 and 1.21.1: forwards drawing to version-free paint methods. */
public abstract class EpicScreen extends Screen {
	protected EpicScreen(Component title) {
		super(title);
	}

	protected <T extends GuiEventListener & Renderable & NarratableEntry> T add(T widget) {
		return addRenderableWidget(widget);
	}

	protected void paintBackground(Gfx g) {}

	protected void paintForeground(Gfx g) {}

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		if (!ownBackground()) super.renderBackground(graphics, mouseX, mouseY, delta);
		paintBackground(new GfxImpl(graphics));
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		updateMouse();
		super.render(graphics, mouseX, mouseY, delta);
		paintForeground(new GfxImpl(graphics));
	}

	/** Mouse position in GUI pixels, updated every frame. */
	protected float mouseX, mouseY;

	private void updateMouse() {
		mouseX = Api.mouseX();
		mouseY = Api.mouseY();
	}

	/** True for screens that paint their own background instead of the blurred vanilla one. */
	protected boolean ownBackground() { return false; }

	// Input for screens drawn by the mod. Buttons: 0 left, 1 right, 2 middle.
	protected boolean onClick(double x, double y, int button) { return false; }

	protected boolean onRelease(double x, double y, int button) { return false; }

	protected boolean onScroll(double x, double y, double amount) { return false; }

	protected boolean onKey(int key, InputConstants.Key full) { return false; }

	protected boolean onType(String text) { return false; }

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		return onClick(x, y, button) || super.mouseClicked(x, y, button);
	}

	@Override
	public boolean mouseReleased(double x, double y, int button) {
		return onRelease(x, y, button) || super.mouseReleased(x, y, button);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double dx, double dy) {
		return onScroll(x, y, dy) || super.mouseScrolled(x, y, dx, dy);
	}

	@Override
	public boolean keyPressed(int key, int scan, int modifiers) {
		return onKey(key, InputConstants.getKey(key, scan)) || super.keyPressed(key, scan, modifiers);
	}

	@Override
	public boolean charTyped(char c, int modifiers) {
		return StringUtil.isAllowedChatCharacter(c) && onType(String.valueOf(c)) || super.charTyped(c, modifiers);
	}
}
