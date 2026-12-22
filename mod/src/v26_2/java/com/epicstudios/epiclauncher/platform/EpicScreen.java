package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.Gfx;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Screen base for Minecraft 26.2 - 26.3: forwards drawing to version-free paint methods. */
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
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		if (!ownBackground()) super.extractBackground(graphics, mouseX, mouseY, delta);
		paintBackground(new GfxImpl(graphics));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		updateMouse();
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		paintForeground(new GfxImpl(graphics));
	}

	/** Mouse position in GUI pixels, updated every frame. */
	protected float mouseX, mouseY;

	private void updateMouse() {
		Minecraft mc = Minecraft.getInstance();
		mouseX = (float) mc.mouseHandler.getScaledXPos(mc.getWindow());
		mouseY = (float) mc.mouseHandler.getScaledYPos(mc.getWindow());
	}

	/** True for screens that paint their own background instead of the blurred vanilla one. */
	protected boolean ownBackground() { return false; }

	// Input for screens drawn by the mod. Buttons: 0 left, 1 right, 2 middle.
	protected boolean onClick(double x, double y, int button) { return false; }

	protected boolean onRelease(double x, double y, int button) { return false; }

	protected boolean onScroll(double x, double y, double amount) { return false; }

	protected boolean onKey(int key, InputConstants.Key full) { return false; }

	protected boolean onType(String text) { return false; }

	/** 26.3 moved from GLFW to SDL, which numbers mouse buttons 1 left, 2 middle, 3 right. */
	private static final boolean SDL = InputConstants.MOUSE_BUTTON_LEFT == 1;

	private static int plainButton(int b) {
		return !SDL ? b : b == 1 ? 0 : b == 3 ? 1 : b == 2 ? 2 : b - 1;
	}

	static int gameButton(int b) {
		return !SDL ? b : b == 0 ? 1 : b == 1 ? 3 : b == 2 ? 2 : b + 1;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		return onClick(e.x(), e.y(), plainButton(e.button())) || super.mouseClicked(e, doubleClick);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		return onRelease(e.x(), e.y(), plainButton(e.button())) || super.mouseReleased(e);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double dx, double dy) {
		return onScroll(x, y, dy) || super.mouseScrolled(x, y, dx, dy);
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		return onKey(e.key(), InputConstants.getKey(e)) || super.keyPressed(e);
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		return e.isAllowedChatCharacter() && onType(e.codepointAsString()) || super.charTyped(e);
	}
}
