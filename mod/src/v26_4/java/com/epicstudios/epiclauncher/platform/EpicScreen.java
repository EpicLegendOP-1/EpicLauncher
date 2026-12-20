package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.Gfx;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Screen base for Minecraft 26.x: forwards drawing to version-free paint methods. */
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
	public void extractBackground(GuiGraphicsExtractor graphics) {
		super.extractBackground(graphics);
		paintBackground(new GfxImpl(graphics));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		paintForeground(new GfxImpl(graphics));
	}
}
