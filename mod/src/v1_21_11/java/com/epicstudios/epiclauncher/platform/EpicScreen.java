package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.Gfx;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Screen base for Minecraft 1.21.11: forwards drawing to version-free paint methods. */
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
		super.renderBackground(graphics, mouseX, mouseY, delta);
		paintBackground(new GfxImpl(graphics));
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		super.render(graphics, mouseX, mouseY, delta);
		paintForeground(new GfxImpl(graphics));
	}
}
